package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuthRepository
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.OrderPaymentDisplayStatus
import com.example.data.firebase.OrderQrTokenDoc
import com.example.data.firebase.VerifiedOrderResult
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.ui.account.AccountScreen
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.admin.AdminQrScannerScreen
import com.example.ui.admin.AdminQrVerifiedView
import com.example.ui.admin.AdminScannerUiState
import com.example.ui.auth.ForgotPasswordScreen
import com.example.ui.cart.CartScreen
import com.example.ui.components.AppErrorCard
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.home.HomeScreen
import com.example.ui.orders.OrdersScreen
import com.example.ui.product.ProductDetailScreen
import com.example.ui.theme.PeterChapatiTheme
import com.example.util.QrCodeGenerator
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QrAndErrorUiRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    OrderRepository.clearInMemoryOrdersForTest()
    MenuRepository.resetForTest()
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
  }

  private fun sampleOrder(
    orderNumber: String,
    status: String,
    paymentStatus: String = "VERIFIED"
  ) = ActiveOrder(
    orderId = orderNumber,
    orderNumber = orderNumber,
    refNumber = orderNumber,
    orderedTime = "10:15 AM",
    status = status,
    items = listOf(
      CartItem(
        id = "chapati",
        menuItemCode = "chapati",
        name = "Chapati",
        description = "Flaky handmade chapati",
        unitPrice = 600,
        quantity = 2,
        imageRes = R.drawable.food_chapati
      )
    ),
    itemsSubtotal = 1200,
    totalSpent = 1200,
    paymentProvider = "Lipa Namba Mixx by Yas",
    senderName = "Private Customer Name",
    senderPhone = "0712000999",
    paymentStatus = paymentStatus,
    userId = "cust_1"
  )

  private fun assertNoTechnicalLeak(text: String) {
    val forbidden = listOf(
      "firebase",
      "firestore",
      "permission_denied",
      "stacktrace",
      "com.example.",
      "com.google.",
      ".kt:",
      "http://",
      "https://",
      "exception",
      "nullpointer",
      "grpc"
    )
    val lower = text.lowercase()
    forbidden.forEach { marker ->
      assertFalse("User-facing UI leaked technical term '$marker' in: $text", lower.contains(marker))
    }
  }

  @Test
  fun ordersScreen_showsOrderQrButtonOnlyWhenStatusIsPreparing() {
    val hiddenStatuses = listOf(
      "PENDING_PAYMENT",
      "PAYMENT_SUBMITTED",
      "ACCEPTED",
      "READY",
      "OUT_FOR_DELIVERY",
      "COMPLETED",
      "REJECTED",
      "CANCELLED"
    )

    val orders = hiddenStatuses.mapIndexed { idx, st ->
      sampleOrder("ORD-HIDE-$idx", status = st, paymentStatus = if (st == "REJECTED") "REJECTED" else "VERIFIED")
    } + listOf(
      sampleOrder("ORD-COOK-1", status = "PREPARING", paymentStatus = "VERIFIED"),
      sampleOrder("ORD-COOK-REJECTED", status = "PREPARING", paymentStatus = "REJECTED")
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        OrdersScreen(
          activeOrders = orders,
          onNavigateTab = {},
          onBack = {}
        )
      }
    }

    hiddenStatuses.indices.forEach { idx ->
      assertTrue(
        "Show Order QR must NOT appear for ${hiddenStatuses[idx]}",
        composeTestRule.onAllNodesWithTag("show_order_qr_button_ORD-HIDE-$idx").fetchSemanticsNodes().isEmpty()
      )
    }
    assertTrue(
      "Show Order QR must NOT appear when paymentStatus == REJECTED",
      composeTestRule.onAllNodesWithTag("show_order_qr_button_ORD-COOK-REJECTED").fetchSemanticsNodes().isEmpty()
    )
    composeTestRule.onNodeWithTag("show_order_qr_button_ORD-COOK-1")
      .performScrollTo()
      .assertIsDisplayed()
  }

  @Test
  fun clickingShowOrderQr_opensMinimalBrandedQrScreen_withoutPii_andSupportsBack() {
    val cookingOrder = sampleOrder("ORD-QR-777", status = "PREPARING")
    val opaqueToken = "AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-AbCdEf"

    composeTestRule.setContent {
      PeterChapatiTheme {
        OrdersScreen(
          activeOrders = listOf(cookingOrder),
          onNavigateTab = {},
          onBack = {},
          tokenFlowProvider = {
            flowOf(
              Result.success(
                OrderQrTokenDoc(
                  id = opaqueToken,
                  token = opaqueToken,
                  orderId = "ORD-QR-777",
                  orderNumber = "ORD-QR-777",
                  userId = "cust_1",
                  status = "ACTIVE",
                  expiresAtMillis = System.currentTimeMillis() + 60_000L
                )
              )
            )
          }
        )
      }
    }

    composeTestRule.onNodeWithTag("show_order_qr_button_ORD-QR-777")
      .performScrollTo()
      .performClick()
    composeTestRule.onNodeWithTag("order_qr_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("order_qr_order_number").assertIsDisplayed()
    composeTestRule.onNodeWithTag("order_qr_status_label").assertIsDisplayed()
    composeTestRule.onNodeWithText("Cooking").assertIsDisplayed()
    composeTestRule.onNodeWithTag("order_qr_image").assertIsDisplayed()
    composeTestRule.onNodeWithText("Show this QR code to the administrator for verification.").assertIsDisplayed()

    // Ensure customer PII is never displayed on the QR display screen
    assertTrue(composeTestRule.onAllNodesWithText("Private Customer Name", substring = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("0712000999", substring = true).fetchSemanticsNodes().isEmpty())

    // Back returns cleanly to Orders screen
    composeTestRule.onNodeWithTag("order_qr_back_button").performClick()
    composeTestRule.onNodeWithTag("orders_screen_root").assertIsDisplayed()
  }

  @Test
  fun qrCodeGenerator_producesCryptographicOpaqueTokenAndValidBitmap() {
    val token1 = QrCodeGenerator.generateOpaqueToken()
    val token2 = QrCodeGenerator.generateOpaqueToken()
    assertTrue(token1.length >= 44)
    assertFalse(token1 == token2)
    val bitmap = QrCodeGenerator.generateQrBitmap(token1, sizePx = 256)
    assertNotNull(bitmap)
    assertEquals(256, bitmap!!.width)
    assertEquals(256, bitmap.height)
  }

  @Test
  fun adminDashboardScanTab_launchesQrScanner() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminDashboardScreen(
          onSignOut = {},
          skipCameraPreviewForTest = true
        )
      }
    }

    composeTestRule.onNodeWithTag("admin_nav_scan").performClick()
    composeTestRule.onNodeWithTag("admin_scan_order_qr_button").assertIsDisplayed()
    assertTrue(
      "Legacy mock scan button must be removed",
      composeTestRule.onAllNodesWithTag("simulate_scan_button").fetchSemanticsNodes().isEmpty()
    )
    composeTestRule.onNodeWithTag("admin_scan_order_qr_button").performClick()
    composeTestRule.onNodeWithTag("admin_qr_scanner_screen_root").assertIsDisplayed()
  }

  @Test
  fun adminQrVerifiedView_displaysVerifiedCustomerAndDistinctPaymentStatuses() {
    var activePaymentStatus by mutableStateOf(OrderPaymentDisplayStatus.PAID_VERIFIED)
    var scanAgainCount = 0

    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminQrVerifiedView(
          result = VerifiedOrderResult(
            orderId = "ORD-VER-901",
            orderNumber = "ORD-VER-901",
            dateOrderedFormatted = "Nov 15, 2026 at 11:20 AM",
            paymentStatus = activePaymentStatus,
            rawPaymentStatus = activePaymentStatus.name,
            fulfillmentType = "DINE_IN",
            isRepeatedScan = true,
            scanCount = 2
          ),
          onScanAnother = { scanAgainCount++ },
          onBackToOrders = {}
        )
      }
    }

    val statuses = listOf(
      OrderPaymentDisplayStatus.PAID_VERIFIED to "Verified (Paid)",
      OrderPaymentDisplayStatus.PENDING_VERIFICATION to "Pending Verification",
      OrderPaymentDisplayStatus.REJECTED to "Rejected / Failed",
      OrderPaymentDisplayStatus.REFUNDED to "Refunded"
    )

    statuses.forEachIndexed { index, (paymentEnum, expectedLabel) ->
      activePaymentStatus = paymentEnum
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("admin_qr_verified_screen").assertIsDisplayed()
      composeTestRule.onNodeWithText("Verified Customer").assertIsDisplayed()
      composeTestRule.onNodeWithText("Order successfully verified.").assertIsDisplayed()
      composeTestRule.onNodeWithText("ORD-VER-901").assertIsDisplayed()
      composeTestRule.onNodeWithText("Nov 15, 2026 at 11:20 AM").assertIsDisplayed()
      composeTestRule.onNodeWithText(expectedLabel).assertIsDisplayed()
      composeTestRule.onNodeWithTag("verified_repeat_scan_note").assertIsDisplayed()
      composeTestRule.onNodeWithTag("scan_another_qr_button").performScrollTo().performClick()
      assertEquals(index + 1, scanAgainCount)
    }
  }

  @Test
  fun adminQrScannerScreen_rendersUserFriendlyPermissionDeniedError() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminQrScannerScreen(
          onBack = {},
          initialUiState = AdminScannerUiState.PermissionDenied,
          skipCameraPreviewForTest = true
        )
      }
    }
    composeTestRule.onNodeWithTag("scanner_permission_error_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Camera Permission Required").assertIsDisplayed()
    composeTestRule.onNodeWithTag("scanner_grant_camera_button").assertIsDisplayed()
  }

  @Test
  fun adminQrScannerScreen_rendersUserFriendlyInvalidQrError() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminQrScannerScreen(
          onBack = {},
          initialUiState = AdminScannerUiState.VerificationError(
            AppError(
              title = "Unrecognized QR Code",
              message = "This QR code could not be matched to an active order.",
              category = ErrorCategory.QR_VERIFICATION,
              actionLabel = "Scan Again",
              canRetry = true
            )
          ),
          skipCameraPreviewForTest = true
        )
      }
    }
    composeTestRule.onNodeWithTag("scanner_verification_error_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Unrecognized QR Code").assertIsDisplayed()
  }

  @Test
  fun globalErrorMapper_neverLeaksTechnicalDetails_andComponentsRenderCleanly() {
    val throwables = listOf(
      FirebaseFirestoreException(
        "PERMISSION_DENIED: Missing or insufficient permissions on orders/ORD-123",
        FirebaseFirestoreException.Code.PERMISSION_DENIED
      ),
      FirebaseFirestoreException(
        "UNAVAILABLE: io.grpc.StatusRuntimeException at com.google.firebase.firestore.FirestoreClient.kt:42",
        FirebaseFirestoreException.Code.UNAVAILABLE
      ),
      SocketTimeoutException("connect timed out to http://127.0.0.1:8085"),
      RuntimeException("java.lang.IllegalStateException: Cloud Firestore query failed at OrderRepo.kt:99")
    )

    val contexts = ErrorContext.entries
    for (err in throwables) {
      for (ctx in contexts) {
        val mapped = AppErrorMapper.fromThrowable(err, ctx)
        assertNoTechnicalLeak(mapped.title)
        assertNoTechnicalLeak(mapped.message)
      }
    }

    val sanitizedInline = AppErrorMapper.sanitizeMessage(
      "com.google.firebase.FirebaseException: Cloud Firestore timeout at Home.kt:12"
    )
    assertNoTechnicalLeak(sanitizedInline)

    val authMapped = AuthRepository.mapAuthException(
      FirebaseNetworkException("A network error occurred")
    )
    assertNoTechnicalLeak(authMapped)

    var retried = false
    composeTestRule.setContent {
      PeterChapatiTheme {
        androidx.compose.foundation.layout.Column {
          AppErrorCard(
            error = AppErrorMapper.fromThrowable(throwables[0], ErrorContext.ORDERS),
            onPrimaryAction = { retried = true },
            showSupportOption = true
          )
          AppInlineErrorBanner(
            title = "Unable to Save",
            message = sanitizedInline,
            onRetry = { retried = true }
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("app_error_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_inline_error_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("app_error_retry_button").performClick()
    assertTrue(retried)
  }

  @Test
  fun forgotPasswordScreen_rendersCleanValidationError() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        ForgotPasswordScreen(onBackToLogin = {})
      }
    }
    composeTestRule.onNodeWithTag("send_reset_button").performClick()
    composeTestRule.onNodeWithText("Please enter a valid email address").assertIsDisplayed()
  }

  @Test
  fun adminProductSettings_addFrameSyncsNewProductToCustomerHomeAndDetail() {
    var showCustomerView by mutableStateOf(false)
    var selectedCustomerProductId by mutableStateOf<String?>(null)

    composeTestRule.setContent {
      PeterChapatiTheme {
        if (!showCustomerView) {
          AdminDashboardScreen(
            onSignOut = {},
            skipRepositoryInitForTest = true
          )
        } else if (selectedCustomerProductId != null) {
          ProductDetailScreen(
            productId = selectedCustomerProductId!!,
            onBack = { selectedCustomerProductId = null },
            onAddToCart = {}
          )
        } else {
          HomeScreen(
            onSelectCategory = { selectedCustomerProductId = it }
          )
        }
      }
    }

    // 1. Open Admin Settings tab -> verify Product Settings & '+' empty frame are visible
    composeTestRule.onNodeWithTag("admin_nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_product_settings_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_add_product_frame").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    // 2. Fill Add Product dialog and save a new product
    composeTestRule.onNodeWithTag("admin_product_editor_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_product_image_picker_frame").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_product_name_input").performTextInput("Zanzibar Mandazi")
    composeTestRule.onNodeWithTag("admin_product_price_input").performTextInput("1200")
    composeTestRule.onNodeWithTag("admin_product_subtitle_input").performTextInput("Warm coconut cardamom pastry")
    composeTestRule.onNodeWithTag("admin_save_product_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Verify new product appears in Admin Product Settings card
    composeTestRule.onNodeWithTag("admin_product_card_zanzibar_mandazi").performScrollTo().assertIsDisplayed()

    // 3. Switch to Customer Home and verify immediate sync + ProductDetailScreen resolution
    showCustomerView = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("product_card_zanzibar_mandazi").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("product_detail_screen_zanzibar_mandazi").assertIsDisplayed()
    composeTestRule.onNodeWithText("Zanzibar Mandazi").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("TZS 1,200")[0].assertIsDisplayed()
  }

  @Test
  fun adminQrScannerScreen_playsBellSoundOnlyWhenVerificationSucceeds() {
    var verifiedBellCount = 0
    var showVerified by mutableStateOf(false)

    composeTestRule.setContent {
      PeterChapatiTheme {
        if (!showVerified) {
          AdminQrScannerScreen(
            onBack = {},
            initialUiState = AdminScannerUiState.VerificationError(
              AppError(
                title = "Invalid QR",
                message = "Not valid",
                category = ErrorCategory.QR_VERIFICATION
              )
            ),
            skipCameraPreviewForTest = true,
            onPlayVerifiedSound = { verifiedBellCount++ }
          )
        } else {
          AdminQrScannerScreen(
            onBack = {},
            initialUiState = AdminScannerUiState.Verified(
              VerifiedOrderResult(
                orderId = "ORD-BELL-1",
                orderNumber = "ORD-BELL-1",
                dateOrderedFormatted = "Nov 16, 2026",
                paymentStatus = OrderPaymentDisplayStatus.PAID_VERIFIED,
                rawPaymentStatus = "VERIFIED",
                fulfillmentType = "DELIVERY",
                isRepeatedScan = false,
                scanCount = 1
              )
            ),
            skipCameraPreviewForTest = true,
            onPlayVerifiedSound = { verifiedBellCount++ }
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    assertEquals(0, verifiedBellCount)

    showVerified = true
    composeTestRule.waitForIdle()
    assertEquals(1, verifiedBellCount)
  }

  @Test
  fun mainActivity_coldLaunchRendersSplashWithoutCrash() {
    val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
    val activity = controller.get()
    assertNotNull(activity)
    assertFalse(activity.isFinishing)
    controller.pause().stop().destroy()
  }

  @Test
  fun cartScreen_displaysSelectedDeliveryAddressInsteadOfHardcodedCurrentLocation() {
    val selectedAddress = "Masaki, Chole Road"
    val cartItem = CartItem(
      id = "chapati",
      menuItemCode = "chapati",
      name = "Chapati",
      description = "Flaky chapati",
      unitPrice = 600,
      quantity = 2,
      imageRes = R.drawable.food_chapati
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        com.example.ui.cart.FilledCartView(
          cartItems = listOf(cartItem),
          onUpdateQuantity = { _, _ -> },
          onClearCart = {},
          onOrderCreated = {},
          onBack = {},
          defaultAddress = selectedAddress
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText(selectedAddress).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun ordersScreen_displaysOrderDeliveryAddressInsteadOfHardcodedCurrentLocation() {
    val selectedAddress = "Masaki, Chole Road"
    val order = ActiveOrder(
      orderId = "ord_addr_1",
      orderNumber = "ORD-ADDR-1",
      refNumber = "ORD-ADDR-1",
      orderedTime = "12:15 PM",
      status = "PAYMENT_SUBMITTED",
      items = listOf(
        CartItem(
          id = "chapati",
          menuItemCode = "chapati",
          name = "Chapati",
          description = "Flaky chapati",
          unitPrice = 600,
          quantity = 2,
          imageRes = R.drawable.food_chapati
        )
      ),
      itemsSubtotal = 1200,
      totalSpent = 1200,
      fulfillmentType = "DELIVERY",
      deliveryAddress = selectedAddress,
      paymentStatus = "PENDING_VERIFICATION"
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        OrdersScreen(
          activeOrders = listOf(order),
          onNavigateTab = {},
          onBack = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Delivery to: $selectedAddress").assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun productDetailScreen_mainiPreservesServingOptionAndJuiceUsesLiveMenuPrice() {
    MenuRepository.setCachedMenuItems(
      MenuRepository.DEFAULT_APPROVED_MENU.map {
        if (it.id == "juice") it.copy(priceTzs = 1500) else it
      }
    )

    val addedItems = mutableListOf<CartItem>()
    var activeProduct by mutableStateOf("maini")

    composeTestRule.setContent {
      PeterChapatiTheme {
        ProductDetailScreen(
          productId = activeProduct,
          onBack = {},
          onAddToCart = { addedItems.add(it) }
        )
      }
    }

    composeTestRule.onNodeWithTag("serving_option_takeaway").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("add_to_cart_cta").performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, addedItems.size)
    assertEquals("maini_packaged", addedItems[0].id)
    assertEquals("Packaged", addedItems[0].selectedOption)

    activeProduct = "juice"
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodesWithText("TZS 1,500")[0].assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun customerScreens_attachPullToRefreshAndRespondToSwipeDown() {
    var activeScreen by mutableStateOf("home")
    val sampleOrders = listOf(sampleOrder("ORD-CUST-PTR", status = "PREPARING"))

    composeTestRule.setContent {
      PeterChapatiTheme {
        when (activeScreen) {
          "home" -> HomeScreen(onSelectCategory = {})
          "orders" -> OrdersScreen(activeOrders = sampleOrders, onNavigateTab = {}, onBack = {})
          "account" -> AccountScreen(onNavigateTab = {}, onBack = {})
          "cart_empty" -> CartScreen(
            cartItems = emptyList(),
            onUpdateQuantity = { _, _ -> },
            onAddCrossSell = {},
            onClearCart = {},
            onOrderCreated = {},
            onNavigateTab = {},
            onBack = {},
            onBrowseMenus = {}
          )
          "cart_filled" -> CartScreen(
            cartItems = sampleOrders.first().items,
            onUpdateQuantity = { _, _ -> },
            onAddCrossSell = {},
            onClearCart = {},
            onOrderCreated = {},
            onNavigateTab = {},
            onBack = {},
            onBrowseMenus = {}
          )
          "product" -> ProductDetailScreen(
            productId = "chapati",
            onBack = {},
            onAddToCart = {}
          )
        }
      }
    }

    listOf(
      "home" to "home_pull_to_refresh",
      "orders" to "orders_pull_to_refresh",
      "account" to "account_pull_to_refresh",
      "cart_empty" to "cart_pull_to_refresh",
      "cart_filled" to "cart_pull_to_refresh",
      "product" to "product_detail_pull_to_refresh"
    ).forEach { (screenKey, tag) ->
      activeScreen = screenKey
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
      composeTestRule.onNodeWithTag(tag).performTouchInput {
        swipeDown(startY = top + 40f, endY = top + 360f)
      }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
    }
  }
}
