package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.location.Address
import android.location.Location
import android.location.LocationManager
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.MenuRepository
import com.example.data.MobilePaymentNetwork
import com.example.data.OrderRepository
import com.example.data.StorefrontConfigRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.AppError
import com.example.data.firebase.ContactInfo
import com.example.data.firebase.ErrorCategory
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.model.PastOrder
import com.example.ui.account.AccountScreen
import com.example.ui.cart.CartScreen
import com.example.ui.cart.isValidEveningReservationTime
import com.example.ui.components.AppErrorCard
import com.example.ui.components.AppPullToRefreshBox
import com.example.ui.components.CartFlyController
import com.example.ui.components.CartFlyOverlayLayer
import com.example.ui.components.LocalCartFlyController
import com.example.ui.components.LocalStaggerReplayEpoch
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.rememberCartFlyController
import com.example.ui.components.staggeredEntrance
import com.example.ui.home.HomeScreen
import com.example.ui.home.MenuItem
import com.example.ui.home.NavigationTab
import com.example.ui.home.rankAssistedSearchMatches
import com.example.ui.orders.OrdersScreen
import com.example.ui.product.ProductDetailScreen
import com.example.ui.theme.PeterChapatiTheme
import com.example.util.LocationHelper
import com.example.util.NotificationHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
class CustomerFixesRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private lateinit var context: Context

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    if (FirebaseApp.getApps(context).isEmpty()) {
      val resId = context.resources.getIdentifier("firestore_database_id", "string", context.packageName)
      val databaseId = if (resId != 0) context.getString(resId) else "demo-database"
      val app = FirebaseApp.initializeApp(
        context,
        FirebaseOptions.Builder()
          .setApplicationId("com.aistudio.monarch.bxqa")
          .setProjectId("demo-no-project")
          .setApiKey("fake-api-key-for-emulator")
          .build()
      )
      val firestore = FirebaseFirestore.getInstance(app, databaseId)
      firestore.useEmulator("127.0.0.1", 8085)
      firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
        .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
        .build()
      FirebaseAuth.getInstance(app).useEmulator("127.0.0.1", 9099)
    }
    OrderRepository.clearInMemoryOrdersForTest()
    UserSessionManager.clearSession(context)
    StorefrontConfigRepository.resetForTest()
    MenuRepository.resetForTest()
  }

  @Test
  fun homeScreen_hidesDeliveringToLabel_andSwipesBlueBannerBothDirectionsImmediately() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        HomeScreen(
          currentLocationAddress = "Mikocheni B, Dar es Salaam",
          userName = "Amina"
        )
      }
    }
    composeTestRule.waitForIdle()

    // 1. "Delivering to" and location row are removed; clean "Are you hungry? Order now." prompt appears instead
    assertEquals(0, composeTestRule.onAllNodesWithText("Delivering to").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("location_selector_row").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("home_current_location_text", useUnmergedTree = true).fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("home_hungry_prompt", useUnmergedTree = true)
      .assertIsDisplayed()
      .assertTextEquals("Are you hungry? Order now.")

    // 2. Banner starts on first banner and responds immediately to swipe left and swipe right
    val banners = StorefrontConfigRepository.promoBannersFlow.value
    assertTrue("Expected at least 2 promo banners", banners.size >= 2)
    val firstBannerTag = "promo_banner_${banners[0].id}"
    val secondBannerTag = "promo_banner_${banners[1].id}"

    composeTestRule.onNodeWithTag(firstBannerTag).assertIsDisplayed()

    // 2a. Auto-advances every 3 seconds when idle
    composeTestRule.mainClock.advanceTimeBy(3600L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag(secondBannerTag).assertIsDisplayed()

    // 2b. Swiping right immediately returns to first banner without waiting 3 seconds
    composeTestRule.onNodeWithTag("promo_banner_pager").performTouchInput { swipeRight() }
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag(firstBannerTag).assertIsDisplayed()

    // 2c. Swiping left immediately moves to second banner (delivery banner) and renders its Lottie animation
    composeTestRule.onNodeWithTag("promo_banner_pager").performTouchInput { swipeLeft() }
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag(secondBannerTag).assertIsDisplayed()
    if (banners[1].id == "banner_delivery") {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val rawLottie = context.resources.openRawResource(R.raw.banner_delivery_man).bufferedReader().use { it.readText() }
      assertTrue(rawLottie.contains("\"moto y personaje\""))
      composeTestRule.onNodeWithTag("promo_banner_delivery_lottie", useUnmergedTree = true).assertIsDisplayed()
    }
  }

  @Test
  fun accountSettings_opensFullPages_andSupportsMultipleSavedNumbersAcrossAll4Networks() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        AccountScreen(
          onNavigateTab = {},
          onBack = {},
          isLoggedIn = true,
          userName = "Juma Hamisi",
          userEmail = "juma@example.com",
          userPhone = "0712000111"
        )
      }
    }
    composeTestRule.waitForIdle()

    // Login & security and FAQ rows must be removed; Payment method replaces Saved mobile payments
    assertEquals(0, composeTestRule.onAllNodesWithTag("settings_security").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Login & security").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("settings_help_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("FAQ").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Saved mobile payments").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithText("Payment method", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("logout_button").performScrollTo().assertIsDisplayed()

    // Privacy opens full page (not dialog) and navigates back
    composeTestRule.onNodeWithTag("settings_privacy").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("privacy_page_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_subpage_back_button").performClick()
    composeTestRule.waitForIdle()

    // Edit Profile opens full page and navigates back
    composeTestRule.onNodeWithTag("edit_profile_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("edit_profile_page_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_subpage_back_button").performClick()
    composeTestRule.waitForIdle()

    // Invite friends opens full page with hero illustration, editable message, copy preset, and navigates back
    composeTestRule.onNodeWithTag("settings_invite_friends").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("invite_friends_page_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("invite_friends_illustration").assertIsDisplayed()
    composeTestRule.onNodeWithTag("invite_customize_row").assertIsDisplayed()
    composeTestRule.onNodeWithTag("invite_message_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("invite_send_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("invite_feedback_label").assertIsDisplayed()
    composeTestRule.onNodeWithTag("invite_friends_back_button").performClick()
    composeTestRule.waitForIdle()

    // Report a bug option must be completely removed from Settings
    assertEquals(0, composeTestRule.onAllNodesWithTag("settings_report_bug").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Report a bug").fetchSemanticsNodes().size)

    // Payment method opens full page supporting all 4 networks and multiple numbers
    composeTestRule.onNodeWithTag("settings_saved_payment").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("saved_payments_page_root").assertIsDisplayed()
    composeTestRule.onNodeWithText("Payment method").assertIsDisplayed()

    composeTestRule.onNodeWithTag("network_option_mixx_by_yas").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("network_option_halopesa").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("network_option_mpesa").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("network_option_airtel_money").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithContentDescription("Halopesa logo", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithContentDescription("Airtel Money logo", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithContentDescription("Mpesa logo", useUnmergedTree = true).assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("Mixx by Yas").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Halopesa").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Mpesa").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Airtel Money").fetchSemanticsNodes().size)
    assertTrue(
      com.example.ui.components.paymentBrandVisuals(MobilePaymentNetwork.HALOPESA).logoRes == R.drawable.ic_payment_halopesa
    )
    assertTrue(
      com.example.ui.components.paymentBrandVisuals(MobilePaymentNetwork.AIRTEL_MONEY).logoRes == R.drawable.ic_payment_airtel_money
    )

    // Add 1st number: Mpesa
    composeTestRule.onNodeWithTag("network_option_mpesa").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("saved_payment_phone_field").performScrollTo().performTextInput("0755111222")
    composeTestRule.onNodeWithTag("saved_payment_name_field").performScrollTo().performTextInput("Juma Mpesa")
    composeTestRule.onNodeWithTag("save_payment_method_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Add 2nd number: Airtel Money
    composeTestRule.onNodeWithTag("network_option_airtel_money").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("saved_payment_phone_field").performScrollTo().performTextInput("0688333444")
    composeTestRule.onNodeWithTag("saved_payment_name_field").performScrollTo().performTextInput("Juma Airtel")
    composeTestRule.onNodeWithTag("save_payment_method_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    val saved = UserSessionManager.getSavedPaymentMethods(context)
    assertEquals(2, saved.size)
    assertEquals(MobilePaymentNetwork.MPESA, saved[0].network)
    assertEquals("0755111222", saved[0].phoneNumber)
    assertEquals("Juma Mpesa", saved[0].accountName)
    assertEquals(MobilePaymentNetwork.AIRTEL_MONEY, saved[1].network)
    assertEquals("0688333444", saved[1].phoneNumber)
    assertEquals("Juma Airtel", saved[1].accountName)

    composeTestRule.onNodeWithTag("saved_payment_card_0").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("saved_payment_card_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Juma Mpesa").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Juma Airtel").performScrollTo().assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("Mpesa").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Airtel Money").fetchSemanticsNodes().size)
  }

  @Test
  fun flyingCartAnimation_triggersOnHomeAndDetailAddToCart_supportsRapidClicks_andCleansUp() {
    var cartCount by mutableIntStateOf(0)
    var selectedProduct by mutableStateOf<String?>(null)
    lateinit var controllerRef: CartFlyController

    composeTestRule.setContent {
      PeterChapatiTheme {
        val flyController = rememberCartFlyController()
        controllerRef = flyController
        val rootView = LocalView.current
        CompositionLocalProvider(LocalCartFlyController provides flyController) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .onGloballyPositioned { coords ->
                flyController.updateOverlayRoot(coords, rootView)
              }
          ) {
            if (selectedProduct != null) {
              ProductDetailScreen(
                productId = selectedProduct!!,
                onBack = { selectedProduct = null },
                onAddToCart = { item -> cartCount += item.quantity }
              )
            } else {
              HomeScreen(
                cartItemCount = cartCount,
                onAddItemToCart = { cartCount += 1 },
                onSelectCategory = { id -> selectedProduct = id }
              )
            }
            CartFlyOverlayLayer(controller = flyController)
          }
        }
      }
    }
    composeTestRule.waitForIdle()

    // Cart icon target bounds must be tracked dynamically
    assertNotNull(controllerRef.cartTargetRectInOverlay)

    // Bring both stacked 1-per-row items into view before pausing mainClock so performScrollTo doesn't stall frame-locked scroll animations
    composeTestRule.onNodeWithTag("add_button_beans").performScrollTo()
    composeTestRule.waitForIdle()

    // Pause clock so we can observe concurrent rapid-click flights mid-air
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.onNodeWithTag("add_button_chapati").assertIsDisplayed().performClick()
    composeTestRule.mainClock.advanceTimeBy(80L)
    composeTestRule.onNodeWithTag("add_button_beans").assertIsDisplayed().performClick()
    composeTestRule.mainClock.advanceTimeBy(60L)

    assertEquals(2, cartCount)
    assertEquals(2, controllerRef.activeFlights.size)
    assertEquals(1, composeTestRule.onAllNodesWithTag("flying_cart_product_1").fetchSemanticsNodes().size)
    assertEquals(1, composeTestRule.onAllNodesWithTag("flying_cart_product_2").fetchSemanticsNodes().size)

    // Advance past animation completion (560ms) -> cleans up & pulses cart icon twice
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.mainClock.advanceTimeBy(800L)
    composeTestRule.waitForIdle()

    assertEquals(0, controllerRef.activeFlights.size)
    assertEquals(2, controllerRef.cartPulseTrigger)
    assertEquals(0, composeTestRule.onAllNodesWithTag("flying_cart_product_1").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("flying_cart_product_2").fetchSemanticsNodes().size)

    // Also verify ProductDetailScreen Add-to-Cart launches flight from hero image back to Home cart icon
    composeTestRule.onNodeWithTag("product_card_chapati").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("product_detail_screen_chapati").assertIsDisplayed()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.onNodeWithTag("add_to_cart_cta").performClick()
    composeTestRule.mainClock.advanceTimeBy(120L)

    assertEquals(8, cartCount) // default chapati detail quantity is 6 -> 2 + 6 = 8 (no duplicate add)
    assertEquals(1, controllerRef.activeFlights.size)

    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.mainClock.advanceTimeBy(800L)
    composeTestRule.waitForIdle()

    assertEquals(0, controllerRef.activeFlights.size)
    assertEquals(3, controllerRef.cartPulseTrigger)
  }

  @Test
  fun cartScreen_hidesDeliveryLocationAndPartySize_andEnforcesEveningReserveTimeFrom6Pm() {
    // 1. Time helper checks
    assertFalse(isValidEveningReservationTime("00:00"))
    assertFalse(isValidEveningReservationTime("09:30"))
    assertFalse(isValidEveningReservationTime("17:59"))
    assertTrue(isValidEveningReservationTime("18:00"))
    assertTrue(isValidEveningReservationTime("21:45"))
    assertTrue(isValidEveningReservationTime("23:59"))

    val sampleCart = listOf(
      CartItem(
        id = "chapati_default",
        menuItemCode = "chapati",
        name = "Chapati",
        description = "Fresh golden flatbread",
        unitPrice = 1000,
        quantity = 2,
        imageRes = R.drawable.food_chapati
      )
    )

    var selectedInitialTime by mutableStateOf("17:59")

    composeTestRule.setContent {
      PeterChapatiTheme {
        CartScreen(
          cartItems = sampleCart,
          onUpdateQuantity = { _, _ -> },
          onClearCart = {},
          onBrowseMenus = {},
          onNavigateTab = {},
          onBack = {},
          currentAddress = "Mikocheni B, Dar es Salaam",
          initialReservationTime = selectedInitialTime
        )
      }
    }
    composeTestRule.waitForIdle()

    // 2. Delivery Location & Contact must be absent in Cart
    assertEquals(0, composeTestRule.onAllNodesWithText("Delivery Location & Contact").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("delivery_location_card").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("delivery_directions_input").fetchSemanticsNodes().size)

    // Cart button says "Checkout" without price
    composeTestRule.onNodeWithTag("go_to_checkout_button").assertTextEquals("Checkout")

    // 3. Open Checkout screen and switch to Schedule (Reserve Early) -> Number of People must be absent
    composeTestRule.onNodeWithTag("go_to_checkout_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("checkout_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithText("Checkout").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("Deliver to").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("fulfillment_card").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Dar es Salaam", substring = true).fetchSemanticsNodes().size)
    composeTestRule.onNodeWithText("Delivery time").assertIsDisplayed()
    composeTestRule.onNodeWithText("Express").assertIsDisplayed()
    composeTestRule.onNodeWithText("Schedule").assertIsDisplayed()
    composeTestRule.onNodeWithText("Payment method").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("checkout_total_amount").assertIsDisplayed()
    composeTestRule.onNodeWithTag("submit_order_button").assertTextEquals("Pay now")
    assertEquals(0, composeTestRule.onAllNodesWithText("Swipe to pay", substring = true, useUnmergedTree = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Master Card").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Paypal").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Apple Pay").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Sipwave Tokens").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Visa", substring = true).fetchSemanticsNodes().size)

    composeTestRule.onNodeWithTag("fulfillment_dine_in_option").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithText("Number of People:").fetchSemanticsNodes().size)

    // 4. Time below 6:00 PM (17:59) shows error and refuses order submission
    composeTestRule.onNodeWithTag("reservation_time_error").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("submit_order_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("payment_modal_error_banner").performScrollTo().assertIsDisplayed()

    // 5. Time at 6:00 PM (18:00) clears the time restriction error on Checkout screen
    selectedInitialTime = "18:00"
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("reservation_time_error").fetchSemanticsNodes().size)

    // 6. Checkout payment card shows ONLY 2 horizontal logos (no text labels, no Add Payment Method, no checkmarks)
    composeTestRule.onNodeWithTag("payment_method_mixx_by_yas").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("payment_method_mpesa").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("payment_logo_mixx_by_yas", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("payment_logo_mpesa", useUnmergedTree = true).assertIsDisplayed()
    val mixxBounds = composeTestRule.onNodeWithTag("payment_method_mixx_by_yas").getUnclippedBoundsInRoot()
    val mpesaBounds = composeTestRule.onNodeWithTag("payment_method_mpesa").getUnclippedBoundsInRoot()
    assertTrue("Payment logos must be placed horizontally", mpesaBounds.left > mixxBounds.left)
    assertTrue("Payment logos must share the same horizontal row", kotlin.math.abs(mpesaBounds.top.value - mixxBounds.top.value) < 8f)
    assertEquals(0, composeTestRule.onAllNodesWithTag("add_payment_method_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Add Payment Method").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("MIXX BY YAS", ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("MPESA", ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("M-Pesa", ignoreCase = true).fetchSemanticsNodes().size)

    // Company pay numbers and Copy buttons are hidden until a payment icon is clicked
    assertEquals(0, composeTestRule.onAllNodesWithTag("company_pay_number_mixx_by_yas", useUnmergedTree = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("company_pay_number_mpesa", useUnmergedTree = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("copy_pay_number_button_mixx_by_yas").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("copy_pay_number_button_mpesa").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("sender_phone_input").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("sender_name_input").performScrollTo().assertIsDisplayed()

    val appContext = ApplicationProvider.getApplicationContext<Context>()
    val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager

    // Click MPESA icon -> reveals 123456 + Copy button below the horizontal logo row
    composeTestRule.onNodeWithTag("payment_method_mpesa").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("selected_payment_number_box_mpesa").performScrollTo().assertIsDisplayed()
    val mpesaLogoBottomAfterClick = composeTestRule.onNodeWithTag("payment_method_mpesa").getUnclippedBoundsInRoot().bottom
    val mpesaNumberBoxTop = composeTestRule.onNodeWithTag("selected_payment_number_box_mpesa").getUnclippedBoundsInRoot().top
    assertTrue("Payment number box must appear below the horizontal logos", mpesaNumberBoxTop >= mpesaLogoBottomAfterClick - 2.dp)
    composeTestRule.onNodeWithTag("company_pay_number_mpesa", useUnmergedTree = true).assertTextEquals("123456")
    composeTestRule.onNodeWithTag("copy_pay_number_label_mpesa", useUnmergedTree = true).assertTextEquals("Copy")
    composeTestRule.onNodeWithTag("copy_pay_number_button_mpesa").performClick()
    composeTestRule.waitForIdle()
    assertEquals("123456", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
    composeTestRule.onNodeWithTag("copy_pay_number_label_mpesa", useUnmergedTree = true).assertTextEquals("Copied")

    // Click MIXX BY YAS icon -> switches revealed number below to 1234567 + Copy
    composeTestRule.onNodeWithTag("payment_method_mixx_by_yas").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("selected_payment_number_box_mixx_by_yas").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("company_pay_number_mixx_by_yas", useUnmergedTree = true).assertTextEquals("1234567")
    composeTestRule.onNodeWithTag("copy_pay_number_label_mixx_by_yas", useUnmergedTree = true).assertTextEquals("Copy")
    composeTestRule.onNodeWithTag("copy_pay_number_button_mixx_by_yas").performClick()
    composeTestRule.waitForIdle()
    assertEquals("1234567", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
    composeTestRule.onNodeWithTag("copy_pay_number_label_mixx_by_yas", useUnmergedTree = true).assertTextEquals("Copied")
  }

  @Test
  fun recentOrderClick_opensPullUpDetailSheet_withQrOwnerDateItemsAndTotalCost() {
    val pastOrder = PastOrder(
      id = "past_ord_1",
      orderNumber = "ORD-PC-8821",
      status = "Delivered",
      isDelivered = true,
      timeText = "07:45 PM",
      priceTzs = "TZS 14,500",
      paymentInfo = "LIPA MPESA (Amina Juma)",
      fulfillmentSummary = "Delivery: Mikocheni B, Dar es Salaam",
      itemsSummary = "Chapati x6, Beef Beans x1",
      dateCompletedMillis = 1_760_000_000_000L,
      totalAmountTzs = 14500,
      customerName = "Amina Juma",
      items = listOf(
        CartItem(
          id = "item_chapati",
          menuItemCode = "chapati",
          name = "Chapati",
          description = "Fresh golden flatbread",
          unitPrice = 1000,
          quantity = 6,
          imageRes = R.drawable.food_chapati
        ),
        CartItem(
          id = "item_beans",
          menuItemCode = "beans",
          name = "Beans",
          description = "Slow-cooked spiced beans",
          unitPrice = 8500,
          quantity = 1,
          imageRes = R.drawable.food_beans,
          selectedOption = "Packaged"
        )
      )
    )
    OrderRepository.setInMemoryPastOrdersForTest(listOf(pastOrder))

    composeTestRule.setContent {
      PeterChapatiTheme {
        OrdersScreen(
          onNavigateTab = {},
          onBack = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // Switch to Completed tab
    composeTestRule.onNodeWithTag("tab_completed_orders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("completed_orders_view").assertIsDisplayed()

    // Tap the completed order card to open the pull-up detail sheet
    composeTestRule.onNodeWithTag("recent_order_card_past_ord_1").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Verify pull-up detail sheet shows Owner Name, Date, Ordered Items list, Total Cost, and compact QR code at the bottom
    composeTestRule.onNodeWithTag("recent_order_detail_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("recent_order_detail_owner").performScrollTo().assertTextEquals("Amina Juma")
    composeTestRule.onNodeWithTag("recent_order_detail_date").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("recent_order_detail_items").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("6x Chapati").assertIsDisplayed()
    composeTestRule.onNodeWithText("1x Beans").assertIsDisplayed()
    val totalBounds = composeTestRule.onNodeWithTag("recent_order_detail_total")
      .performScrollTo()
      .assertTextEquals("TZS 14,500")
      .fetchSemanticsNode().boundsInRoot
    val qrContainerBounds = composeTestRule.onNodeWithTag("recent_order_detail_qr_container")
      .performScrollTo()
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    composeTestRule.onNodeWithTag("recent_order_detail_qr_image").performScrollTo().assertIsDisplayed()
    val maxCompactQrPx = with(composeTestRule.density) { 88.dp.toPx() }
    assertTrue("Opened order QR must be small and frameless (got ${qrContainerBounds.width}px)", qrContainerBounds.width <= maxCompactQrPx)
    assertTrue("QR code must appear at the bottom below Total Cost", qrContainerBounds.top >= totalBounds.bottom)
    assertTrue(composeTestRule.onAllNodesWithText("Accepted", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Rejected", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

    // Close pull-up sheet
    composeTestRule.onNodeWithTag("close_recent_order_sheet_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("recent_order_detail_sheet").fetchSemanticsNodes().size)
  }

  @Test
  fun homeCircleBelt_displaysAll4Balanced_andCapsAt5WhileIncludingNewlyUploadedProduct() {
    var selectedCategoryId: String? = null
    // Tiny valid 1x1 PNG data URI to exercise uploaded imageUrl prioritization & rendering
    val sampleDataUri =
      "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="

    try {
      // 1. Start with 4 products -> belt must show 4 evenly balanced items
      val fourProducts = MenuRepository.DEFAULT_APPROVED_MENU.take(4)
      MenuRepository.setCachedMenuItems(fourProducts)

      composeTestRule.setContent {
        PeterChapatiTheme {
          HomeScreen(
            onSelectCategory = { selectedCategoryId = it }
          )
        }
      }
      composeTestRule.waitForIdle()
      MenuRepository.setCachedMenuItems(fourProducts)
      composeTestRule.waitForIdle()

      val fourBeltChildren = composeTestRule.onNodeWithTag("home_product_belt_row")
        .assertIsDisplayed()
        .fetchSemanticsNode()
        .children
      assertEquals("Expected 4 items on circle belt when 4 products exist", 4, fourBeltChildren.size)
      val widthsForFour = fourBeltChildren.map { it.boundsInRoot.width }
      assertTrue(
        "4 belt slots must be evenly balanced, got widths=$widthsForFour",
        widthsForFour.max() - widthsForFour.min() <= 2f
      )
      assertTrue(abs(fourBeltChildren.first().boundsInRoot.left - fourBeltChildren.last().boundsInRoot.right) > 0f)

      // 2. Add a 5th and 6th product (including newly uploaded product) -> belt caps at 5 max AND shows uploaded product
      val uploadedProduct = MenuItem(
        id = "zanzibar_mandazi",
        name = "Mandazi",
        subtitle = "Soft coconut mandazi",
        priceTzs = 700,
        imageRes = R.drawable.food_chapati,
        imageUrl = sampleDataUri,
        displayOrder = 6,
        isAvailable = true
      )
      val sixProducts = MenuRepository.DEFAULT_APPROVED_MENU + uploadedProduct
      assertEquals(6, sixProducts.size)
      MenuRepository.setCachedMenuItems(sixProducts)
      composeTestRule.waitForIdle()

      val sixBeltChildren = composeTestRule.onNodeWithTag("home_product_belt_row")
        .assertIsDisplayed()
        .fetchSemanticsNode()
        .children
      assertEquals("Expected max 5 items on circle belt when 6 products exist", 5, sixBeltChildren.size)
      composeTestRule.onNodeWithTag("category_zanzibar_mandazi").assertIsDisplayed().performClick()
      assertEquals("zanzibar_mandazi", selectedCategoryId)

      // 3. With 7 products (2 custom uploaded items), belt still caps at 5 and keeps both new products
      val secondUploaded = uploadedProduct.copy(
        id = "vitumbua",
        name = "Vitumbua",
        displayOrder = 7
      )
      val beltOfSeven = MenuRepository.buildBeltCategories(sixProducts + secondUploaded, maxItems = 5)
      assertEquals(5, beltOfSeven.size)
      assertTrue(beltOfSeven.any { it.id == "zanzibar_mandazi" })
      assertTrue(beltOfSeven.any { it.id == "vitumbua" })
    } finally {
      MenuRepository.resetForTest()
    }
  }

  @Test
  fun locationHelper_neverFallsBackToMasaki_andUsesNewestFixAcrossAnyCity() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val shadowApp = Shadows.shadowOf(app)

    // 1. Without location permission, must not fabricate Masaki or Prinsengracht
    shadowApp.denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val withoutPerm = runBlocking { LocationHelper.fetchCurrentLocationAddress(context) }
    assertFalse(withoutPerm.contains("Masaki", ignoreCase = true))
    assertFalse(withoutPerm.contains("Prinsengracht", ignoreCase = true))

    // 2. Grant permission, install an older Masaki GPS fix and a fresher Arusha Network fix -> must choose Arusha
    shadowApp.grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val shadowLm = Shadows.shadowOf(locationManager)

    val now = System.currentTimeMillis()
    val staleMasaki = Location(LocationManager.GPS_PROVIDER).apply {
      latitude = -6.7520
      longitude = 39.2770
      time = now - 3_600_000L // 1 hour old
      accuracy = 15f
    }
    val freshArusha = Location(LocationManager.NETWORK_PROVIDER).apply {
      latitude = -3.3869
      longitude = 36.6830
      time = now - 5_000L // 5 seconds old
      accuracy = 25f
    }
    shadowLm.setLastKnownLocation(LocationManager.GPS_PROVIDER, staleMasaki)
    shadowLm.setLastKnownLocation(LocationManager.NETWORK_PROVIDER, freshArusha)

    val best = LocationHelper.getBestLastKnownLocation(locationManager)
    assertNotNull(best)
    assertEquals(-3.3869, best!!.latitude, 0.0001)
    assertEquals(36.6830, best.longitude, 0.0001)

    // Even when Geocoder is unavailable, returns actual coordinates rather than hardcoded Masaki
    val resolvedAddress = runBlocking { LocationHelper.fetchCurrentLocationAddress(context) }
    assertFalse(resolvedAddress.contains("Masaki", ignoreCase = true))
    assertTrue("Expected real Arusha coordinates, got: $resolvedAddress", resolvedAddress.contains("-3.3869"))

    // 3. Geocoded Address outside Dar es Salaam preserves real street & city cleanly
    val arushaAddr = Address(Locale.getDefault()).apply {
      thoroughfare = "Sokoine Road"
      locality = "Arusha"
    }
    assertEquals("Sokoine Road, Arusha", LocationHelper.formatAddress(arushaAddr))
  }

  @Test
  fun homeNotifications_opensFullScreenWithoutDialog_andNavigatesBackOrToOrders() {
    var navigatedTab: NavigationTab? = null
    val sampleOrder = ActiveOrder(
      orderNumber = "ORD-77",
      refNumber = "REF-77",
      orderedTime = "06:30 PM",
      status = "PREPARING",
      items = listOf(
        CartItem(
          id = "chapati",
          name = "Chapati",
          description = "Fresh",
          unitPrice = 1000,
          quantity = 6,
          imageRes = R.drawable.food_chapati
        )
      ),
      totalSpent = 6000,
      paymentStatus = "VERIFIED",
      fulfillmentType = "DELIVERY"
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        HomeScreen(
          activeOrders = listOf(sampleOrder),
          onNavigateTab = { navigatedTab = it }
        )
      }
    }
    composeTestRule.waitForIdle()

    // Open Notifications from top bar icon -> full-screen view (never a dialog)
    composeTestRule.onNodeWithTag("notification_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(0, composeTestRule.onAllNodes(isDialog()).fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("notifications_full_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notification_order_card_ORD-77").assertIsDisplayed()

    // Back button returns cleanly to Home
    composeTestRule.onNodeWithTag("notifications_back_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("notifications_full_screen").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("home_product_belt_row").assertIsDisplayed()

    // Re-open and tap View Order CTA -> navigates to Orders tab
    composeTestRule.onNodeWithTag("notification_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("view_orders_notification_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(NavigationTab.ORDERS, navigatedTab)
    assertEquals(0, composeTestRule.onAllNodesWithTag("notifications_full_screen").fetchSemanticsNodes().size)
  }

  @Test
  fun homeSearch_opensFrostedGlassOverlay_andStreamsAssistedProductListPerLetter() {
    val addedIds = mutableListOf<String>()
    var selectedItemId: String? = null
    MenuRepository.setCachedMenuItems(MenuRepository.DEFAULT_APPROVED_MENU)

    composeTestRule.setContent {
      PeterChapatiTheme {
        HomeScreen(
          onAddItemToCart = { addedIds.add(it.id) },
          onSelectCategory = { selectedItemId = it }
        )
      }
    }
    composeTestRule.waitForIdle()
    MenuRepository.setCachedMenuItems(MenuRepository.DEFAULT_APPROVED_MENU)
    composeTestRule.waitForIdle()

    // Click search icon -> opens frosted glass overlay (no dialog), typing bar only, no list while empty
    composeTestRule.onNodeWithTag("search_icon_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(0, composeTestRule.onAllNodes(isDialog()).fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("search_glass_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_glass_bar").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("search_assisted_list").fetchSemanticsNodes().size)

    // Typing a single letter "c" immediately shows assisted products matching "c" (and excludes "Hot Milk")
    composeTestRule.onNodeWithTag("search_food_input").performTextInput("c")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("search_assisted_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_item_chapati").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("search_item_milk").fetchSemanticsNodes().size)

    // Typing another letter "h" ("ch") narrows results further so "Maini Roast" is excluded
    composeTestRule.onNodeWithTag("search_food_input").performTextInput("h")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_item_chapati").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("search_item_maini").fetchSemanticsNodes().size)

    // Quick-add directly from assisted suggestion row
    composeTestRule.onNodeWithTag("search_add_chapati").performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf("chapati"), addedIds)

    // Clear query -> hides assisted list again
    composeTestRule.onNodeWithTag("search_clear_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("search_assisted_list").fetchSemanticsNodes().size)

    // Type "m" -> shows Hot Milk and Maini Roast, then typing "i" ("mi") narrows to Hot Milk and taps it
    composeTestRule.onNodeWithTag("search_food_input").performTextInput("m")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_item_milk").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_item_maini").assertIsDisplayed()

    composeTestRule.onNodeWithTag("search_food_input").performTextInput("i")
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("search_item_maini").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("search_item_milk").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertEquals("milk", selectedItemId)
    assertEquals(0, composeTestRule.onAllNodesWithTag("search_glass_overlay").fetchSemanticsNodes().size)

    // Reopen search, test empty state and close button
    composeTestRule.onNodeWithTag("search_icon_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_food_input").performTextInput("zzz")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_empty_results").assertIsDisplayed()

    composeTestRule.onNodeWithTag("search_close_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("search_glass_overlay").fetchSemanticsNodes().size)
  }

  @Test
  fun rankAssistedSearchMatches_ranksPrefixMatchesFirst_andExcludesUnavailableItems() {
    val items = listOf(
      MenuItem(id = "sub", name = "Beans", subtitle = "Rich chapati combo", priceTzs = 2000, imageRes = R.drawable.food_beans, displayOrder = 1, isAvailable = true),
      MenuItem(id = "word", name = "Spiced Chapati", subtitle = "Soft", priceTzs = 1200, imageRes = R.drawable.food_chapati, displayOrder = 2, isAvailable = true),
      MenuItem(id = "prefix", name = "Chapati", subtitle = "Golden", priceTzs = 1000, imageRes = R.drawable.food_chapati, displayOrder = 3, isAvailable = true),
      MenuItem(id = "hidden", name = "Chapati Roll", subtitle = "Sold out", priceTzs = 1500, imageRes = R.drawable.food_chapati, displayOrder = 0, isAvailable = false)
    )

    assertTrue(rankAssistedSearchMatches("", items).isEmpty())
    assertTrue(rankAssistedSearchMatches("   ", items).isEmpty())

    val rankedC = rankAssistedSearchMatches("c", items)
    assertEquals(listOf("prefix", "word", "sub"), rankedC.map { it.id })
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun menuSection_displaysTwoProductsPerRow_inBalancedGrid() {
    val items = listOf(
      MenuItem(id = "chapati", name = "Chapati", subtitle = "Flaky pan-griddled flatbread", priceTzs = 1000, imageRes = R.drawable.food_chapati, displayOrder = 1),
      MenuItem(id = "beans", name = "Beans", subtitle = "Slow-cooked spiced beans with coconut milk", priceTzs = 3000, imageRes = R.drawable.food_beans, displayOrder = 2),
      MenuItem(id = "mandazi", name = "Mandazi", subtitle = "Warm cardamom doughnuts", priceTzs = 1500, imageRes = R.drawable.food_chapati, displayOrder = 3)
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        com.example.ui.home.MenuSection(
          menuItems = items,
          onAddItem = {},
          onSelectItem = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    val firstBounds = composeTestRule.onNodeWithTag("product_card_chapati").fetchSemanticsNode().boundsInRoot
    val secondBounds = composeTestRule.onNodeWithTag("product_card_beans").fetchSemanticsNode().boundsInRoot
    val thirdBounds = composeTestRule.onNodeWithTag("product_card_mandazi").fetchSemanticsNode().boundsInRoot

    // First two products sit side-by-side on row 1 with equal width & equal height
    assertEquals(firstBounds.top, secondBounds.top, 1f)
    assertEquals(firstBounds.height, secondBounds.height, 1f)
    assertTrue("Second product must sit to the right of first product", secondBounds.left > firstBounds.right)
    assertEquals(firstBounds.width, secondBounds.width, 2f)

    // Third product starts row 2 on the left at matching half-width
    assertTrue("Third product must sit below row 1", thirdBounds.top >= firstBounds.bottom)
    assertEquals(firstBounds.left, thirdBounds.left, 1f)
    assertEquals(firstBounds.width, thirdBounds.width, 2f)

    // Subtitle descriptions are removed from signature menu cards and food images are enlarged (taller than 4:3)
    assertEquals(0, composeTestRule.onAllNodesWithText("Flaky pan-griddled flatbread", useUnmergedTree = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Slow-cooked spiced beans with coconut milk", useUnmergedTree = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Warm cardamom doughnuts", useUnmergedTree = true).fetchSemanticsNodes().size)
    val firstImageBounds = composeTestRule.onNodeWithTag("product_image_chapati", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    assertTrue(
      "Product image should be enlarged (height=${firstImageBounds.height} >= width=${firstImageBounds.width})",
      firstImageBounds.height >= firstImageBounds.width
    )
  }

  @Test
  fun homeScreen_respectsPerBannerSecondsDuration_andCustomLottieJsonPlacement() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sampleLottie = context.resources.openRawResource(R.raw.banner_delivery_man).bufferedReader().use { it.readText() }

    StorefrontConfigRepository.setInMemoryBannersForTest(
      listOf(
        com.example.data.firebase.PromoBannerConfig(
          id = "banner_slow_custom",
          title = "Custom 5s Lottie Deal",
          subtitle = "Animates cleanly in background",
          targetItemId = "chapati",
          displayOrder = 0,
          durationSeconds = 5,
          mediaType = "LOTTIE_CUSTOM",
          lottieJson = sampleLottie,
          lottieFileName = "custom_deal.json",
          mediaPosition = "BACKGROUND",
          isFullBlue = true,
          badgeText = "FLASH SALE",
          ctaText = "Order Combo"
        ),
        com.example.data.firebase.PromoBannerConfig(
          id = "banner_fast_next",
          title = "Fast Second Banner",
          subtitle = "Shown after 5 seconds",
          targetItemId = "beans",
          displayOrder = 1,
          durationSeconds = 2,
          mediaType = "IMAGE",
          fallbackImageCode = "beans",
          isFullBlue = false,
          backgroundColorHex = "#0F5338"
        )
      )
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        HomeScreen(onSelectCategory = {})
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("promo_banner_banner_slow_custom").assertIsDisplayed()
    composeTestRule.onNodeWithTag("promo_banner_custom_lottie_banner_slow_custom", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("FLASH SALE").assertIsDisplayed()
    composeTestRule.onNodeWithText("Order Combo").assertIsDisplayed()

    // After 3.6 seconds (old hardcoded 3s timeout), banner 1 must STILL be visible because durationSeconds == 5
    composeTestRule.mainClock.advanceTimeBy(3600L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("promo_banner_banner_slow_custom").assertIsDisplayed()

    // After passing 5s + transition (2000ms more = 5600ms total), banner 2 must be displayed
    composeTestRule.mainClock.advanceTimeBy(2200L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("promo_banner_banner_fast_next").assertIsDisplayed()
  }

  @Test
  fun promoBanners_normalizeLegacyBlueColorsToBlack_andKeepRoundedCorners() {
    assertEquals("#141414", StorefrontConfigRepository.normalizeColorHex("#2563EB"))
    assertEquals("#141414", StorefrontConfigRepository.normalizeColorHex("#1D4ED8"))
    assertEquals("#141414", StorefrontConfigRepository.normalizeColorHex("#0F172A"))
    assertEquals(
      com.example.ui.components.BannerBrandFullBlue,
      com.example.ui.components.resolveBannerBackgroundColor(isFullBlue = false, backgroundColorHex = "#2563EB")
    )
    assertEquals(
      com.example.ui.components.BannerBrandFullBlue,
      com.example.ui.components.resolveBannerBackgroundColor(isFullBlue = false, backgroundColorHex = "#0F172A")
    )
  }

  @Test
  fun ordersScreen_allowsDeleteBefore5Pm_andBlocksWithin1HourOf6PmCookingTime() {
    fun localMillisAt(hour: Int, minute: Int): Long {
      return java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, hour)
        set(java.util.Calendar.MINUTE, minute)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
      }.timeInMillis
    }

    val placedOrder = ActiveOrder(
      orderId = "doc_del_0001",
      orderNumber = "#0001",
      refNumber = "#0001",
      orderedTime = "02:00 PM",
      status = "PAYMENT_SUBMITTED",
      items = listOf(
        CartItem(
          id = "chapati",
          menuItemCode = "chapati",
          name = "Chapati",
          description = "Fresh flatbread",
          unitPrice = 1000,
          quantity = 2,
          imageRes = R.drawable.food_chapati
        )
      ),
      totalSpent = 2000,
      paymentStatus = "PENDING_VERIFICATION",
      fulfillmentType = "DELIVERY",
      createdAtMillis = localMillisAt(14, 0)
    )

    // Repository cutoff rules: allowed strictly before 5:00 PM (17:00), blocked at/after 5:00 PM (1 hr before 6:00 PM cooking time)
    assertTrue(OrderRepository.canDeletePlacedOrder(placedOrder, localMillisAt(16, 59)))
    assertFalse(OrderRepository.canDeletePlacedOrder(placedOrder, localMillisAt(17, 0)))
    assertFalse(OrderRepository.canDeletePlacedOrder(placedOrder, localMillisAt(18, 0)))
    assertFalse(OrderRepository.canDeletePlacedOrder(placedOrder.copy(status = "READY"), localMillisAt(12, 0)))

    val blockedResult = runBlocking {
      OrderRepository.deletePlacedOrder(
        context = context,
        order = placedOrder,
        skipFirestoreForTest = true,
        nowMillis = localMillisAt(17, 0)
      )
    }
    assertTrue(blockedResult.isFailure)

    // UI Part 1: At 5:05 PM (within 1 hour of 6:00 PM cooking time), delete button is hidden/locked
    OrderRepository.setCurrentTimeMillisProviderForTest { localMillisAt(17, 5) }
    OrderRepository.setInMemoryOrdersForTest(listOf(placedOrder))

    var showOrders by mutableStateOf(true)
    composeTestRule.setContent {
      PeterChapatiTheme {
        if (showOrders) {
          OrdersScreen(
            onNavigateTab = {},
            onBack = {},
            skipFirestoreForTest = true
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("active_order_card_#0001").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("delete_order_button_#0001").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("order_delete_locked_#0001", useUnmergedTree = true).assertIsDisplayed()

    // UI Part 2: Before 5:00 PM (e.g., 3:30 PM), delete button is available and confirmation removes the order
    OrderRepository.setCurrentTimeMillisProviderForTest { localMillisAt(15, 30) }
    showOrders = false
    composeTestRule.waitForIdle()
    showOrders = true
    composeTestRule.waitForIdle()

    assertEquals(0, composeTestRule.onAllNodesWithTag("order_delete_locked_#0001", useUnmergedTree = true).fetchSemanticsNodes().size)
    val cardBounds = composeTestRule.onNodeWithTag("active_order_card_#0001").fetchSemanticsNode().boundsInRoot
    val progressBounds = composeTestRule.onNodeWithTag("active_order_progress_bar_#0001", useUnmergedTree = true)
      .fetchSemanticsNode().boundsInRoot
    val deleteBounds = composeTestRule.onNodeWithTag("delete_order_button_#0001", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    assertTrue(
      "Delete bin icon must sit below the progress bar at the bottom-right corner",
      deleteBounds.top >= progressBounds.bottom - 1f &&
        (cardBounds.right - deleteBounds.right) <= with(composeTestRule.density) { 40.dp.toPx() }
    )
    composeTestRule.onNodeWithTag("delete_order_button_#0001", useUnmergedTree = true).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("delete_order_confirm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_delete_order_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(0, composeTestRule.onAllNodesWithTag("active_order_card_#0001").fetchSemanticsNodes().size)
    assertTrue(OrderRepository.getActiveOrders(context).isEmpty())
  }

  @Test
  fun notifications_adminNotifiedOnOrderDelete_customerOnlyOnAcceptedAndReady() {
    OrderRepository.clearInMemoryOrdersForTest()
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val shadowManager = Shadows.shadowOf(notificationManager)
    notificationManager.cancelAll()

    val placedOrder = ActiveOrder(
      orderId = "doc_notif_del_1",
      orderNumber = "#DEL-1",
      refNumber = "#DEL-1",
      orderedTime = "02:00 PM",
      status = "PAYMENT_SUBMITTED",
      items = emptyList(),
      totalSpent = 2000,
      paymentStatus = "PENDING_VERIFICATION",
      userId = "cust-notif-1"
    )

    // 1. Admin gets notified when a customer's placed order is deleted
    UserSessionManager.saveSession(
      context = context,
      email = "lazarobenitho.dev@gmail.com",
      fullName = "Admin",
      userId = "admin-uid-1",
      role = UserSessionManager.ROLE_ADMIN
    )
    OrderRepository.dispatchRoleScopedOrderNotifications(
      context = context,
      listenerUid = "admin-uid-1",
      listenerAsAdmin = true,
      activeList = listOf(placedOrder),
      pastList = emptyList(),
      bypassAuthGuardForTest = true
    )
    assertEquals(0, shadowManager.allNotifications.size)

    OrderRepository.dispatchRoleScopedOrderNotifications(
      context = context,
      listenerUid = "admin-uid-1",
      listenerAsAdmin = true,
      activeList = emptyList(),
      pastList = emptyList(),
      bypassAuthGuardForTest = true
    )
    assertEquals(1, shadowManager.allNotifications.size)
    val adminTitle = shadowManager.allNotifications.first().extras
      .getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    assertEquals("Order Deleted", adminTitle)

    // 2. Customer gets notified ONLY on Accepted and Ready (and only when notifications enabled)
    OrderRepository.clearInMemoryOrdersForTest()
    notificationManager.cancelAll()
    UserSessionManager.saveSession(
      context = context,
      email = "customer@chapati.tz",
      fullName = "Customer",
      userId = "cust-notif-1",
      role = UserSessionManager.ROLE_CUSTOMER
    )
    UserSessionManager.setNotificationsEnabled(context, true)

    val customerOrder = placedOrder.copy(orderNumber = "#CUST-1", orderId = "doc_cust_1")
    OrderRepository.dispatchRoleScopedOrderNotifications(
      context = context,
      listenerUid = "cust-notif-1",
      listenerAsAdmin = false,
      activeList = listOf(customerOrder),
      pastList = emptyList(),
      bypassAuthGuardForTest = true
    )
    assertEquals("Initial placed baseline should not notify customer", 0, shadowManager.allNotifications.size)

    // Transition to ACCEPTED -> notifies customer
    OrderRepository.dispatchRoleScopedOrderNotifications(
      context = context,
      listenerUid = "cust-notif-1",
      listenerAsAdmin = false,
      activeList = listOf(customerOrder.copy(status = "ACCEPTED", paymentStatus = "VERIFIED")),
      pastList = emptyList(),
      bypassAuthGuardForTest = true
    )
    assertEquals(1, shadowManager.allNotifications.size)
    assertEquals(
      "Order Accepted",
      shadowManager.allNotifications.first().extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
    )

    // Transition ACCEPTED -> PREPARING does NOT emit extra notification
    notificationManager.cancelAll()
    OrderRepository.dispatchRoleScopedOrderNotifications(
      context = context,
      listenerUid = "cust-notif-1",
      listenerAsAdmin = false,
      activeList = listOf(customerOrder.copy(status = "PREPARING", paymentStatus = "VERIFIED")),
      pastList = emptyList(),
      bypassAuthGuardForTest = true
    )
    assertEquals(0, shadowManager.allNotifications.size)

    // Transition PREPARING -> READY notifies customer
    OrderRepository.dispatchRoleScopedOrderNotifications(
      context = context,
      listenerUid = "cust-notif-1",
      listenerAsAdmin = false,
      activeList = listOf(customerOrder.copy(status = "READY", paymentStatus = "VERIFIED")),
      pastList = emptyList(),
      bypassAuthGuardForTest = true
    )
    assertEquals(1, shadowManager.allNotifications.size)
    assertEquals(
      "Order Ready",
      shadowManager.allNotifications.first().extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
    )

    // Notifications disabled -> blocks Accepted & Ready alerts
    notificationManager.cancelAll()
    UserSessionManager.setNotificationsEnabled(context, false)
    val secondOrder = customerOrder.copy(orderNumber = "#CUST-2", orderId = "doc_cust_2")
    OrderRepository.dispatchRoleScopedOrderNotifications(
      context = context,
      listenerUid = "cust-notif-1",
      listenerAsAdmin = false,
      activeList = listOf(secondOrder),
      pastList = emptyList(),
      bypassAuthGuardForTest = true
    )
    OrderRepository.dispatchRoleScopedOrderNotifications(
      context = context,
      listenerUid = "cust-notif-1",
      listenerAsAdmin = false,
      activeList = listOf(secondOrder.copy(status = "ACCEPTED", paymentStatus = "VERIFIED")),
      pastList = emptyList(),
      bypassAuthGuardForTest = true
    )
    assertEquals(0, shadowManager.allNotifications.size)
    UserSessionManager.setNotificationsEnabled(context, true)
  }

  @Test
  fun accountSettings_paymentMethodHidesSavedPhoneNumber() {
    UserSessionManager.clearSession(context)
    UserSessionManager.saveSession(
      context = context,
      email = "customer@chapati.tz",
      fullName = "Asha Juma",
      phone = "+255712345678",
      userId = "cust_settings_pay"
    )
    UserSessionManager.savePaymentMethod(
      context = context,
      phone = "+255799887766",
      name = "Asha Juma",
      provider = MobilePaymentNetwork.MIXX_BY_YAS.displayName
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        AccountScreen(
          onNavigateTab = {},
          onBack = {},
          isLoggedIn = true,
          userName = "Asha Juma",
          userEmail = "customer@chapati.tz",
          userPhone = "+255712345678"
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_saved_payment").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Payment method", useUnmergedTree = true).assertIsDisplayed()
    assertEquals(
      0,
      composeTestRule.onAllNodesWithText("+255799887766", substring = true, useUnmergedTree = true)
        .fetchSemanticsNodes().size
    )
  }

  @Test
  fun staggeredEntrance_replaysWhenPullToRefreshCompletes() {
    Settings.Global.putFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    var isRefreshing by mutableStateOf(false)
    var observedEpoch by mutableIntStateOf(-1)

    composeTestRule.setContent {
      PeterChapatiTheme {
        AppPullToRefreshBox(
          isRefreshing = isRefreshing,
          onRefresh = {}
        ) {
          observedEpoch = LocalStaggerReplayEpoch.current
          val scrollState = rememberScrollState()
          ScrollRevealContainer(scrollState = scrollState) { viewportModifier ->
            Column(
              modifier = Modifier
                .fillMaxSize()
                .then(viewportModifier)
                .verticalScroll(scrollState)
            ) {
              Box(
                modifier = Modifier
                  .staggeredEntrance(index = 0)
                  .testTag("replay_stagger_item")
              ) {
                Text("Epoch=${LocalStaggerReplayEpoch.current}", modifier = Modifier.testTag("epoch_readout"))
              }
            }
          }
        }
      }
    }

    composeTestRule.waitForIdle()
    assertEquals(0, observedEpoch)
    composeTestRule.onNodeWithTag("epoch_readout", useUnmergedTree = true).assertTextEquals("Epoch=0")

    // Pull-to-refresh cycle: true -> false replays epoch
    isRefreshing = true
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()
    assertEquals(0, observedEpoch)

    isRefreshing = false
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("epoch_readout", useUnmergedTree = true).assertTextEquals("Epoch=1")
    assertEquals(1, observedEpoch)
    composeTestRule.onNodeWithTag("replay_stagger_item").assertIsDisplayed()
  }

  @Test
  fun productDetail_usesBowlForMainiAndBeans_andDrinkUnitsNeverPlateOrFreshlyBaked() {
    var activeProductId by mutableStateOf("maini")

    MenuRepository.setCachedMenuItems(
      MenuRepository.DEFAULT_APPROVED_MENU + MenuItem(
        id = "soda_passion",
        name = "Passion Soda",
        subtitle = "Cold drink",
        priceTzs = 1000,
        imageRes = R.drawable.cat_juice,
        servingUnit = "bottle"
      )
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        ProductDetailScreen(
          productId = activeProductId,
          onBack = {},
          onAddToCart = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // 1. Maini must be served per bowl (never per plate)
    composeTestRule.onNodeWithTag("product_unit_label", useUnmergedTree = true).assertTextEquals("/ bowl")
    composeTestRule.onNodeWithTag("product_quantity_hint", useUnmergedTree = true).assertTextEquals("Choose no. of bowls")
    assertEquals(0, composeTestRule.onAllNodesWithText("plate", substring = true, ignoreCase = true).fetchSemanticsNodes().size)

    // 2. Beans must be served per bowl
    activeProductId = "beans"
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("product_unit_label", useUnmergedTree = true).assertTextEquals("/ bowl")
    composeTestRule.onNodeWithTag("product_quantity_hint", useUnmergedTree = true).assertTextEquals("Choose no. of bowls")
    assertEquals(0, composeTestRule.onAllNodesWithText("plate", substring = true, ignoreCase = true).fetchSemanticsNodes().size)

    // 3. Hot Milk must show Served Hot (never Freshly Baked or plate) and / mug
    activeProductId = "milk"
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("product_unit_label", useUnmergedTree = true).assertTextEquals("/ mug")
    composeTestRule.onNodeWithTag("product_hero_badge_text", useUnmergedTree = true).assertTextEquals("Served Hot")
    assertEquals(0, composeTestRule.onAllNodesWithText("Freshly Baked").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("plate", substring = true, ignoreCase = true).fetchSemanticsNodes().size)

    // 4. Custom Admin-added Drink uses its bottle/glass unit & Chilled & Fresh badge
    activeProductId = "soda_passion"
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("product_unit_label", useUnmergedTree = true).assertTextEquals("/ bottle")
    composeTestRule.onNodeWithTag("product_quantity_hint", useUnmergedTree = true).assertTextEquals("Choose no. of bottles")
    composeTestRule.onNodeWithTag("product_hero_badge_text", useUnmergedTree = true).assertTextEquals("Chilled & Fresh")
    assertEquals(0, composeTestRule.onAllNodesWithText("plate", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Choose pieces").fetchSemanticsNodes().size)
  }

  @Test
  fun customerSupportDialog_reflectsUpdatedAdminContactInfo() {
    StorefrontConfigRepository.setInMemoryContactInfoForTest(
      ContactInfo(
        supportEmail = "care@peterchapati.co.tz",
        supportPhone = "+255 788 999 000"
      )
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        AppErrorCard(
          error = AppError(
            title = "Connection issue",
            message = "Please check your internet connection.",
            category = ErrorCategory.NETWORK,
            canRetry = true
          ),
          onPrimaryAction = {},
          showSupportOption = true
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Contact Support").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("support_dialog_phone").assertTextEquals("Phone: +255 788 999 000")
    composeTestRule.onNodeWithTag("support_dialog_email").assertTextEquals("Email: care@peterchapati.co.tz")
  }

  @Test
  fun productImageSync_updatesRenderedBitmapOnEditAndKeepsProductsDistinct() {
    com.example.ui.components.DataUriBitmapCache.clearForTest()

    fun makeSampleJpegDataUri(primaryColor: Int, stripeColor: Int): String {
      val bmp = android.graphics.Bitmap.createBitmap(160, 160, android.graphics.Bitmap.Config.ARGB_8888)
      val canvas = android.graphics.Canvas(bmp)
      canvas.drawColor(primaryColor)
      val paint = android.graphics.Paint().apply { color = stripeColor }
      for (y in 0 until 160 step 16) {
        canvas.drawRect(0f, y.toFloat(), 160f, (y + 7).toFloat(), paint)
      }
      val baos = java.io.ByteArrayOutputStream()
      bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, baos)
      bmp.recycle()
      return com.example.ui.components.MenuImageProcessor.toDataUri(baos.toByteArray())
    }

    fun findImageSourceInSubtree(node: androidx.compose.ui.semantics.SemanticsNode): String? {
      val direct = if (node.config.contains(com.example.ui.components.MenuRenderedImageSourceKey)) {
        node.config[com.example.ui.components.MenuRenderedImageSourceKey]
      } else {
        null
      }
      if (direct != null) return direct
      for (child in node.children) {
        val found = findImageSourceInSubtree(child)
        if (found != null) return found
      }
      return null
    }

    val redUri = makeSampleJpegDataUri(android.graphics.Color.RED, android.graphics.Color.YELLOW)
    val blueUri = makeSampleJpegDataUri(android.graphics.Color.BLUE, android.graphics.Color.CYAN)
    val greenUri = makeSampleJpegDataUri(android.graphics.Color.GREEN, android.graphics.Color.MAGENTA)

    // Ensure generated URIs exceed 1,000 chars so old take(1000) truncation would have broken them
    assertTrue("Expected redUri > 1000 chars, got ${redUri.length}", redUri.length > 1000)
    assertTrue("Expected blueUri > 1000 chars, got ${blueUri.length}", blueUri.length > 1000)

    val expectedRedSource = "bitmap:${com.example.ui.components.buildDataUriCacheKey(redUri)}"
    val expectedBlueSource = "bitmap:${com.example.ui.components.buildDataUriCacheKey(blueUri)}"
    val expectedGreenSource = "bitmap:${com.example.ui.components.buildDataUriCacheKey(greenUri)}"
    assertTrue(expectedRedSource != expectedBlueSource)
    assertTrue(expectedBlueSource != expectedGreenSource)

    // 1. Direct MenuFoodImage reactivity when an existing product's imageUrl is edited
    var activeUrl by mutableStateOf<String?>(redUri)
    var showHome by mutableStateOf(false)

    composeTestRule.setContent {
      PeterChapatiTheme {
        if (!showHome) {
          com.example.ui.components.MenuFoodImage(
            imageRes = R.drawable.food_chapati,
            imageUrl = activeUrl,
            contentDescription = "Editable product photo",
            modifier = Modifier.testTag("editable_menu_food_image")
          )
        } else {
          HomeScreen(onSelectCategory = {})
        }
      }
    }

    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      val node = composeTestRule.onNodeWithTag("editable_menu_food_image", useUnmergedTree = true).fetchSemanticsNode()
      findImageSourceInSubtree(node) == expectedRedSource
    }

    // Switch URL to blueUri (simulates Admin editing photo on an existing product)
    activeUrl = blueUri
    composeTestRule.waitUntil(timeoutMillis = 5_000L) {
      val node = composeTestRule.onNodeWithTag("editable_menu_food_image", useUnmergedTree = true).fetchSemanticsNode()
      findImageSourceInSubtree(node) == expectedBlueSource
    }

    // 2. HomeScreen circle belt + product grid keep distinct photos and reflect new & edited products immediately
    val initialMenu = MenuRepository.DEFAULT_APPROVED_MENU.map { item ->
      if (item.id == "chapati") item.copy(imageUrl = redUri) else item
    } + MenuItem(
      id = "mandazi_special",
      name = "Mandazi Special",
      subtitle = "Warm coconut pastry",
      priceTzs = 1000,
      imageRes = R.drawable.food_chapati,
      imageUrl = greenUri,
      displayOrder = 6,
      isAvailable = true
    )
    try {
      MenuRepository.setSkipRemoteSyncForTest(true)
      MenuRepository.setCachedMenuItems(initialMenu)
      showHome = true
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("product_image_chapati", useUnmergedTree = true).performScrollTo()
      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        val chapatiNode = composeTestRule.onNodeWithTag("product_image_chapati", useUnmergedTree = true).fetchSemanticsNode()
        findImageSourceInSubtree(chapatiNode) == expectedRedSource
      }

      composeTestRule.onNodeWithTag("product_image_mandazi_special", useUnmergedTree = true).performScrollTo()
      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        val mandaziNode = composeTestRule.onNodeWithTag("product_image_mandazi_special", useUnmergedTree = true).fetchSemanticsNode()
        findImageSourceInSubtree(mandaziNode) == expectedGreenSource
      }

      // Edit Chapati photo to blueUri -> customer menu card and category belt update immediately while Mandazi keeps greenUri
      val editedMenu = initialMenu.map { item ->
        if (item.id == "chapati") item.copy(imageUrl = blueUri) else item
      }
      MenuRepository.setCachedMenuItems(editedMenu)
      composeTestRule.waitForIdle()

      composeTestRule.onNodeWithTag("product_image_chapati", useUnmergedTree = true).performScrollTo()
      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        val chapatiNode = composeTestRule.onNodeWithTag("product_image_chapati", useUnmergedTree = true).fetchSemanticsNode()
        findImageSourceInSubtree(chapatiNode) == expectedBlueSource
      }
      composeTestRule.onNodeWithTag("product_image_mandazi_special", useUnmergedTree = true).performScrollTo()
      val mandaziAfter = composeTestRule.onNodeWithTag("product_image_mandazi_special", useUnmergedTree = true).fetchSemanticsNode()
      assertEquals(expectedGreenSource, findImageSourceInSubtree(mandaziAfter))

      composeTestRule.onNodeWithTag("category_chapati", useUnmergedTree = true).performScrollTo()
      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        val chapatiBeltNode = composeTestRule.onNodeWithTag("category_chapati", useUnmergedTree = true).fetchSemanticsNode()
        findImageSourceInSubtree(chapatiBeltNode) == expectedBlueSource
      }
      composeTestRule.onNodeWithTag("category_mandazi_special", useUnmergedTree = true).performScrollTo()
      composeTestRule.waitUntil(timeoutMillis = 5_000L) {
        val mandaziBeltNode = composeTestRule.onNodeWithTag("category_mandazi_special", useUnmergedTree = true).fetchSemanticsNode()
        findImageSourceInSubtree(mandaziBeltNode) == expectedGreenSource
      }
    } finally {
      MenuRepository.resetForTest()
    }
  }

  @Test
  fun transparentPngUpload_compositesOntoWhiteBackground_neverBlack() = kotlinx.coroutines.test.runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val srcBitmap = android.graphics.Bitmap.createBitmap(120, 120, android.graphics.Bitmap.Config.ARGB_8888)
    srcBitmap.eraseColor(android.graphics.Color.TRANSPARENT)
    for (y in 35 until 85) {
      for (x in 35 until 85) {
        srcBitmap.setPixel(x, y, android.graphics.Color.RED)
      }
    }

    val pngFile = java.io.File(context.cacheDir, "transparent_test_dish.png")
    java.io.FileOutputStream(pngFile).use { out ->
      srcBitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
    }
    srcBitmap.recycle()

    try {
      val fileUri = android.net.Uri.fromFile(pngFile)
      val jpegBytes = com.example.ui.components.MenuImageProcessor.compressUriToJpegBytes(context, fileUri)
      assertNotNull("Expected JPEG compression bytes for transparent PNG", jpegBytes)

      val decodedJpeg = android.graphics.BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes!!.size)
      assertNotNull("Expected compressed JPEG bytes to decode cleanly", decodedJpeg)
      val cornerPixel = decodedJpeg!!.getPixel(4, 4)
      assertTrue(
        "Expected transparent corner to flatten to white, got R=${android.graphics.Color.red(cornerPixel)}, G=${android.graphics.Color.green(cornerPixel)}, B=${android.graphics.Color.blue(cornerPixel)}",
        android.graphics.Color.red(cornerPixel) >= 245 &&
          android.graphics.Color.green(cornerPixel) >= 245 &&
          android.graphics.Color.blue(cornerPixel) >= 245
      )
      val centerPixel = decodedJpeg.getPixel(60, 60)
      assertTrue(
        "Expected opaque red center to stay red",
        android.graphics.Color.red(centerPixel) >= 200 && android.graphics.Color.blue(centerPixel) <= 60
      )
      decodedJpeg.recycle()

      // Also verify PNG data URIs decode with white instead of black
      val pngBase64 = android.util.Base64.encodeToString(pngFile.readBytes(), android.util.Base64.NO_WRAP)
      val pngDataUri = "data:image/png;base64,$pngBase64"
      val decodedDataUri = com.example.ui.components.decodeDataUriToBitmap(pngDataUri)
      assertNotNull(decodedDataUri)
      val asAndroidBmp = decodedDataUri!!.asAndroidBitmap()
      val dataUriCorner = asAndroidBmp.getPixel(4, 4)
      assertEquals(android.graphics.Color.WHITE, dataUriCorner)
    } finally {
      pngFile.delete()
    }
  }
}
