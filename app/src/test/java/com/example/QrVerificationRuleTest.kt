package com.example

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.FirestoreOrderRepository
import com.example.data.firebase.OrderPaymentDisplayStatus
import com.example.data.firebase.OrderQrEligibility
import com.example.data.firebase.QrVerificationOutcome
import com.example.data.firebase.QrVerificationRepository
import com.example.data.firebase.awaitResult
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrVerificationRuleTest : FirestoreEmulatorTestBase() {

  private fun buildCookingOrder(
    orderNumber: String,
    userId: String,
    status: String = "PREPARING",
    paymentStatus: String = "VERIFIED"
  ): ActiveOrder {
    return ActiveOrder(
      orderId = orderNumber,
      orderNumber = orderNumber,
      refNumber = orderNumber,
      orderedTime = "11:20 AM",
      status = status,
      items = listOf(
        CartItem(
          id = "chapati",
          menuItemCode = "chapati",
          name = "Chapati",
          description = "Fresh handmade flaky chapati",
          unitPrice = 600,
          quantity = 4,
          imageRes = R.drawable.food_chapati
        )
      ),
      itemsSubtotal = 2400,
      deliveryFee = 0,
      serviceFee = 0,
      totalSpent = 2400,
      fulfillmentType = "DINE_IN",
      paymentProvider = "Lipa Namba Mixx by Yas",
      senderName = "Neema Juma",
      senderPhone = "0712999888",
      paymentStatus = paymentStatus,
      userId = userId
    )
  }

  private suspend fun createOrderAsCustomerAndSetStateAsAdmin(
    customerEmail: String,
    orderNumber: String,
    targetStatus: String = "PREPARING",
    targetPaymentStatus: String = "VERIFIED"
  ): Pair<String, ActiveOrder> {
    val customerUid = signInTestUser(customerEmail)
    val orderRepo = FirestoreOrderRepository(firestore, auth)
    val initialOrder = buildCookingOrder(
      orderNumber = orderNumber,
      userId = customerUid,
      status = "PAYMENT_SUBMITTED",
      paymentStatus = "PENDING_VERIFICATION"
    )
    val submission = withTimeout(DEFAULT_TIMEOUT_MS) {
      orderRepo.createOrder(initialOrder).getOrThrow()
    }
    val submittedOrder = initialOrder.copy(
      orderId = submission.orderId,
      orderNumber = submission.orderNumber,
      refNumber = submission.orderNumber,
      status = targetStatus,
      paymentStatus = targetPaymentStatus
    )
    signInVerifiedAdminTestUser("peterchapati.dev@gmail.com")
    withTimeout(DEFAULT_TIMEOUT_MS) {
      orderRepo.updateOrderStatus(
        orderNumber = submission.orderId,
        newStatus = targetStatus,
        newPaymentStatus = targetPaymentStatus
      ).getOrThrow()
    }
    return customerUid to submittedOrder
  }

  @Test
  fun adminMintsOpaqueTokenOnPreparingOrder_customerObservesReadOnly_tokenContainsZeroPii() = runBlocking {
    val orderNum = "ORD-QR-${System.nanoTime() % 1000000}"
    val (_, submittedOrder) = createOrderAsCustomerAndSetStateAsAdmin(
      customerEmail = "neema.customer@example.com",
      orderNumber = orderNum,
      targetStatus = "PREPARING",
      targetPaymentStatus = "VERIFIED"
    )

    // Customer cannot mint a token
    signInTestUser("neema.customer@example.com")
    val customerQrRepo = QrVerificationRepository(firestore, auth)
    val forgeAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
      customerQrRepo.ensureOrderQrTokenAsAdmin(submittedOrder)
    }
    assertTrue("Customer must not be able to mint tokens", forgeAttempt.isFailure)

    // Verified Admin mints opaque QR token
    signInVerifiedAdminTestUser("peterchapati.dev@gmail.com")
    val adminQrRepo = QrVerificationRepository(firestore, auth)
    val minted = withTimeout(DEFAULT_TIMEOUT_MS) {
      adminQrRepo.ensureOrderQrTokenAsAdmin(submittedOrder).getOrThrow()
    }

    assertTrue("Opaque token must be >= 32 URL-safe chars", QrVerificationRepository.isValidTokenFormat(minted.token))
    assertFalse("Token must not contain order number", minted.token.contains(orderNum))
    assertFalse("Token must not contain customer phone", minted.token.contains("0712999888"))
    assertFalse("Token must not contain customer name", minted.token.contains("Neema", ignoreCase = true))
    assertFalse("Token must not contain customer email", minted.token.contains("neema"))
    assertFalse("Token must not contain Firestore paths", minted.token.contains("/"))

    // Calling ensureOrderQrTokenAsAdmin again reuses existing valid token rather than duplicating
    val secondEnsure = withTimeout(DEFAULT_TIMEOUT_MS) {
      adminQrRepo.ensureOrderQrTokenAsAdmin(submittedOrder).getOrThrow()
    }
    assertEquals(minted.token, secondEnsure.token)

    // Customer observes own active QR token read-only
    signInTestUser("neema.customer@example.com")
    val observedToken = withTimeout(FLOW_TIMEOUT_MS) {
      QrVerificationRepository(firestore, auth).observeCustomerOrderQrToken(orderNum).first { it.isSuccess && it.getOrNull() != null }
    }.getOrThrow()!!
    assertEquals(minted.token, observedToken.token)
    assertEquals(orderNum, observedToken.orderId)
  }

  @Test
  fun validAdminScan_verifiesAuthoritativeOrder_idempotentOnRepeatedScan_andLeavesOrderUntouched() = runBlocking {
    val orderNum = "ORD-SCAN-${System.nanoTime() % 1000000}"
    val (_, submittedOrder) = createOrderAsCustomerAndSetStateAsAdmin(
      customerEmail = "halima.scan@example.com",
      orderNumber = orderNum,
      targetStatus = "PREPARING",
      targetPaymentStatus = "VERIFIED"
    )

    signInVerifiedAdminTestUser("peterchapati.dev@gmail.com")
    val qrRepo = QrVerificationRepository(firestore, auth)
    val token = withTimeout(DEFAULT_TIMEOUT_MS) {
      qrRepo.ensureOrderQrTokenAsAdmin(submittedOrder).getOrThrow().token
    }

    // First scan succeeds
    val firstOutcome = withTimeout(DEFAULT_TIMEOUT_MS) { qrRepo.verifyOrderQrTokenAsAdmin(token) }
    assertTrue("Expected Verified outcome, got $firstOutcome", firstOutcome is QrVerificationOutcome.Verified)
    val firstResult = (firstOutcome as QrVerificationOutcome.Verified).result
    assertEquals(submittedOrder.orderNumber, firstResult.orderNumber)
    assertEquals(orderNum, firstResult.orderId)
    assertEquals("Neema Juma", firstResult.customerFullName)
    assertEquals(2400, firstResult.amountTzs)
    assertEquals(OrderPaymentDisplayStatus.PAID_VERIFIED, firstResult.paymentStatus)
    assertFalse(firstResult.isRepeatedScan)
    assertEquals(1, firstResult.scanCount)
    assertTrue(firstResult.dateOrderedFormatted.isNotBlank())

    // Repeated scan by second allowlisted admin increments scanCount idempotently on same document
    signInVerifiedAdminTestUser("lazarobenitho.dev@gmail.com")
    val secondRepo = QrVerificationRepository(firestore, auth)
    val secondOutcome = withTimeout(DEFAULT_TIMEOUT_MS) { secondRepo.verifyOrderQrTokenAsAdmin(token) }
    assertTrue(secondOutcome is QrVerificationOutcome.Verified)
    val secondResult = (secondOutcome as QrVerificationOutcome.Verified).result
    assertTrue(secondResult.isRepeatedScan)
    assertEquals(2, secondResult.scanCount)
    assertTrue(secondResult.usedAtFormatted.isNotBlank())

    val tokenDocAfter = firestore.collection(QrVerificationRepository.COLLECTION_QR_TOKENS)
      .document(token)
      .get()
      .awaitResult()
    assertEquals(2L, tokenDocAfter.getLong("scanCount"))

    // Verify single document exists in order_verifications for this orderId
    val verSnap = firestore.collection(QrVerificationRepository.COLLECTION_VERIFICATIONS)
      .whereEqualTo("orderId", orderNum)
      .get()
      .awaitResult()
    assertEquals(1, verSnap.documents.size)

    // Verify orders/{orderId} status & paymentStatus remain UNCHANGED
    val orderAfter = firestore.collection("orders").document(orderNum).get().awaitResult()
    assertEquals("PREPARING", orderAfter.getString("status"))
    assertEquals("VERIFIED", orderAfter.getString("paymentStatus"))
  }

  @Test
  fun paymentStatuses_areReflectedAccuratelyFromAuthoritativeOrderDocument() = runBlocking {
    val cases = listOf(
      "VERIFIED" to OrderPaymentDisplayStatus.PAID_VERIFIED,
      "PENDING_VERIFICATION" to OrderPaymentDisplayStatus.PENDING_VERIFICATION,
      "PENDING" to OrderPaymentDisplayStatus.PENDING_VERIFICATION,
      "REJECTED" to OrderPaymentDisplayStatus.REJECTED,
      "REFUNDED" to OrderPaymentDisplayStatus.REFUNDED
    )

    for ((rawPayment, expectedDisplay) in cases) {
      val orderNum = "ORD-PAY-${rawPayment.take(4)}-${System.nanoTime() % 100000}"
      val (_, submittedOrder) = createOrderAsCustomerAndSetStateAsAdmin(
        customerEmail = "paystate.customer@example.com",
        orderNumber = orderNum,
        targetStatus = "PREPARING",
        targetPaymentStatus = rawPayment
      )

      val adminQrRepo = QrVerificationRepository(firestore, auth)
      val token = adminQrRepo.ensureOrderQrTokenAsAdmin(submittedOrder).getOrThrow().token
      val outcome = adminQrRepo.verifyOrderQrTokenAsAdmin(token)
      assertTrue("Expected Verified for paymentStatus=$rawPayment, got $outcome", outcome is QrVerificationOutcome.Verified)
      assertEquals(expectedDisplay, (outcome as QrVerificationOutcome.Verified).result.paymentStatus)
    }
  }

  @Test
  fun verificationRejects_malformed_unknown_revoked_expired_nonCooking_and_unauthorizedCaller() = runBlocking {
    val orderNum = "ORD-NEG-${System.nanoTime() % 1000000}"
    val (_, cookingOrder) = createOrderAsCustomerAndSetStateAsAdmin(
      customerEmail = "neg.customer@example.com",
      orderNumber = orderNum,
      targetStatus = "PREPARING",
      targetPaymentStatus = "VERIFIED"
    )
    val orderRepo = FirestoreOrderRepository(firestore, auth)
    val qrRepo = QrVerificationRepository(firestore, auth)
    val validToken = qrRepo.ensureOrderQrTokenAsAdmin(cookingOrder).getOrThrow().token

    // 1. Malformed QR payload
    val malformedOutcome = qrRepo.verifyOrderQrTokenAsAdmin("https://evil.example.com?order=$orderNum")
    assertTrue(malformedOutcome is QrVerificationOutcome.Failed)
    assertEquals(ErrorCategory.QR_VERIFICATION, (malformedOutcome as QrVerificationOutcome.Failed).error.category)

    // 2. Unknown token
    val unknownOutcome = qrRepo.verifyOrderQrTokenAsAdmin("UnKnOwN_OpAqUe_ToKeN_1234567890_AbCdEfGhIjKl")
    assertTrue(unknownOutcome is QrVerificationOutcome.Failed)
    assertEquals(ErrorCategory.QR_VERIFICATION, (unknownOutcome as QrVerificationOutcome.Failed).error.category)

    // 3. Unauthorized customer calling verify
    signInTestUser("neg.customer@example.com")
    val customerVerifyOutcome = qrRepo.verifyOrderQrTokenAsAdmin(validToken)
    assertTrue(customerVerifyOutcome is QrVerificationOutcome.Failed)
    assertEquals(ErrorCategory.PERMISSION, (customerVerifyOutcome as QrVerificationOutcome.Failed).error.category)

    // 4. Unapproved / rejected status cannot be verified
    signInVerifiedAdminTestUser("peterchapati.dev@gmail.com")
    orderRepo.updateOrderStatus(orderNum, newStatus = "REJECTED", newPaymentStatus = "REJECTED").getOrThrow()
    val rejectedOutcome = qrRepo.verifyOrderQrTokenAsAdmin(validToken)
    assertTrue(rejectedOutcome is QrVerificationOutcome.Failed)
    assertEquals(ErrorCategory.QR_VERIFICATION, (rejectedOutcome as QrVerificationOutcome.Failed).error.category)

    // Move back to PREPARING, then test expired token
    orderRepo.updateOrderStatus(orderNum, newStatus = "PREPARING", newPaymentStatus = "VERIFIED").getOrThrow()
    firestore.collection(QrVerificationRepository.COLLECTION_QR_TOKENS)
      .document(validToken)
      .update(
        mapOf(
          "expiresAtMillis" to 1000L,
          "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
      )
      .awaitResult()
    val expiredOutcome = qrRepo.verifyOrderQrTokenAsAdmin(validToken)
    assertTrue(expiredOutcome is QrVerificationOutcome.Failed)
    assertTrue((expiredOutcome as QrVerificationOutcome.Failed).error.title.contains("Expired", ignoreCase = true))

    // Revoked token check
    val orderNum2 = "ORD-REV-${System.nanoTime() % 1000000}"
    val (_, order2) = createOrderAsCustomerAndSetStateAsAdmin(
      customerEmail = "neg.customer@example.com",
      orderNumber = orderNum2,
      targetStatus = "PREPARING",
      targetPaymentStatus = "VERIFIED"
    )
    val revokedToken = qrRepo.ensureOrderQrTokenAsAdmin(order2).getOrThrow().token
    firestore.collection(QrVerificationRepository.COLLECTION_QR_TOKENS)
      .document(revokedToken)
      .update(
        mapOf(
          "status" to "REVOKED",
          "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
      )
      .awaitResult()
    val revokedOutcome = qrRepo.verifyOrderQrTokenAsAdmin(revokedToken)
    assertTrue(revokedOutcome is QrVerificationOutcome.Failed)
    assertEquals(ErrorCategory.QR_VERIFICATION, (revokedOutcome as QrVerificationOutcome.Failed).error.category)
  }

  @Test
  fun uniqueTokensPerOrder_andCustomerWriteDeniedByRules() = runBlocking {
    val (_, ordA) = createOrderAsCustomerAndSetStateAsAdmin(
      customerEmail = "unique.customer@example.com",
      orderNumber = "ORD-UA-${System.nanoTime() % 100000}"
    )
    val (_, ordB) = createOrderAsCustomerAndSetStateAsAdmin(
      customerEmail = "unique.customer@example.com",
      orderNumber = "ORD-UB-${System.nanoTime() % 100000}"
    )

    val adminQrRepo = QrVerificationRepository(firestore, auth)
    val tokA = adminQrRepo.ensureOrderQrTokenAsAdmin(ordA).getOrThrow().token
    val tokB = adminQrRepo.ensureOrderQrTokenAsAdmin(ordB).getOrThrow().token
    assertNotEquals(tokA, tokB)

    // Customer write directly via Firestore SDK fails with PERMISSION_DENIED
    signInTestUser("unique.customer@example.com")
    val writeOutcome = runCatching {
      firestore.collection(QrVerificationRepository.COLLECTION_VERIFICATIONS)
        .document(ordA.orderId)
        .set(mapOf("orderId" to ordA.orderId))
        .awaitResult()
    }
    assertTrue(writeOutcome.isFailure)
    assertEquals(
      FirebaseFirestoreException.Code.PERMISSION_DENIED,
      writeOutcome.exceptionOrNull()?.unwrapFirestoreException()?.code
    )
    assertFalse(OrderQrEligibility.isEligibleForCustomerQr(ordA))
    assertFalse(OrderQrEligibility.isEligibleForCustomerQr(ordA.copy(status = "ACCEPTED")))
    assertTrue(OrderQrEligibility.isEligibleForCustomerQr(ordA.copy(status = "READY")))
    assertTrue(OrderQrEligibility.isEligibleForCustomerQr(ordA.copy(status = "OUT_FOR_DELIVERY")))
    assertFalse(OrderQrEligibility.isEligibleForCustomerQr(ordA.copy(status = "PAYMENT_SUBMITTED", paymentStatus = "PENDING_VERIFICATION")))
    assertFalse(OrderQrEligibility.isEligibleForCustomerQr(ordA.copy(status = "REJECTED", paymentStatus = "REJECTED")))
  }

  private companion object {
    const val DEFAULT_TIMEOUT_MS = 10000L
    const val FLOW_TIMEOUT_MS = 10000L
  }
}
