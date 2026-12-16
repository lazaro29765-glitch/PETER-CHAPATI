package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.OrderRepository
import com.example.data.UserSessionManager
import com.example.data.payment.PaymentGatewayRepository
import com.example.domain.InputValidator
import com.example.domain.OrderPolicy
import com.example.domain.PricingCalculator
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.util.SecurePrefsHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityIsolationAndAuditTest {

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    UserSessionManager.clearSession(context)
    OrderRepository.clearInMemoryOrdersForTest()
  }

  @After
  fun tearDown() {
    UserSessionManager.clearSession(context)
    OrderRepository.clearInMemoryOrdersForTest()
  }

  @Test
  fun sessionSwitch_purgesPreviousCustomersSavedPaymentMethodsAndProfileData() {
    // Customer A logs in and saves payment method + dismissed announcement
    UserSessionManager.saveSession(
      context = context,
      email = "customer.a@example.com",
      fullName = "Amina Hassan",
      phone = "0712000111",
      userId = "uid_customer_a",
      role = UserSessionManager.ROLE_CUSTOMER
    )
    UserSessionManager.savePaymentMethod(
      context = context,
      phone = "0712000111",
      name = "Amina Hassan",
      provider = "M-Pesa"
    )
    UserSessionManager.markAnnouncementDismissed(context, "ann_100")
    assertEquals(1, UserSessionManager.getSavedPaymentMethods(context).size)
    assertEquals("0712000111", UserSessionManager.getSavedPaymentPhone(context))
    assertEquals("ann_100", UserSessionManager.getDismissedAnnouncementId(context))

    // Switching to Customer B MUST purge Customer A's payment methods and profile overrides immediately
    UserSessionManager.saveSession(
      context = context,
      email = "customer.b@example.com",
      fullName = "Baraka Juma",
      userId = "uid_customer_b",
      role = UserSessionManager.ROLE_CUSTOMER
    )
    assertTrue(
      "Customer B must never inherit Customer A's payment methods",
      UserSessionManager.getSavedPaymentMethods(context).isEmpty()
    )
    assertEquals("", UserSessionManager.getSavedPaymentPhone(context))
    assertEquals("Baraka Juma", UserSessionManager.getSavedPaymentName(context))
    assertEquals("", UserSessionManager.getCustomerPhone(context))
    assertNull(UserSessionManager.getDismissedAnnouncementId(context))
  }

  @Test
  fun mismatchedPaymentOwnerUid_isAutoPurgedOnRead() {
    UserSessionManager.saveSession(
      context = context,
      email = "customer.a@example.com",
      fullName = "Amina Hassan",
      userId = "uid_customer_a",
      role = UserSessionManager.ROLE_CUSTOMER
    )
    UserSessionManager.savePaymentMethod(
      context = context,
      phone = "0712000111",
      name = "Amina Hassan",
      provider = "M-Pesa"
    )
    // Simulate stale or externally restored customer_user_id mismatch
    context.getSharedPreferences("peter_chapati_session_prefs", Context.MODE_PRIVATE)
      .edit()
      .putString("customer_user_id", "uid_customer_c")
      .apply()

    assertTrue(UserSessionManager.getSavedPaymentMethods(context).isEmpty())
    assertEquals("", UserSessionManager.getSavedPaymentPhone(context))
  }

  @Test
  fun securePrefsHelper_encryptsAndDecryptsAndFallsBackSafelyOnLegacyPlaintext() {
    val secret = "0712999888"
    val encrypted = SecurePrefsHelper.encrypt(secret)
    assertTrue(encrypted.startsWith("enc_v1:") || encrypted.startsWith("plain_v1:"))
    assertEquals(secret, SecurePrefsHelper.decrypt(encrypted))
    // Legacy plaintext stored before encryption rollout remains readable
    assertEquals(secret, SecurePrefsHelper.decrypt(secret))
  }

  @Test
  fun completeOrder_withDifferentOrderUserId_neverLeaksSessionCustomerName() {
    UserSessionManager.saveSession(
      context = context,
      email = "peterchapati.dev@gmail.com",
      fullName = "Peter Admin",
      userId = "uid_admin",
      role = UserSessionManager.ROLE_CUSTOMER
    )
    val otherCustomerOrder = ActiveOrder(
      orderId = "ord_other_1",
      orderNumber = "#0042",
      refNumber = "#0042",
      orderedTime = "2:00 PM",
      status = "READY",
      items = listOf(
        CartItem(
          id = "chapati",
          menuItemCode = "chapati",
          name = "Chapati",
          description = "Flaky",
          unitPrice = 600,
          quantity = 2,
          imageRes = R.drawable.food_chapati
        )
      ),
      itemsSubtotal = 1200,
      deliveryFee = 0,
      totalSpent = 1200,
      senderName = "",
      userId = "uid_customer_b"
    )
    OrderRepository.setInMemoryOrdersForTest(listOf(otherCustomerOrder))
    OrderRepository.completeOrder(context, otherCustomerOrder)
    val pastOrder = OrderRepository.getPastOrders(context).first()
    assertEquals("", pastOrder.customerName)
  }

  @Test
  fun pricingCalculator_validatesLineItemsFeesAndTamperedTotals() {
    val items = listOf(
      CartItem("chapati", "chapati", "Chapati", "", 600, 3, R.drawable.food_chapati),
      CartItem("beans", "beans", "Beans", "", 500, 2, R.drawable.food_beans)
    )
    val subtotal = PricingCalculator.computeItemsSubtotal(items)
    assertEquals(2800, subtotal)
    assertEquals(1500, PricingCalculator.computeEffectiveDeliveryFee(isDelivery = true, configuredBaseFee = 1500, freeDeliveryThreshold = 5000, itemsSubtotal = subtotal))
    assertEquals(0, PricingCalculator.computeEffectiveDeliveryFee(isDelivery = false, configuredBaseFee = 1500, freeDeliveryThreshold = 5000, itemsSubtotal = subtotal))
    assertEquals(4500, PricingCalculator.computeTotal(itemsSubtotal = 2800, deliveryFee = 1500, serviceFee = 200))

    val validOrder = ActiveOrder(
      orderId = "ord_1",
      orderNumber = "#0001",
      refNumber = "#0001",
      orderedTime = "10:00 AM",
      status = "PENDING_PAYMENT",
      items = items,
      itemsSubtotal = 2800,
      deliveryFee = 1500,
      serviceFee = 200,
      totalSpent = 4500
    )
    assertTrue(PricingCalculator.hasConsistentTotals(validOrder))
    assertFalse(PricingCalculator.hasConsistentTotals(validOrder.copy(totalSpent = 1)))
    assertFalse(PricingCalculator.hasConsistentTotals(validOrder.copy(totalSpent = -100)))
  }

  @Test
  fun orderPolicy_enforcesSixPmCookingDeleteCutoffAndFutureReservationDates() {
    val cal1659 = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, 16)
      set(Calendar.MINUTE, 59)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val cal1700 = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, 17)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val tomorrowCal = (cal1700.clone() as Calendar).apply {
      add(Calendar.DAY_OF_YEAR, 1)
    }
    val tomorrowDate = String.format(
      java.util.Locale.US,
      "%04d-%02d-%02d",
      tomorrowCal.get(Calendar.YEAR),
      tomorrowCal.get(Calendar.MONTH) + 1,
      tomorrowCal.get(Calendar.DAY_OF_MONTH)
    )
    val todayOrder = ActiveOrder(
      orderId = "ord_del_1",
      orderNumber = "#0010",
      refNumber = "#0010",
      orderedTime = "1:00 PM",
      status = "PAYMENT_SUBMITTED",
      items = listOf(CartItem("chapati", "chapati", "Chapati", "", 600, 1, R.drawable.food_chapati)),
      itemsSubtotal = 600,
      totalSpent = 600
    )
    assertTrue(OrderPolicy.canDeletePlacedOrder(todayOrder, cal1659.timeInMillis))
    assertFalse(OrderPolicy.canDeletePlacedOrder(todayOrder, cal1700.timeInMillis))
    // Future reservation date remains deletable past 5 PM
    assertTrue(
      OrderPolicy.canDeletePlacedOrder(
        todayOrder.copy(fulfillmentType = "DINE_IN", reservationDate = tomorrowDate),
        cal1700.timeInMillis
      )
    )
    // READY, COMPLETED, PROCESSING, and PAID orders cannot be deleted at any time
    assertFalse(
      OrderPolicy.canDeletePlacedOrder(todayOrder.copy(status = "READY"), cal1659.timeInMillis)
    )
    assertFalse(
      OrderPolicy.canDeletePlacedOrder(todayOrder.copy(status = "COMPLETED"), cal1659.timeInMillis)
    )
    assertFalse(
      OrderPolicy.canDeletePlacedOrder(
        todayOrder.copy(status = "PENDING_PAYMENT", paymentStatus = "PROCESSING"),
        cal1659.timeInMillis
      )
    )
    assertFalse(
      OrderPolicy.canDeletePlacedOrder(
        todayOrder.copy(status = "PAYMENT_VERIFIED", paymentStatus = "PAID"),
        cal1659.timeInMillis
      )
    )
    assertEquals(
      2,
      todayOrder.copy(status = "PAYMENT_VERIFIED", paymentStatus = "PAID").statusStep
    )
  }

  @Test
  fun inputValidator_sanitizesAndRejectsUnsafeInputs() {
    assertTrue(InputValidator.isValidEmail("customer.test@chapati.co.tz"))
    assertFalse(InputValidator.isValidEmail("not-an-email"))
    assertTrue(InputValidator.isValidDocumentId("order_123-ABC.doc"))
    assertFalse(InputValidator.isValidDocumentId("../evil/path"))
    assertFalse(InputValidator.isValidDocumentId(""))
    assertNull(InputValidator.validatePasswordStrength("StrongPass1"))
    assertEquals(
      "Password must include both letters and numbers.",
      InputValidator.validatePasswordStrength("passwordonly")
    )
    assertEquals("Hello  World", InputValidator.sanitizeSingleLine("  Hello\u0000\nWorld  ", 50))
    assertEquals("+255 712-345-678", InputValidator.sanitizePhone("+255 712-345-678!@#", 20))
  }

  @Test
  fun paymentGatewayRepository_rejectsInsecureOrBlankUrlsAndAllowsHttps() {
    assertFalse(PaymentGatewayRepository.isConfigured(""))
    assertEquals("", PaymentGatewayRepository.configuredBaseUrl("   "))
    assertFalse(PaymentGatewayRepository.isConfigured("http://untrusted-gateway.example.com"))
    assertTrue(PaymentGatewayRepository.isConfigured("https://peter-chapati-pay.workers.dev/"))
    assertEquals(
      "https://peter-chapati-pay.workers.dev",
      PaymentGatewayRepository.configuredBaseUrl(" https://peter-chapati-pay.workers.dev/ ")
    )
    assertTrue(PaymentGatewayRepository.isConfigured("http://127.0.0.1:8787"))
  }
}
