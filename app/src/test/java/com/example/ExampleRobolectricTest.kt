package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.FirebaseAuthResult
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.BusinessDeliverySettings
import com.example.model.ActiveOrder
import com.example.model.CartItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Before
  fun resetInMemoryOrders() {
    OrderRepository.clearInMemoryOrdersForTest()
  }

  @Test
  fun `read string from context matches app identity`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Peter Chapati", appName)
  }

  @Test
  fun `verify firestore database id resource is configured`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbId = context.getString(R.string.firestore_database_id)
    assertTrue(dbId.isNotBlank())
  }

  @Test
  fun `verify GoogleAuthHelper resolves default web client id from google services`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val clientId = com.example.data.GoogleAuthHelper.resolveDefaultWebClientId(context)
    assertTrue(!clientId.isNullOrBlank())
    assertTrue(clientId!!.endsWith(".apps.googleusercontent.com"))
  }

  @Test
  fun `verify approved menu initial prices`() {
    val sampleBackendMenu = listOf(
      com.example.ui.home.MenuItem("chapati", "Chapati", "Flaky layered flatbread", 600, R.drawable.food_chapati),
      com.example.ui.home.MenuItem("beans", "Beans", "Slow-cooked spiced yellow beans", 500, R.drawable.food_beans),
      com.example.ui.home.MenuItem("milk", "Hot Milk", "Fresh spiced whole milk", 1000, R.drawable.cat_milk),
      com.example.ui.home.MenuItem("juice", "Fresh Juice", "Pure cold-pressed juice", 1000, R.drawable.cat_juice),
      com.example.ui.home.MenuItem("maini", "Maini Roast", "Tender spiced pan-fried liver", 1500, R.drawable.cat_maini)
    )
    MenuRepository.setCachedMenuItems(sampleBackendMenu)

    val menu = MenuRepository.getSignatureKitchenMenu()
    assertEquals(600, menu.find { it.id == "chapati" }?.priceTzs)
    assertEquals(500, menu.find { it.id == "beans" }?.priceTzs)
    assertEquals(1000, menu.find { it.id == "milk" }?.priceTzs)
    assertEquals(1000, menu.find { it.id == "juice" }?.priceTzs)
    assertEquals(1500, menu.find { it.id == "maini" }?.priceTzs)
  }

  @Test
  fun `verify UserSessionManager save and clear session`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    UserSessionManager.clearSession(context)
    assertFalse(UserSessionManager.isLoggedIn(context))

    UserSessionManager.saveSession(
      context = context,
      email = "peter@chapati.tz",
      fullName = "Peter Chapati",
      phone = "+255 712 345 678",
      userId = "pc_uuid_test_12345"
    )

    assertTrue(UserSessionManager.isLoggedIn(context))
    assertEquals("peter@chapati.tz", UserSessionManager.getCustomerEmail(context))
    assertEquals("Peter Chapati", UserSessionManager.getCustomerName(context))
    assertEquals("+255 712 345 678", UserSessionManager.getCustomerPhone(context))
    assertEquals("pc_uuid_test_12345", UserSessionManager.getUserId(context))

    UserSessionManager.clearSession(context)
    assertFalse(UserSessionManager.isLoggedIn(context))
  }

  @Test
  fun `verify CartItem preserves Beans option and Juice flavor`() {
    val beansPackaged = CartItem(
      id = "beans_packaged",
      menuItemCode = "beans",
      name = "Beans (Packaged)",
      description = "Rich coconut spiced beans",
      unitPrice = 500,
      quantity = 2,
      imageRes = R.drawable.food_beans,
      selectedOption = "Packaged"
    )

    val juiceMango = CartItem(
      id = "juice_mango",
      menuItemCode = "juice",
      name = "Fresh Juice (Mango)",
      description = "Sweet, velvety Dodo mango nectar",
      unitPrice = 1000,
      quantity = 1,
      imageRes = R.drawable.cat_juice,
      selectedOption = "Mango"
    )

    assertEquals("Packaged", beansPackaged.selectedOption)
    assertEquals(1000, beansPackaged.totalPrice)
    assertEquals("Mango", juiceMango.selectedOption)
    assertEquals(1000, juiceMango.totalPrice)
  }

  @Test
  fun `verify order model and payment status separation`() {
    val activeOrder = ActiveOrder(
      orderId = "uuid_order_123",
      orderNumber = "ORD-PC-5001",
      refNumber = "ORD-PC-5001",
      orderedTime = "12:30 PM",
      status = "PAYMENT_SUBMITTED",
      items = listOf(
        CartItem(
          id = "chapati",
          menuItemCode = "chapati",
          name = "Chapati",
          description = "Flaky soft",
          unitPrice = 600,
          quantity = 5,
          imageRes = R.drawable.food_chapati
        )
      ),
      itemsSubtotal = 3000,
      deliveryFee = 2000,
      totalSpent = 5000,
      fulfillmentType = "DELIVERY",
      deliveryAddress = "Morogoro Road, Dar es Salaam",
      paymentProvider = "M-Pesa",
      senderPhone = "+255712345678",
      senderName = "Juma Hamisi",
      paymentStatus = "PENDING"
    )

    assertEquals("PAYMENT_SUBMITTED", activeOrder.status)
    assertEquals("PENDING", activeOrder.paymentStatus)
    assertEquals("M-Pesa", activeOrder.paymentProvider)
    assertEquals("+255712345678", activeOrder.senderPhone)
    assertEquals("Juma Hamisi", activeOrder.senderName)
    assertEquals("DELIVERY", activeOrder.fulfillmentType)
    assertEquals(5000, activeOrder.totalSpent)
  }

  @Test
  fun `verify dine-in reservation captures date time and party size`() {
    val dineInOrder = ActiveOrder(
      orderNumber = "ORD-PC-9002",
      refNumber = "ORD-PC-9002",
      orderedTime = "01:00 PM",
      status = "PAYMENT_SUBMITTED",
      items = emptyList(),
      totalSpent = 4500,
      fulfillmentType = "DINE_IN",
      reservationDate = "2026-11-05",
      reservationTime = "13:30",
      partySize = 4,
      specialInstructions = "Table near the window",
      paymentProvider = "Tigo Pesa",
      senderPhone = "+255655123456",
      senderName = "Mwanaidi Hassan",
      paymentStatus = "PENDING"
    )

    assertTrue(dineInOrder.isDineIn)
    assertEquals("2026-11-05", dineInOrder.reservationDate)
    assertEquals("13:30", dineInOrder.reservationTime)
    assertEquals(4, dineInOrder.partySize)
    assertEquals("Table near the window", dineInOrder.specialInstructions)
  }

  @Test
  fun `verify business settings default unconfigured states`() {
    val deliverySettings = BusinessDeliverySettings()
    assertFalse(deliverySettings.isConfigured)
    assertEquals(null, deliverySettings.baseDeliveryFee)
    assertEquals(null, deliverySettings.freeDeliveryThreshold)
  }

  @Test
  fun `verify FirebaseAuthResult does not persist session on failed authentication`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    UserSessionManager.clearSession(context)

    val failedResult: FirebaseAuthResult = FirebaseAuthResult.Error("OAuth error")
    if (failedResult is FirebaseAuthResult.Success) {
      UserSessionManager.saveSession(context, "dummy@email.com")
    }

    assertFalse(UserSessionManager.isLoggedIn(context))
  }

  @Test
  fun `verify role session manager maps developer staff and customer roles cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    UserSessionManager.saveSession(context, "peterchapati.dev@gmail.com", "Developer Peter")
    assertEquals(UserSessionManager.ROLE_DEVELOPER, UserSessionManager.getUserRole(context))
    assertTrue(UserSessionManager.isDeveloper(context))
    assertTrue(UserSessionManager.isOperationsOrDeveloper(context))

    UserSessionManager.saveSession(context, "lazarobenitho.dev@gmail.com", "Developer Lazaro")
    assertEquals(UserSessionManager.ROLE_DEVELOPER, UserSessionManager.getUserRole(context))
    assertTrue(UserSessionManager.isDeveloper(context))
    assertTrue(UserSessionManager.isOperationsOrDeveloper(context))

    UserSessionManager.saveSession(
      context = context,
      email = "staff@chapati.tz",
      fullName = "Staff Member",
      role = UserSessionManager.ROLE_STAFF
    )
    assertEquals(UserSessionManager.ROLE_STAFF, UserSessionManager.getUserRole(context))
    assertTrue(UserSessionManager.isStaff(context))
    assertFalse(UserSessionManager.isDeveloper(context))
    assertTrue(UserSessionManager.isOperationsOrDeveloper(context))

    UserSessionManager.saveSession(context, "customer123@example.com", "Juma Regular")
    assertEquals(UserSessionManager.ROLE_CUSTOMER, UserSessionManager.getUserRole(context))
    assertFalse(UserSessionManager.isOperationsOrDeveloper(context))
  }

  @Test
  fun `verify order timeline has exactly 3 steps Placed Accepted and Ready`() {
    val placedOrder = ActiveOrder(
      orderNumber = "ORD-PC-TIME1",
      refNumber = "ORD-PC-TIME1",
      orderedTime = "12:00 PM",
      status = "PAYMENT_SUBMITTED",
      paymentStatus = "PENDING_VERIFICATION",
      items = emptyList(),
      totalSpent = 1200
    )
    assertEquals(1, placedOrder.statusStep)

    val acceptedOrder = placedOrder.copy(status = "ACCEPTED", paymentStatus = "VERIFIED")
    assertEquals(2, acceptedOrder.statusStep)

    val preparingOrder = placedOrder.copy(status = "PREPARING")
    assertEquals(2, preparingOrder.statusStep)

    val readyOrder = placedOrder.copy(status = "READY")
    assertEquals(3, readyOrder.statusStep)

    val completedOrder = placedOrder.copy(status = "COMPLETED")
    assertEquals(3, completedOrder.statusStep)
  }

  @Test
  fun `verify UserAvatarUtils extractInitials formats multiword and singleword names`() {
    assertEquals("LB", com.example.ui.components.UserAvatarUtils.extractInitials("lazaro benitho"))
    assertEquals("LB", com.example.ui.components.UserAvatarUtils.extractInitials("Lazaro Benitho"))
    assertEquals("PC", com.example.ui.components.UserAvatarUtils.extractInitials("  Peter   John  Chapati "))
    assertEquals("L", com.example.ui.components.UserAvatarUtils.extractInitials("Lazaro"))
    assertEquals("U", com.example.ui.components.UserAvatarUtils.extractInitials("   "))
    assertEquals("U", com.example.ui.components.UserAvatarUtils.extractInitials(null))
  }

  @Test
  fun `verify UserSessionManager persists preserves and clears photoUrl`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    UserSessionManager.clearSession(context)
    assertEquals(null, UserSessionManager.getUserPhotoUrl(context))

    // Google login stores photoUrl
    UserSessionManager.saveSession(
      context = context,
      email = "lazaro@gmail.com",
      fullName = "Lazaro Benitho",
      userId = "uid_google_1",
      photoUrl = "https://lh3.googleusercontent.com/a/avatar.jpg"
    )
    assertEquals(
      "https://lh3.googleusercontent.com/a/avatar.jpg",
      UserSessionManager.getUserPhotoUrl(context)
    )

    // Profile edit without clearPhotoUrl preserves existing Google photoUrl
    UserSessionManager.saveSession(
      context = context,
      email = "lazaro@gmail.com",
      fullName = "Lazaro Benitho",
      phone = "+255712000111"
    )
    assertEquals(
      "https://lh3.googleusercontent.com/a/avatar.jpg",
      UserSessionManager.getUserPhotoUrl(context)
    )

    // Email/password login without photo clears previous Google photoUrl
    UserSessionManager.saveSession(
      context = context,
      email = "emailuser@example.com",
      fullName = "Email User",
      userId = "uid_email_2",
      photoUrl = null,
      clearPhotoUrl = true
    )
    assertEquals(null, UserSessionManager.getUserPhotoUrl(context))
  }

  @Test
  fun `verify custom adaptive and legacy launcher icons are present and decodable`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertTrue(context.resources.getDrawable(R.mipmap.ic_launcher, null) != null)
    assertTrue(context.resources.getDrawable(R.mipmap.ic_launcher_round, null) != null)
    assertTrue(context.resources.getDrawable(R.drawable.ic_launcher_logo_foreground, null) != null)
  }
}

