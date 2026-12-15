package com.example

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.firebase.FirestoreOrderRepository
import com.example.data.firebase.FirestoreUserRepository
import com.example.data.firebase.awaitResult
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class OrderRepositoryRuleTest : FirestoreEmulatorTestBase() {

  private fun buildSampleOrder(orderNumber: String): ActiveOrder {
    return ActiveOrder(
      orderId = orderNumber,
      orderNumber = orderNumber,
      refNumber = orderNumber,
      orderedTime = "10:45 AM",
      status = "PAYMENT_SUBMITTED",
      items = listOf(
        CartItem(
          id = "chapati",
          menuItemCode = "chapati",
          name = "Chapati",
          description = "Fresh handmade flaky chapati",
          unitPrice = 600,
          quantity = 3,
          imageRes = R.drawable.food_chapati
        )
      ),
      itemsSubtotal = 1800,
      deliveryFee = 0,
      serviceFee = 0,
      totalSpent = 1800,
      fulfillmentType = "DELIVERY",
      deliveryAddress = "Masaki, Dar es Salaam",
      paymentProvider = "Lipa Namba Mixx by Yas",
      senderName = "Alice Mushi",
      senderPhone = "+255712345678",
      paymentStatus = "PENDING_VERIFICATION"
    )
  }

  @Test
  fun createAndObserveOrder_authenticatedOwner_persistsSequentialNumberAndStreamsFromFirestore() = runBlocking {
    val aliceUid = signInTestUser("alice.orders@example.com")
    val repo = FirestoreOrderRepository(firestore, auth)

    val createResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      repo.createOrder(buildSampleOrder(""))
    }
    assertTrue("Expected order create to succeed: ${createResult.exceptionOrNull()}", createResult.isSuccess)
    val submission = createResult.getOrThrow()
    assertTrue("Expected non-blank internal orderId", submission.orderId.isNotBlank())
    assertTrue(
      "Expected sequential zero-padded orderNumber like #0001, got ${submission.orderNumber}",
      Regex("^#[0-9]{4,}$").matches(submission.orderNumber)
    )

    val observed = withTimeout(FLOW_TIMEOUT_MS) {
      repo.observeUserOrders(aliceUid).first { list -> list.any { it.orderId == submission.orderId } }
    }
    val fetched = observed.first { it.orderId == submission.orderId }
    assertEquals(submission.orderNumber, fetched.orderNumber)
    assertEquals(submission.orderNumber, fetched.refNumber)
    assertEquals(1800, fetched.totalSpent)
    assertEquals("PAYMENT_SUBMITTED", fetched.status)
    assertEquals("Chapati", fetched.items.first().name)
  }

  @Test
  fun upsertUserProfile_authenticatedOwner_createsCustomerProfileInFirestore() = runBlocking {
    val uid = signInTestUser("alice.profile@example.com")
    val firebaseUser = checkNotNull(auth.currentUser)
    val userRepo = FirestoreUserRepository(firestore)

    val upsertResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      userRepo.upsertCustomerProfile(firebaseUser, fallbackFullName = "Alice Mushi", fallbackPhone = "0712345678")
    }
    assertTrue("Expected user profile upsert to succeed: ${upsertResult.exceptionOrNull()}", upsertResult.isSuccess)
    assertEquals("CUSTOMER", upsertResult.getOrThrow().role)

    val fetched = withTimeout(DEFAULT_TIMEOUT_MS) {
      userRepo.getUserProfile(uid).getOrThrow()
    }
    assertNotNull(fetched)
    assertEquals("Alice Mushi", fetched?.fullName)
    assertEquals("CUSTOMER", fetched?.role)
  }

  @Test
  fun observeOrders_unauthenticated_failsWithPermissionDenied() = runBlocking {
    auth.signOut()
    val repo = FirestoreOrderRepository(firestore, auth)

    try {
      withTimeout(FLOW_TIMEOUT_MS) {
        repo.observeUserOrders("unauthenticated_uid").first()
      }
      fail("Expected PERMISSION_DENIED when observing orders unauthenticated")
    } catch (e: Throwable) {
      val firestoreException = e.unwrapFirestoreException()
      assertNotNull("Expected FirebaseFirestoreException cause, got: $e", firestoreException)
      assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException?.code)
    }
  }

  @Test
  fun crossUserOrderAccess_otherAuthenticatedUser_failsWithPermissionDenied() = runBlocking {
    signInTestUser("alice.cross@example.com")
    val aliceRepo = FirestoreOrderRepository(firestore, auth)
    val submission = withTimeout(DEFAULT_TIMEOUT_MS) {
      aliceRepo.createOrder(buildSampleOrder("")).getOrThrow()
    }

    signInTestUser("bob.cross@example.com")
    val bobRepo = FirestoreOrderRepository(firestore, auth)

    // Cross-user direct document read denied
    val bobReadResult = runCatching {
      withTimeout(DEFAULT_TIMEOUT_MS) {
        firestore.collection(FirestoreOrderRepository.COLLECTION_ORDERS)
          .document(submission.orderId)
          .get()
          .awaitResult()
      }
    }
    assertTrue("Expected cross-user read to fail", bobReadResult.isFailure)
    assertEquals(
      FirebaseFirestoreException.Code.PERMISSION_DENIED,
      bobReadResult.exceptionOrNull()?.unwrapFirestoreException()?.code
    )

    // Cross-user update denied
    val bobUpdateResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      bobRepo.updateOrderStatus(submission.orderId, newStatus = "COMPLETED")
    }
    assertTrue("Expected cross-user update to fail", bobUpdateResult.isFailure)
    assertEquals(
      FirebaseFirestoreException.Code.PERMISSION_DENIED,
      bobUpdateResult.exceptionOrNull()?.unwrapFirestoreException()?.code
    )

    // Cross-user delete denied
    val bobDeleteResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      bobRepo.deleteOrder(submission.orderId)
    }
    assertTrue("Expected cross-user delete to fail", bobDeleteResult.isFailure)
    assertEquals(
      FirebaseFirestoreException.Code.PERMISSION_DENIED,
      bobDeleteResult.exceptionOrNull()?.unwrapFirestoreException()?.code
    )
  }

  @Test
  fun submitPaymentAndAdminApproval_enforcesPaymentSecurityUnderRules() = runBlocking {
    signInTestUser("alice.lifecycle@example.com")
    val customerRepo = FirestoreOrderRepository(firestore, auth)

    val submission = withTimeout(DEFAULT_TIMEOUT_MS) {
      customerRepo.createOrder(buildSampleOrder("").copy(status = "PENDING_PAYMENT", paymentStatus = "PENDING"))
        .getOrThrow()
    }

    val payResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      customerRepo.submitOrderPayment(
        orderNumber = submission.orderId,
        provider = "Lipa Namba Mixx by Yas",
        senderPhone = "+255712345678",
        senderName = "Alice Mushi"
      )
    }
    assertTrue("Expected submitOrderPayment to succeed: ${payResult.exceptionOrNull()}", payResult.isSuccess)

    // Customer MUST NOT be able to self-verify payment or force COMPLETED before READY
    val customerTamperResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      customerRepo.updateOrderStatus(
        orderNumber = submission.orderId,
        newStatus = "COMPLETED",
        newPaymentStatus = "VERIFIED",
        readyTimestamp = System.currentTimeMillis()
      )
    }
    assertTrue("Expected customer self-verification/tamper to fail", customerTamperResult.isFailure)
    assertEquals(
      FirebaseFirestoreException.Code.PERMISSION_DENIED,
      customerTamperResult.exceptionOrNull()?.unwrapFirestoreException()?.code
    )

    // Verified Admin marks order READY with VERIFIED payment
    signInVerifiedAdminTestUser("peterchapati.dev@gmail.com")
    val adminRepo = FirestoreOrderRepository(firestore, auth)
    val adminReadyResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      adminRepo.updateOrderStatus(
        orderNumber = submission.orderId,
        newStatus = "READY",
        newPaymentStatus = "VERIFIED",
        readyTimestamp = System.currentTimeMillis()
      )
    }
    assertTrue("Expected verified Admin READY transition to succeed: ${adminReadyResult.exceptionOrNull()}", adminReadyResult.isSuccess)

    // Customer delete once accepted/READY is denied
    signInTestUser("alice.lifecycle@example.com")
    val deleteReadyResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      customerRepo.deleteOrder(submission.orderId)
    }
    assertTrue("Expected customer delete of READY order to fail", deleteReadyResult.isFailure)
    assertEquals(
      FirebaseFirestoreException.Code.PERMISSION_DENIED,
      deleteReadyResult.exceptionOrNull()?.unwrapFirestoreException()?.code
    )

    // Customer auto-completes once READY
    val completeResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      customerRepo.updateOrderStatus(
        orderNumber = submission.orderId,
        newStatus = "COMPLETED"
      )
    }
    assertTrue("Expected READY -> COMPLETED auto-expiration to succeed: ${completeResult.exceptionOrNull()}", completeResult.isSuccess)
  }

  @Test
  fun createOrders_acrossCustomersAndCancelled_isStrictlySequentialAndNeverReusesNumbers() = runBlocking {
    assertEquals("#0001", FirestoreOrderRepository.formatSequentialOrderNumber(1))
    assertEquals("#0012", FirestoreOrderRepository.formatSequentialOrderNumber(12))
    assertEquals("#9999", FirestoreOrderRepository.formatSequentialOrderNumber(9999))
    assertEquals("#10000", FirestoreOrderRepository.formatSequentialOrderNumber(10000))

    // Reset orders counter state cleanly in emulator isn't needed if we assert monotonic +1 progression from first created order
    signInTestUser("seq.alice.${System.nanoTime()}@example.com")
    val aliceRepo = FirestoreOrderRepository(firestore, auth)
    val first = withTimeout(DEFAULT_TIMEOUT_MS) {
      aliceRepo.createOrder(buildSampleOrder("")).getOrThrow()
    }
    val n1 = first.orderNumber.removePrefix("#").toLong()

    // Different customer must continue the global sequence, never restarting per user
    signInTestUser("seq.bob.${System.nanoTime()}@example.com")
    val bobRepo = FirestoreOrderRepository(firestore, auth)
    val second = withTimeout(DEFAULT_TIMEOUT_MS) {
      bobRepo.createOrder(buildSampleOrder("")).getOrThrow()
    }
    assertEquals(FirestoreOrderRepository.formatSequentialOrderNumber(n1 + 1), second.orderNumber)

    // Cancel and delete Bob's order (#n1+1) — number must NEVER be reused
    withTimeout(DEFAULT_TIMEOUT_MS) {
      bobRepo.updateOrderStatus(second.orderId, newStatus = "CANCELLED").getOrThrow()
      firestore.collection(FirestoreOrderRepository.COLLECTION_ORDERS).document(second.orderId).delete().awaitResult()
    }

    // Next order must advance to n1 + 2 without duplicates or reuse
    signInTestUser("seq.alice.${System.nanoTime()}@example.com")
    val third = withTimeout(DEFAULT_TIMEOUT_MS) {
      aliceRepo.createOrder(buildSampleOrder("")).getOrThrow()
    }
    assertEquals(FirestoreOrderRepository.formatSequentialOrderNumber(n1 + 2), third.orderNumber)
    assertTrue("Internal doc IDs must remain distinct", first.orderId != third.orderId && second.orderId != third.orderId)
  }

  @Test
  fun upsertUserProfile_existingProfile_updatesWithoutViolatingRoleImmutability() = runBlocking {
    val uid = signInTestUser("alice.update@example.com")
    val firebaseUser = checkNotNull(auth.currentUser)
    val userRepo = FirestoreUserRepository(firestore)

    withTimeout(DEFAULT_TIMEOUT_MS) {
      userRepo.upsertCustomerProfile(firebaseUser, fallbackFullName = "Alice Initial", fallbackPhone = "0711111111")
        .getOrThrow()
    }

    val secondUpsert = withTimeout(DEFAULT_TIMEOUT_MS) {
      userRepo.upsertCustomerProfile(firebaseUser, fallbackFullName = "Alice Updated", fallbackPhone = "0722222222")
    }
    assertTrue("Expected profile update to succeed: ${secondUpsert.exceptionOrNull()}", secondUpsert.isSuccess)

    val fetched = withTimeout(DEFAULT_TIMEOUT_MS) {
      userRepo.getUserProfile(uid).getOrThrow()
    }
    assertEquals("Alice Updated", fetched?.fullName)
    assertEquals("0722222222", fetched?.phone)
    assertEquals("CUSTOMER", fetched?.role)
  }

  @Test
  fun publicMenuAndBusinessSettings_unauthenticatedQueries_succeed() = runBlocking {
    auth.signOut()
    val menuRepo = com.example.data.firebase.FirestoreMenuRepository(firestore)
    val settingsRepo = com.example.data.firebase.BusinessSettingsRepository(firestore)

    val menuResult = withTimeout(DEFAULT_TIMEOUT_MS) { menuRepo.getMenuItems() }
    assertTrue("Expected public menu query to succeed: ${menuResult.exceptionOrNull()}", menuResult.isSuccess)

    val settingsResult = withTimeout(DEFAULT_TIMEOUT_MS) { settingsRepo.getBusinessSettings() }
    assertTrue("Expected public business_settings query to succeed: ${settingsResult.exceptionOrNull()}", settingsResult.isSuccess)
  }

  @Test
  fun getAllUsers_regularCustomer_failsWithPermissionDenied() = runBlocking {
    signInTestUser("regular.customer@example.com")
    val userRepo = FirestoreUserRepository(firestore)

    val result = withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.getAllUsers() }
    assertTrue("Expected regular customer listing /users to fail", result.isFailure)
    val firestoreException = result.exceptionOrNull()?.unwrapFirestoreException()
    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException?.code)
  }

  @Test
  fun observeAllUsersAndOrders_verifiedAdmin_listsCustomersAndCountsOrders() = runBlocking {
    val aliceUid = signInTestUser("alice.directory@example.com")
    val aliceUser = checkNotNull(auth.currentUser)
    val userRepo = FirestoreUserRepository(firestore)
    val orderRepo = FirestoreOrderRepository(firestore, auth)

    val suffix = System.nanoTime() % 1000000
    withTimeout(DEFAULT_TIMEOUT_MS) {
      userRepo.upsertCustomerProfile(aliceUser, fallbackFullName = "Alice Directory", fallbackPhone = "0712000111").getOrThrow()
      orderRepo.createOrder(buildSampleOrder("ORD-DIR-1-$suffix")).getOrThrow()
      orderRepo.createOrder(buildSampleOrder("ORD-DIR-2-$suffix")).getOrThrow()
    }

    signInVerifiedAdminTestUser("peterchapati.dev@gmail.com")

    val allUsers = withTimeout(FLOW_TIMEOUT_MS) {
      userRepo.observeAllUsers().first { list -> list.any { it.uid == aliceUid } }
    }
    val aliceProfile = allUsers.first { it.uid == aliceUid }
    assertEquals("Alice Directory", aliceProfile.fullName)
    assertEquals("0712000111", aliceProfile.phone)

    val allOrders = withTimeout(FLOW_TIMEOUT_MS) {
      orderRepo.observeAllOrders().first { list ->
        list.count { it.userId == aliceUid } >= 2
      }
    }
    val aliceOrderCount = allOrders.count { it.userId == aliceUid }
    assertTrue("Expected at least 2 orders for Alice, found $aliceOrderCount", aliceOrderCount >= 2)
  }

  @Test
  fun secondAdmin_verifiedAndUnverified_enforcesEmailVerificationAndAdminAccess() = runBlocking {
    val secondAdminEmail = "lazarobenitho.dev@gmail.com"
    val userRepo = FirestoreUserRepository(firestore)
    val orderRepo = FirestoreOrderRepository(firestore, auth)

    // Ensure emailVerified=false on Auth Emulator, then confirm firestore.rules rejects unverified admin
    val uid = signInTestUser(secondAdminEmail)
    val user = checkNotNull(auth.currentUser)
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
      val url = java.net.URL("http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/projects/demo-no-project/accounts:update")
      val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
        requestMethod = "POST"
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Authorization", "Bearer owner")
        doOutput = true
        connectTimeout = 3000
        readTimeout = 3000
      }
      conn.outputStream.use { it.write("""{"localId":"$uid","emailVerified":false}""".toByteArray(Charsets.UTF_8)) }
      check(conn.responseCode in 200..299)
      conn.disconnect()
      user.reload().awaitResult()
      user.getIdToken(true).awaitResult()
    }
    val unverifiedCheck = withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.getAllUsers() }
    assertTrue("Unverified admin email must be denied listing /users", unverifiedCheck.isFailure)
    val code = unverifiedCheck.exceptionOrNull()?.unwrapFirestoreException()?.code
    assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, code)

    // Verified allowlisted second admin email succeeds on admin reads
    signInVerifiedAdminTestUser(secondAdminEmail)
    val verifiedUsers = withTimeout(DEFAULT_TIMEOUT_MS) { userRepo.getAllUsers() }
    assertTrue("Verified second admin should list users: ${verifiedUsers.exceptionOrNull()}", verifiedUsers.isSuccess)
    val observedOrders = withTimeout(FLOW_TIMEOUT_MS) { orderRepo.observeAllOrders().first() }
    assertNotNull(observedOrders)
  }

  @Test
  fun upsertMenuItem_preservesFullDataUriAndUpdatesAcrossEdits() = runBlocking {
    signInVerifiedAdminTestUser("peterchapati.dev@gmail.com")
    val menuRepo = com.example.data.firebase.FirestoreMenuRepository(firestore)

    val suffix = System.nanoTime() % 1000000
    val itemCodeA = "custom_mandazi_$suffix"
    val itemCodeB = "custom_vitumbua_$suffix"
    val imageUriA = "data:image/jpeg;base64," + "A".repeat(3600)
    val imageUriB = "data:image/jpeg;base64," + "B".repeat(4200)
    val editedImageUriA = "data:image/jpeg;base64," + "C".repeat(3800)

    val itemA = com.example.ui.home.MenuItem(
      id = itemCodeA,
      name = "Mandazi Test",
      subtitle = "Warm coconut mandazi",
      priceTzs = 1200,
      imageRes = R.drawable.food_chapati,
      imageUrl = imageUriA,
      displayOrder = 10,
      isAvailable = true
    )
    val itemB = itemA.copy(
      id = itemCodeB,
      name = "Vitumbua Test",
      imageUrl = imageUriB,
      displayOrder = 11
    )

    assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { menuRepo.upsertMenuItem(itemA) }.isSuccess)
    assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { menuRepo.upsertMenuItem(itemB) }.isSuccess)

    val loadedAfterCreate = withTimeout(DEFAULT_TIMEOUT_MS) { menuRepo.getMenuItems() }.getOrThrow()
    val savedA = loadedAfterCreate.first { it.id == itemCodeA }
    val savedB = loadedAfterCreate.first { it.id == itemCodeB }
    assertEquals("Full inline image URI for product A must not be truncated", imageUriA, savedA.imageUrl)
    assertEquals("Full inline image URI for product B must remain distinct", imageUriB, savedB.imageUrl)

    // Edit product A's photo and verify live sync reads the new photo while product B keeps its own
    assertTrue(
      withTimeout(DEFAULT_TIMEOUT_MS) {
        menuRepo.upsertMenuItem(itemA.copy(imageUrl = editedImageUriA))
      }.isSuccess
    )
    val loadedAfterEdit = withTimeout(FLOW_TIMEOUT_MS) {
      menuRepo.observeMenuItems().first { list ->
        list.any { it.id == itemCodeA && it.imageUrl == editedImageUriA }
      }
    }
    assertEquals(editedImageUriA, loadedAfterEdit.first { it.id == itemCodeA }.imageUrl)
    assertEquals(imageUriB, loadedAfterEdit.first { it.id == itemCodeB }.imageUrl)

    // Oversized inline URI (> 200,000 chars) must fail clearly instead of silently corrupting via truncation
    val oversizedUri = "data:image/jpeg;base64," + "Z".repeat(205_000)
    val oversizedResult = withTimeout(DEFAULT_TIMEOUT_MS) {
      menuRepo.upsertMenuItem(itemA.copy(imageUrl = oversizedUri))
    }
    assertTrue("Expected oversized inline URI to fail cleanly", oversizedResult.isFailure)
  }

  private companion object {
    const val DEFAULT_TIMEOUT_MS = 10000L
    const val FLOW_TIMEOUT_MS = 10000L
  }
}
