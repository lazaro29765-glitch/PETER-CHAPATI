package com.example

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.LocalScrollRevealController
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.ScrollRevealViewportController
import kotlinx.coroutines.launch
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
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
import com.example.ui.components.AppFloatingBottomBar
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.components.staggeredEntrance
import com.example.ui.home.HomeScreen
import com.example.ui.home.MenuSection
import com.example.ui.home.NavigationTab
import com.example.ui.orders.OrderQrScreen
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
    com.example.util.NetworkConnectivityObserver.setOnlineForTest(null)
    OrderRepository.clearInMemoryOrdersForTest()
    MenuRepository.resetForTest()
    com.example.data.StorefrontConfigRepository.resetForTest()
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
  fun ordersScreen_showsOrderQrMiniIconOnlyWhenOrderIsInReadyStage() {
    val preReadyStatuses = listOf(
      "PENDING_PAYMENT" to "PENDING_VERIFICATION",
      "PAYMENT_SUBMITTED" to "PENDING_VERIFICATION",
      "PAYMENT_VERIFIED" to "VERIFIED",
      "ACCEPTED" to "VERIFIED",
      "PREPARING" to "VERIFIED",
      "REJECTED" to "REJECTED",
      "CANCELLED" to "PENDING_VERIFICATION"
    )
    val readyStatuses = listOf(
      "READY",
      "OUT_FOR_DELIVERY"
    )

    val orders = preReadyStatuses.mapIndexed { idx, (st, pay) ->
      sampleOrder(
        "ORD-UNAPP-$idx",
        status = st,
        paymentStatus = pay
      )
    } + readyStatuses.mapIndexed { idx, st ->
      sampleOrder("ORD-APP-$idx", status = st, paymentStatus = "VERIFIED")
    } + listOf(
      sampleOrder("ORD-APP-REJECTED", status = "READY", paymentStatus = "REJECTED")
    )

    OrderRepository.setInMemoryPastOrdersForTest(
      listOf(
        com.example.model.PastOrder(
          id = "ORD-PAST-APPROVED",
          orderNumber = "ORD-PAST-APPROVED",
          status = "Delivered",
          isDelivered = true,
          timeText = "Yesterday",
          priceTzs = "TZS 2,400",
          dateCompletedMillis = System.currentTimeMillis() - 3600_000L,
          totalAmountTzs = 2400
        )
      )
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

    preReadyStatuses.forEachIndexed { idx, (st, _) ->
      if (st == "REJECTED" || st == "CANCELLED") return@forEachIndexed
      composeTestRule.onNodeWithTag("active_order_card_ORD-UNAPP-$idx")
        .performScrollTo()
        .assertIsDisplayed()
      assertTrue(
        "QR mini icon must NOT appear before ready stage ($st)",
        composeTestRule.onAllNodesWithTag("show_order_qr_button_ORD-UNAPP-$idx").fetchSemanticsNodes().isEmpty()
      )
    }
    readyStatuses.indices.forEach { idx ->
      composeTestRule.onNodeWithTag("show_order_qr_button_ORD-APP-$idx")
        .performScrollTo()
        .assertIsDisplayed()
    }

    // Cancelled / Rejected orders move to the Cancelled tab and never expose a QR button
    composeTestRule.onNodeWithTag("tab_cancelled_orders")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cancelled_order_card_ORD-APP-REJECTED")
      .performScrollTo()
      .assertIsDisplayed()
    assertTrue(
      "QR mini icon must NOT appear when paymentStatus == REJECTED",
      composeTestRule.onAllNodesWithTag("show_order_qr_button_ORD-APP-REJECTED").fetchSemanticsNodes().isEmpty()
    )

    // Switch to Completed tab: no inline QR button on completed card; clicking card opens detail sheet with QR at bottom
    composeTestRule.onNodeWithTag("tab_completed_orders")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    assertTrue(
      "Inline QR button must not appear on minimalist completed order card",
      composeTestRule.onAllNodesWithTag("show_past_order_qr_button_ORD-PAST-APPROVED").fetchSemanticsNodes().isEmpty()
    )
    composeTestRule.onNodeWithTag("recent_order_card_ORD-PAST-APPROVED")
      .performScrollTo()
      .performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("recent_order_detail_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("recent_order_detail_qr_image").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun clickingShowOrderQr_opensMinimalBrandedQrScreen_withoutPii_andShowsTopRightScanCountWhenScanned() {
    val readyOrder = sampleOrder("ORD-QR-777", status = "READY", paymentStatus = "VERIFIED")
    val opaqueToken = "AbCdEfGhIjKlMnOpQrStUvWxYz0123456789_-AbCdEf"
    var scanCountState by mutableIntStateOf(0)

    composeTestRule.setContent {
      PeterChapatiTheme {
        OrdersScreen(
          activeOrders = listOf(readyOrder),
          onNavigateTab = {},
          onBack = {},
          tokenFlowProvider = {
            kotlinx.coroutines.flow.flow {
              emit(
                Result.success(
                  OrderQrTokenDoc(
                    id = opaqueToken,
                    token = opaqueToken,
                    orderId = "ORD-QR-777",
                    orderNumber = "ORD-QR-777",
                    userId = "cust_1",
                    status = "ACTIVE",
                    expiresAtMillis = System.currentTimeMillis() + 60_000L,
                    scanCount = scanCountState
                  )
                )
              )
            }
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
    composeTestRule.onNodeWithText("Ready", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("order_qr_image").assertIsDisplayed()
    val qrContainerBounds = composeTestRule.onNodeWithTag("order_qr_container").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    val maxCompactPx = with(composeTestRule.density) { 120.dp.toPx() }
    assertTrue("QR code container must be small and frameless, got ${qrContainerBounds.width}px", qrContainerBounds.width <= maxCompactPx)
    composeTestRule.onNodeWithText("Show this QR code to the staff for verification.").assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("order_qr_scan_count_badge").fetchSemanticsNodes().isEmpty())

    // Ensure customer PII is never displayed on the QR display screen
    assertTrue(composeTestRule.onAllNodesWithText("Private Customer Name", substring = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("0712000999", substring = true).fetchSemanticsNodes().isEmpty())

    // Back returns cleanly, then reopen after QR is scanned once -> top-right "1" icon appears
    composeTestRule.onNodeWithTag("order_qr_back_button").performClick()
    composeTestRule.onNodeWithTag("orders_screen_root").assertIsDisplayed()

    scanCountState = 1
    composeTestRule.onNodeWithTag("show_order_qr_button_ORD-QR-777").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    val badgeNode = composeTestRule.onNodeWithTag("order_qr_scan_count_badge").assertIsDisplayed().fetchSemanticsNode()
    val rootBounds = composeTestRule.onNodeWithTag("order_qr_screen_root").fetchSemanticsNode().boundsInRoot
    assertTrue(badgeNode.boundsInRoot.left > rootBounds.center.x)
    assertTrue(badgeNode.boundsInRoot.top < rootBounds.center.y)
    composeTestRule.onNodeWithText("1", useUnmergedTree = true).assertIsDisplayed()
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
  fun adminQrVerifiedView_showsTick_orderNumber_fullName_orderDateTime_amount_andTopRightScanCount() {
    var currentScanCount by mutableIntStateOf(1)
    var scanAgainCount = 0

    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminQrVerifiedView(
          result = VerifiedOrderResult(
            orderId = "ORD-VER-901",
            orderNumber = "ORD-VER-901",
            customerFullName = "Neema Juma",
            amountTzs = 2400,
            dateOrderedFormatted = "Nov 15, 2026 at 11:20 AM",
            paymentStatus = OrderPaymentDisplayStatus.PAID_VERIFIED,
            rawPaymentStatus = "VERIFIED",
            fulfillmentType = "DINE_IN",
            isRepeatedScan = false,
            scanCount = currentScanCount
          ),
          onScanAnother = { scanAgainCount++ },
          onBackToOrders = {}
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_qr_verified_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("verified_tick_animation").assertIsDisplayed()
    composeTestRule.onNodeWithText("Verified Customer").assertIsDisplayed()
    composeTestRule.onNodeWithText("Order successfully verified.").assertIsDisplayed()
    composeTestRule.onNodeWithTag("verified_order_number").assertIsDisplayed()
    composeTestRule.onNodeWithText("ORD-VER-901").assertIsDisplayed()
    composeTestRule.onNodeWithTag("verified_customer_full_name").assertIsDisplayed()
    composeTestRule.onNodeWithText("Neema Juma").assertIsDisplayed()
    composeTestRule.onNodeWithTag("verified_order_date_time").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Nov 15, 2026 at 11:20 AM").assertIsDisplayed()
    composeTestRule.onNodeWithTag("verified_order_amount").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("TZS 2,400").assertIsDisplayed()

    // Payment Status & itemized list remain omitted from summary card
    assertTrue(composeTestRule.onAllNodesWithText("Payment Status").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Chapati", substring = true).fetchSemanticsNodes().isEmpty())

    // Top-right scan count number badge displays "1" and updates to "2"
    val badgeBounds1 = composeTestRule.onNodeWithTag("verified_scan_count_badge").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    val screenBounds = composeTestRule.onNodeWithTag("admin_qr_verified_screen").fetchSemanticsNode().boundsInRoot
    assertTrue(badgeBounds1.left > screenBounds.center.x)
    assertTrue(badgeBounds1.top < screenBounds.center.y)
    composeTestRule.onNodeWithText("1", useUnmergedTree = true).assertIsDisplayed()

    currentScanCount = 2
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("2", useUnmergedTree = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("scan_another_qr_button").performScrollTo().performClick()
    assertEquals(1, scanAgainCount)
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

    // 1. Open Admin Settings -> Menus & Products -> verify '+' empty frame is visible
    composeTestRule.onNodeWithTag("admin_nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_settings_item_products").performScrollTo().performClick()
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
  fun adminQrScannerScreen_repeatedScan_showsBlockSignQrUsed_timestamp_noTick_andDifferentSound() {
    var verifiedBellCount = 0
    var alreadyUsedSoundCount = 0
    var scanMode by mutableIntStateOf(0) // 0 = first verified scan, 1 = second (already used) scan

    composeTestRule.setContent {
      PeterChapatiTheme {
        if (scanMode == 0) {
          AdminQrScannerScreen(
            onBack = {},
            initialUiState = AdminScannerUiState.Verified(
              VerifiedOrderResult(
                orderId = "ORD-DUP-1",
                orderNumber = "ORD-DUP-1",
                customerFullName = "Amina Juma",
                amountTzs = 4800,
                dateOrderedFormatted = "Nov 16, 2026 at 9:45 AM",
                paymentStatus = OrderPaymentDisplayStatus.PAID_VERIFIED,
                rawPaymentStatus = "VERIFIED",
                fulfillmentType = "DELIVERY",
                isRepeatedScan = false,
                scanCount = 1
              )
            ),
            skipCameraPreviewForTest = true,
            onPlayVerifiedSound = { verifiedBellCount++ },
            onPlayAlreadyUsedSound = { alreadyUsedSoundCount++ }
          )
        } else {
          AdminQrScannerScreen(
            onBack = {},
            initialUiState = AdminScannerUiState.Verified(
              VerifiedOrderResult(
                orderId = "ORD-DUP-1",
                orderNumber = "ORD-DUP-1",
                customerFullName = "Amina Juma",
                amountTzs = 4800,
                dateOrderedFormatted = "Nov 16, 2026 at 9:45 AM",
                usedAtFormatted = "Nov 16, 2026 at 10:05 AM",
                paymentStatus = OrderPaymentDisplayStatus.PAID_VERIFIED,
                rawPaymentStatus = "VERIFIED",
                fulfillmentType = "DELIVERY",
                isRepeatedScan = true,
                scanCount = 2
              )
            ),
            skipCameraPreviewForTest = true,
            onPlayVerifiedSound = { verifiedBellCount++ },
            onPlayAlreadyUsedSound = { alreadyUsedSoundCount++ }
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("verified_tick_animation").assertIsDisplayed()
    composeTestRule.onNodeWithTag("verified_order_date_time").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Nov 16, 2026 at 9:45 AM").assertIsDisplayed()
    assertEquals(1, verifiedBellCount)
    assertEquals(0, alreadyUsedSoundCount)

    // Switch to duplicate scan result
    scanMode = 1
    composeTestRule.waitForIdle()

    assertTrue(
      "Verified tick animation must NOT be shown on duplicate QR scan",
      composeTestRule.onAllNodesWithTag("verified_tick_animation").fetchSemanticsNodes().isEmpty()
    )
    composeTestRule.onNodeWithTag("admin_qr_already_used_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("qr_used_block_icon").assertIsDisplayed()
    composeTestRule.onNodeWithTag("qr_used_heading").assertIsDisplayed()
    composeTestRule.onNodeWithText("QR Used").assertIsDisplayed()
    composeTestRule.onNodeWithTag("qr_used_timestamp_text").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Nov 16, 2026 at 10:05 AM").assertIsDisplayed()
    assertEquals(1, verifiedBellCount)
    assertEquals(1, alreadyUsedSoundCount)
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
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun cartScreen_rendersItemsCleanly_withoutRemovedDeliveryLocationCard() {
    val selectedAddress = "Masaki, Chole Road"
    val initialItem = CartItem(
      id = "chapati",
      menuItemCode = "chapati",
      name = "Chapati",
      description = "Flaky golden flatbread",
      unitPrice = 1000,
      quantity = 1,
      imageRes = R.drawable.food_chapati
    )
    var items by mutableStateOf(listOf(initialItem))

    composeTestRule.setContent {
      PeterChapatiTheme {
        com.example.ui.cart.CartScreen(
          cartItems = items,
          onUpdateQuantity = { id, newQty ->
            items = if (newQty <= 0) {
              items.filterNot { it.id == id }
            } else {
              items.map { if (it.id == id) it.copy(quantity = newQty) else it }
            }
          },
          onClearCart = { items = emptyList() },
          onBrowseMenus = {},
          onNavigateTab = {},
          onBack = {},
          currentAddress = selectedAddress
        )
      }
    }
    composeTestRule.waitForIdle()

    // Reference Cart header, subtitle, item card, summary rows, Checkout CTA, and no bottom bar or fulfillment box or mock tokens
    composeTestRule.onNodeWithText("My Cart").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cart_items_subtitle").assertTextEquals("1 Item")
    composeTestRule.onNodeWithTag("cart_menu_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cart_item_card_chapati").assertIsDisplayed()
    composeTestRule.onNodeWithText("Chapati", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Flaky golden flatbread", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Subtotal", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Delivery", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Total", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("go_to_checkout_button").assertTextEquals("Checkout")
    assertTrue(composeTestRule.onAllNodesWithText("Tzs", substring = true, useUnmergedTree = true).fetchSemanticsNodes().size >= 2)
    assertTrue(composeTestRule.onAllNodesWithText("tokens", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("floating_bottom_bar").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("clear_cart_button").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("delivery_location_card").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Select Fulfillment Method").fetchSemanticsNodes().isEmpty())

    // Horizontal stepper increments item count & updates Tzs prices
    composeTestRule.onNodeWithTag("increase_chapati").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cart_items_subtitle").assertTextEquals("2 Items")
    assertTrue(composeTestRule.onAllNodesWithText("2,000", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())

    // Swiping the cart item left reveals the delete icon in the blank space and deletes the item
    composeTestRule.onNodeWithTag("cart_item_card_chapati").performTouchInput {
      swipeLeft(startX = right - 20f, endX = right - 180f)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("delete_cart_item_chapati").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertTrue(composeTestRule.onAllNodesWithTag("cart_item_card_chapati").fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithText("Your cart is empty").assertIsDisplayed()
  }

  @Test
  fun ordersScreen_hidesDeliveryAddressLineAndMotorcycleIconEvenWhenOrderIsExpanded() {
    val selectedAddress = "Masaki, Chole Road"
    val order = ActiveOrder(
      orderId = "ord_addr_1",
      orderNumber = "ORD-ADDR-1",
      refNumber = "ORD-ADDR-1",
      orderedTime = "12:15 PM",
      status = "READY",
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
      paymentStatus = "VERIFIED"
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
    composeTestRule.onNodeWithTag("active_order_number_ORD-ADDR-1", useUnmergedTree = true).assertIsDisplayed()
    assertTrue(
      "Top-right status pill must be removed from Active order card",
      composeTestRule.onAllNodesWithTag("active_order_status_ORD-ADDR-1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
    )
    composeTestRule.onNodeWithTag("show_order_qr_button_ORD-ADDR-1").performScrollTo().assertIsDisplayed()
    assertTrue(
      "Delivery address line must not be displayed inside active order card",
      composeTestRule.onAllNodesWithText("Delivery to: $selectedAddress").fetchSemanticsNodes().isEmpty()
    )
    assertTrue(
      "Motorcycle icon next to QR button must be removed",
      composeTestRule.onAllNodesWithContentDescription("Delivery order").fetchSemanticsNodes().isEmpty()
    )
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
            onClearCart = {},
            onOrderCreated = {},
            onNavigateTab = {},
            onBack = {},
            onBrowseMenus = {}
          )
          "cart_filled" -> CartScreen(
            cartItems = sampleOrders.first().items,
            onUpdateQuantity = { _, _ -> },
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

  @Test
  fun staggeredEntrance_completesCleanlyAndRespectsReducedMotion() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val previousScale = try {
      android.provider.Settings.Global.getFloat(
        context.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
      )
    } catch (_: Throwable) {
      1f
    }

    try {
      // 1. Reduced-motion mode (ANIMATOR_DURATION_SCALE == 0f) renders immediately without delay
      android.provider.Settings.Global.putFloat(
        context.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
        0f
      )
      assertTrue(isReducedMotionEnabled(context))

      var showNormal by mutableStateOf(false)
      composeTestRule.setContent {
        PeterChapatiTheme {
          androidx.compose.foundation.layout.Column {
            androidx.compose.material3.Text(
              text = "Stagger Header",
              modifier = androidx.compose.ui.Modifier.staggeredEntrance(index = 0)
            )
            if (showNormal) {
              androidx.compose.material3.Text(
                text = "Stagger Delayed Card",
                modifier = androidx.compose.ui.Modifier.staggeredEntrance(index = 4)
              )
            }
          }
        }
      }

      composeTestRule.onNodeWithText("Stagger Header").assertIsDisplayed()

      // 2. Restore normal motion scale and verify delayed card settles to full visibility
      android.provider.Settings.Global.putFloat(
        context.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
      )
      assertFalse(isReducedMotionEnabled(context))
      showNormal = true
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithText("Stagger Delayed Card").assertIsDisplayed()
    } finally {
      android.provider.Settings.Global.putFloat(
        context.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
        previousScale
      )
    }
  }

  @Test
  fun staggeredEntrance_scrollRevealControllerSpacesBatchSequentially() {
    val controller = ScrollRevealViewportController(
      initialEnterThresholdPx = 36f,
      scrollEnterThresholdPx = 84f,
      maxExitThresholdPx = 48f
    )
    val delays = (0 until 5).map { controller.claimScrollStaggerDelayMs() }
    assertEquals(listOf(0, 120, 240, 360, 480), delays)
  }

  @Test
  fun scrollReveal_scrollState_revealsOnScrollDown_hidesOnScrollUp_andReReveals() {
    lateinit var scrollState: androidx.compose.foundation.ScrollState
    lateinit var coroutineScope: kotlinx.coroutines.CoroutineScope
    var controllerRef: ScrollRevealViewportController? = null

    composeTestRule.setContent {
      scrollState = rememberScrollState()
      coroutineScope = rememberCoroutineScope()
      PeterChapatiTheme {
        androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.height(300.dp)) {
          ScrollRevealContainer(scrollState = scrollState) { viewportModifier ->
            controllerRef = LocalScrollRevealController.current
            androidx.compose.foundation.layout.Column(
              modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .then(viewportModifier)
                .verticalScroll(scrollState)
            ) {
              repeat(6) { idx ->
                androidx.compose.material3.Text(
                  text = "Scroll Item $idx",
                  modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .staggeredEntrance(index = idx, triggerKey = "scroll_item_$idx")
                    .testTag("scroll_item_$idx")
                )
              }
            }
          }
        }
      }
    }

    composeTestRule.waitForIdle()
    val controller = controllerRef!!
    // Top items clearly visible inside 300dp viewport start revealed; below-the-fold items start hidden
    val initialStates = controller.childRevealedStates()
    assertTrue("Top items should initially be revealed", initialStates.first())
    assertFalse("Below-the-fold items should wait until scrolled into view", initialStates[3])
    assertFalse("Bottom item should start hidden", initialStates.last())

    // Small scroll where item 3 barely peeks (~10dp < 28% of 120dp) must NOT trigger early reveal
    val peekPx = with(composeTestRule.density) { 70.dp.roundToPx() }
    composeTestRule.runOnIdle {
      coroutineScope.launch { scrollState.scrollTo(peekPx) }
    }
    composeTestRule.waitForIdle()
    assertFalse(
      "Item barely peeking at bottom edge must stay hidden until user scrolls to reach it",
      controller.childRevealedStates()[3]
    )

    // Scroll further so item 3 is meaningfully in view (>= 34dp visible) -> reveals smoothly
    val reachItem3Px = with(composeTestRule.density) { 105.dp.roundToPx() }
    composeTestRule.runOnIdle {
      coroutineScope.launch { scrollState.scrollTo(reachItem3Px) }
    }
    composeTestRule.waitForIdle()
    assertTrue(
      "Item should reveal once scrolled meaningfully into view",
      controller.childRevealedStates()[3]
    )
    assertFalse("Still-unreachable bottom item must remain hidden", controller.childRevealedStates().last())

    // Scroll down to bottom -> bottom item reveals
    composeTestRule.runOnIdle {
      coroutineScope.launch { scrollState.scrollTo(scrollState.maxValue) }
    }
    composeTestRule.waitForIdle()
    val scrolledDownStates = controller.childRevealedStates()
    assertTrue("Bottom item should reveal when scrolling down", scrolledDownStates.last())

    // Scroll back up to top -> bottom items smoothly animate out (targetRevealed = false)
    composeTestRule.runOnIdle {
      coroutineScope.launch { scrollState.scrollTo(0) }
    }
    composeTestRule.waitForIdle()
    val scrolledUpStates = controller.childRevealedStates()
    assertTrue("Top item should stay visible at top", scrolledUpStates.first())
    assertFalse("Bottom item should hide when scrolling back up", scrolledUpStates.last())

    // Scroll down again -> hidden items reveal again
    composeTestRule.runOnIdle {
      coroutineScope.launch { scrollState.scrollTo(scrollState.maxValue) }
    }
    composeTestRule.waitForIdle()
    assertTrue(
      "Bottom item should reveal again when scrolling down a second time",
      controller.childRevealedStates().last()
    )
    composeTestRule.onNodeWithTag("scroll_item_5").assertIsDisplayed()
  }

  @Test
  fun scrollReveal_lazyListState_revealsOnScrollDown_hidesOnScrollUp_andReReveals() {
    lateinit var listState: androidx.compose.foundation.lazy.LazyListState
    lateinit var coroutineScope: kotlinx.coroutines.CoroutineScope
    var controllerRef: ScrollRevealViewportController? = null
    val data = (0 until 10).map { "Lazy Item $it" }

    composeTestRule.setContent {
      listState = rememberLazyListState()
      coroutineScope = rememberCoroutineScope()
      PeterChapatiTheme {
        androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.height(260.dp)) {
          ScrollRevealContainer(listState = listState) { viewportModifier ->
            controllerRef = LocalScrollRevealController.current
            LazyColumn(
              state = listState,
              modifier = androidx.compose.ui.Modifier
                .fillMaxSize()
                .then(viewportModifier)
            ) {
              itemsIndexed(data, key = { idx, _ -> idx }) { idx, label ->
                androidx.compose.material3.Text(
                  text = label,
                  modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .staggeredEntrance(index = idx.coerceAtMost(5), triggerKey = "lazy_$idx")
                    .testTag("lazy_reveal_item_$idx")
                )
              }
            }
          }
        }
      }
    }

    composeTestRule.waitForIdle()
    val controller = controllerRef!!
    assertTrue("Initial visible items should be revealed", controller.childRevealedStates().first())

    // Scroll down towards the end
    composeTestRule.runOnIdle {
      coroutineScope.launch { listState.scrollToItem(7) }
    }
    composeTestRule.waitForIdle()
    assertTrue(
      "Newly scrolled-in items must be revealed",
      controller.childRevealedStates().all { it }
    )
    composeTestRule.onNodeWithTag("lazy_reveal_item_8").assertIsDisplayed()

    // Scroll back up to the top
    composeTestRule.runOnIdle {
      coroutineScope.launch { listState.scrollToItem(0) }
    }
    composeTestRule.waitForIdle()
    assertTrue("Top item remains revealed after scrolling back up", controller.childRevealedStates().first())

    // Scroll down again
    composeTestRule.runOnIdle {
      coroutineScope.launch { listState.scrollToItem(7) }
    }
    composeTestRule.waitForIdle()
    assertTrue("Items reveal cleanly again on repeat downward scroll", controller.childRevealedStates().last())
    composeTestRule.onNodeWithTag("lazy_reveal_item_8").assertIsDisplayed()
  }

  @Test
  fun bottomBarCartBadge_isProperlyPositionedAndUnclippedInActiveAndInactiveTabs() {
    var selectedTab by mutableStateOf(NavigationTab.HOME)
    var count by mutableIntStateOf(3)

    composeTestRule.setContent {
      PeterChapatiTheme {
        AppFloatingBottomBar(
          selectedTab = selectedTab,
          onSelectTab = { selectedTab = it },
          cartItemCount = count
        )
      }
    }

    composeTestRule.waitForIdle()
    val inactiveBarBounds = composeTestRule.onNodeWithTag("floating_bottom_bar").fetchSemanticsNode().boundsInRoot
    val inactiveBadgeBounds = composeTestRule.onNodeWithTag("cart_badge_indicator", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    val inactiveBadgeTextBounds = composeTestRule.onNodeWithText("3", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot

    assertTrue(inactiveBadgeBounds.top >= inactiveBarBounds.top)
    assertTrue(inactiveBadgeBounds.bottom <= inactiveBarBounds.bottom)
    assertTrue(inactiveBadgeTextBounds.top >= inactiveBadgeBounds.top)
    assertTrue(inactiveBadgeTextBounds.bottom <= inactiveBadgeBounds.bottom)
    assertTrue(inactiveBadgeTextBounds.left >= inactiveBadgeBounds.left)
    assertTrue(inactiveBadgeTextBounds.right <= inactiveBadgeBounds.right)

    // Switch to active Cart tab and test double-digit ("9+") badge
    selectedTab = NavigationTab.CART
    count = 14
    composeTestRule.waitForIdle()

    val activePillBounds = composeTestRule.onNodeWithTag("nav_cart_active").fetchSemanticsNode().boundsInRoot
    val activeBadgeBounds = composeTestRule.onNodeWithTag("nav_badge_pill_active", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    val activeBadgeTextBounds = composeTestRule.onNodeWithText("9+", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot

    assertTrue(activeBadgeBounds.top >= activePillBounds.top)
    assertTrue(activeBadgeBounds.bottom <= activePillBounds.bottom)
    assertTrue(activeBadgeTextBounds.top >= activeBadgeBounds.top)
    assertTrue(activeBadgeTextBounds.bottom <= activeBadgeBounds.bottom)
    assertTrue(activeBadgeTextBounds.left >= activeBadgeBounds.left)
    assertTrue(activeBadgeTextBounds.right <= activeBadgeBounds.right)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w360dp-h780dp-xxhdpi")
  fun adminBottomBarOrdersBadge_isProperlyPositionedAndUnclippedInActiveAndInactiveTabs() {
    val pendingSample = (1..3).map { idx ->
      sampleOrder("ORD-ADM-B$idx", status = "PAYMENT_SUBMITTED", paymentStatus = "PENDING_VERIFICATION")
    }
    OrderRepository.setInMemoryOrdersForTest(pendingSample)

    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminDashboardScreen(
          onSignOut = {},
          skipRepositoryInitForTest = true
        )
      }
    }

    composeTestRule.waitForIdle()
    val inactiveBarBounds = composeTestRule.onNodeWithTag("admin_floating_bottom_bar").fetchSemanticsNode().boundsInRoot
    val inactiveBadgeBounds = composeTestRule.onNodeWithTag("admin_orders_badge_indicator", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    val inactiveBadgeTextBounds = composeTestRule.onNodeWithText("3", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot

    assertTrue(inactiveBadgeBounds.top >= inactiveBarBounds.top)
    assertTrue(inactiveBadgeBounds.bottom <= inactiveBarBounds.bottom)
    assertTrue(inactiveBadgeBounds.left >= inactiveBarBounds.left)
    assertTrue(inactiveBadgeBounds.right <= inactiveBarBounds.right)
    assertTrue(inactiveBadgeTextBounds.top >= inactiveBadgeBounds.top)
    assertTrue(inactiveBadgeTextBounds.bottom <= inactiveBadgeBounds.bottom)
    assertTrue(inactiveBadgeTextBounds.left >= inactiveBadgeBounds.left)
    assertTrue(inactiveBadgeTextBounds.right <= inactiveBadgeBounds.right)

    // Switch to active Orders tab with 12 pending orders ("9+" badge)
    val manyPending = (1..12).map { idx ->
      sampleOrder("ORD-ADM-M$idx", status = "PAYMENT_SUBMITTED", paymentStatus = "PENDING_VERIFICATION")
    }
    OrderRepository.setInMemoryOrdersForTest(manyPending)
    composeTestRule.onNodeWithTag("admin_nav_orders").performClick()
    composeTestRule.waitForIdle()

    val activePillBounds = composeTestRule.onNodeWithTag("admin_nav_orders_active").fetchSemanticsNode().boundsInRoot
    val activeBadgeBounds = composeTestRule.onNodeWithTag("admin_orders_badge_active", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    val activeBadgeTextBounds = composeTestRule.onNodeWithText("9+", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot

    assertTrue(activeBadgeBounds.top >= activePillBounds.top)
    assertTrue(activeBadgeBounds.bottom <= activePillBounds.bottom)
    assertTrue(activeBadgeBounds.left >= activePillBounds.left)
    assertTrue(activeBadgeBounds.right <= activePillBounds.right)
    assertTrue(activeBadgeTextBounds.top >= activeBadgeBounds.top)
    assertTrue(activeBadgeTextBounds.bottom <= activeBadgeBounds.bottom)
    assertTrue(activeBadgeTextBounds.left >= activeBadgeBounds.left)
    assertTrue(activeBadgeTextBounds.right <= activeBadgeBounds.right)
  }

  @Test
  fun adminProductSettings_canRemoveBuiltInAndCustomProducts_andSyncsToCustomerHome() {
    var showCustomerView by mutableStateOf(false)

    try {
      composeTestRule.setContent {
        PeterChapatiTheme {
          if (!showCustomerView) {
            AdminDashboardScreen(
              onSignOut = {},
              skipRepositoryInitForTest = true
            )
          } else {
            HomeScreen(onSelectCategory = {})
          }
        }
      }

      // 1. Open Admin Settings -> Menus & Products
      composeTestRule.onNodeWithTag("admin_nav_settings").performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("admin_settings_item_products").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("admin_product_settings_card").performScrollTo().assertIsDisplayed()

      // 2. Add custom product "Samosa", then remove it from its card remove icon
      composeTestRule.onNodeWithTag("admin_add_product_frame").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("admin_product_name_input").performTextInput("Samosa")
      composeTestRule.onNodeWithTag("admin_product_price_input").performTextInput("800")
      composeTestRule.onNodeWithTag("admin_save_product_button").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("admin_product_card_samosa").performScrollTo().assertIsDisplayed()

      composeTestRule.onNodeWithTag("admin_card_remove_button_samosa", useUnmergedTree = true)
        .performScrollTo()
        .performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("admin_confirm_remove_product_button").performClick()
      composeTestRule.waitForIdle()
      assertTrue(composeTestRule.onAllNodesWithTag("admin_product_card_samosa").fetchSemanticsNodes().isEmpty())

      // 3. Open built-in "beans" product editor and remove it via "Remove Product"
      composeTestRule.onNodeWithTag("admin_product_card_beans").performScrollTo().performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("admin_remove_product_button").performScrollTo().assertIsDisplayed().performClick()
      composeTestRule.waitForIdle()
      assertTrue(composeTestRule.onAllNodesWithTag("admin_product_card_beans").fetchSemanticsNodes().isEmpty())

      // 4. Switch to Customer Home and verify removed products & categories are hidden
      showCustomerView = true
      composeTestRule.waitForIdle()
      assertTrue(composeTestRule.onAllNodesWithTag("product_card_samosa").fetchSemanticsNodes().isEmpty())
      assertTrue(composeTestRule.onAllNodesWithTag("product_card_beans").fetchSemanticsNodes().isEmpty())
      assertTrue(composeTestRule.onAllNodesWithTag("category_beans").fetchSemanticsNodes().isEmpty())
      composeTestRule.onNodeWithTag("product_card_chapati").performScrollTo().assertIsDisplayed()

      // 5. Simulate Firestore refresh returning beans with isAvailable=false and samosa deleted
      val isAvailableProp = com.example.data.firebase.FirestoreMenuItem::class.java
        .getDeclaredMethod("isAvailable")
        .getAnnotation(com.google.firebase.firestore.PropertyName::class.java)
      assertEquals("isAvailable", isAvailableProp?.value)

      val refreshedFromRemote = MenuRepository.mergeRemoteWithDefaults(
        listOf(
          MenuRepository.DEFAULT_APPROVED_MENU.first { it.id == "beans" }.copy(isAvailable = false)
        )
      )
      MenuRepository.setCachedMenuItems(refreshedFromRemote)
      composeTestRule.waitForIdle()
      assertTrue(composeTestRule.onAllNodesWithTag("product_card_beans").fetchSemanticsNodes().isEmpty())
      assertTrue(composeTestRule.onAllNodesWithTag("product_card_samosa").fetchSemanticsNodes().isEmpty())
      composeTestRule.onNodeWithTag("product_card_chapati").performScrollTo().assertIsDisplayed()
    } finally {
      MenuRepository.resetForTest()
    }
  }

  @Test
  fun adminQrScannerScreen_verifyingShowsStandardLoaderWithoutCaptionText() {
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminQrScannerScreen(
          onBack = {},
          initialUiState = AdminScannerUiState.Verifying,
          skipCameraPreviewForTest = true
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(320L)

    assertTrue(composeTestRule.onAllNodesWithTag("qr_scanner_verifying_card").fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithTag("qr_scanner_verifying_loader").assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("Verifying customer order...").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Checking camera access...").fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun appPullToRefreshBox_whenRefreshing_rendersStandardRefreshIndicator() {
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PeterChapatiTheme {
        com.example.ui.components.AppPullToRefreshBox(
          isRefreshing = true,
          onRefresh = {},
          testTag = "test_pull_to_refresh"
        ) {
          androidx.compose.foundation.layout.Box(
            modifier = androidx.compose.ui.Modifier.fillMaxSize()
          )
        }
      }
    }
    composeTestRule.mainClock.advanceTimeBy(200L)

    composeTestRule.onNodeWithTag("test_pull_to_refresh_indicator").assertIsDisplayed()
    composeTestRule.onNodeWithContentDescription("Refreshing", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun customerLoadingStates_renderStandardCircularLoaders() {
    composeTestRule.mainClock.autoAdvance = false
    var screenMode by mutableStateOf("home_menu")
    composeTestRule.setContent {
      PeterChapatiTheme {
        when (screenMode) {
          "home_menu" -> MenuSection(
            menuItems = emptyList(),
            onAddItem = {},
            isLoading = true
          )
          "order_qr" -> OrderQrScreen(
            order = sampleOrder("ORD-TEST-QR", status = "PREPARING"),
            onBack = {},
            tokenFlowProvider = { kotlinx.coroutines.flow.emptyFlow() }
          )
          "auth_cta" -> com.example.ui.auth.AuthPillCtaButton(
            text = "Sign In",
            onClick = {},
            isLoading = true
          )
        }
      }
    }
    composeTestRule.mainClock.advanceTimeBy(200L)
    composeTestRule.onNodeWithTag("home_menu_loading_loader").assertIsDisplayed()

    screenMode = "order_qr"
    composeTestRule.mainClock.advanceTimeBy(60L)
    composeTestRule.onNodeWithTag("order_qr_loading_loader").assertIsDisplayed()

    screenMode = "auth_cta"
    composeTestRule.mainClock.advanceTimeBy(200L)
    composeTestRule.onNodeWithTag("auth_button_loading_indicator", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun ordersScreen_showsCookingStageWithoutAccepted_andOmitsChapatiFlippingAnimation() {
    composeTestRule.mainClock.autoAdvance = false
    var currentStatus by mutableStateOf("PAYMENT_SUBMITTED")
    var currentPaymentStatus by mutableStateOf("PENDING_VERIFICATION")

    composeTestRule.setContent {
      PeterChapatiTheme {
        OrdersScreen(
          activeOrders = listOf(
            sampleOrder(
              orderNumber = "ORD-COOK-101",
              status = currentStatus,
              paymentStatus = currentPaymentStatus
            )
          ),
          onNavigateTab = {},
          onBack = {}
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(450L)

    // Active card prominently displays order number and 3-step tracker (Placed, Cooking, Ready) without top-right status badge
    composeTestRule.onNodeWithTag("active_order_number_ORD-COOK-101", useUnmergedTree = true).assertIsDisplayed()
    assertTrue(
      composeTestRule.onAllNodesWithTag("active_order_status_ORD-COOK-101", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
    )

    // Stage 1: Placed — 3 steps are Placed, Cooking, Ready (Accepted removed), no chapati animation, NO QR button yet
    composeTestRule.onNodeWithTag("timeline_step_placed_label", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("timeline_step_cooking_label", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Cooking", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("timeline_step_ready_label", useUnmergedTree = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("show_order_qr_button_ORD-COOK-101", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Accepted").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("order_cooking_chapati_loader").fetchSemanticsNodes().isEmpty())

    // Stage 2: Admin accepts / prepares order -> Cooking step highlights without chapati-flipping loader card, STILL NO QR button
    currentStatus = "PREPARING"
    currentPaymentStatus = "VERIFIED"
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(300L)

    composeTestRule.onNodeWithTag("timeline_step_cooking_label", useUnmergedTree = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("show_order_qr_button_ORD-COOK-101", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("order_cooking_stage_card").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("order_cooking_chapati_loader").fetchSemanticsNodes().isEmpty())

    // Stage 3: Admin confirms done (READY) -> progress bar disappears immediately, centered circular Ready badge AND QR button appear
    currentStatus = "READY"
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.waitForIdle()

    assertTrue(composeTestRule.onAllNodesWithTag("timeline_step_placed_label", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("timeline_step_cooking_label", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("timeline_step_ready_label", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

    val readyCardBounds = composeTestRule.onNodeWithTag("active_order_card_ORD-COOK-101").fetchSemanticsNode().boundsInRoot
    val readyThumbBounds = composeTestRule.onNodeWithTag("active_order_thumbnail_ORD-COOK-101", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    val readyQrBounds = composeTestRule.onNodeWithTag("show_order_qr_button_ORD-COOK-101", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    assertTrue("QR icon must sit at the top right of the ready card", readyQrBounds.left > readyCardBounds.center.x && readyQrBounds.top < readyThumbBounds.top)
    assertTrue("QR icon must fill the 48dp touch target", readyQrBounds.width >= 120f && readyQrBounds.height >= 120f)

    val containerBounds = composeTestRule.onNodeWithTag("active_order_progress_bar_ORD-COOK-101", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    val readyBadgeBounds = composeTestRule.onNodeWithTag("active_order_ready_badge", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    composeTestRule.onNodeWithText("Ready", useUnmergedTree = true).assertIsDisplayed()
    assertEquals(readyBadgeBounds.width, readyBadgeBounds.height, 2f)
    assertEquals(containerBounds.center.x, readyBadgeBounds.center.x, 4f)
    assertTrue(composeTestRule.onAllNodesWithTag("order_cooking_chapati_loader").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("order_cooking_stage_card").fetchSemanticsNodes().isEmpty())
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun orderPlacedConfirmationScreen_rendersLottieTitleAndCheckProgressButton() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val rawJson = context.resources.openRawResource(R.raw.order_placed_success).bufferedReader().use { it.readText() }
    assertTrue(rawJson.contains("\"nm\":\"success\""))

    var checkProgressClickedCount = 0
    val placedOrder = sampleOrder(
      orderNumber = "ORD-PC-9090",
      status = "PAYMENT_SUBMITTED",
      paymentStatus = "PENDING_VERIFICATION"
    )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      PeterChapatiTheme {
        com.example.ui.cart.OrderPlacedConfirmationScreen(
          order = placedOrder,
          onCheckProgress = { checkProgressClickedCount++ }
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(400L)

    composeTestRule.onNodeWithTag("order_placed_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("order_placed_lottie_animation").assertIsDisplayed()
    composeTestRule.onNodeWithContentDescription("Order placed animation", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("order_placed_title").assertIsDisplayed()
    composeTestRule.onNodeWithText("Order placed").assertIsDisplayed()
    composeTestRule.onNodeWithText("ORD-PC-9090").assertIsDisplayed()

    val rootNode = composeTestRule.onNodeWithTag("order_placed_screen_root").fetchSemanticsNode()
    val buttonNode = composeTestRule.onNodeWithTag("order_placed_check_progress_button").assertIsDisplayed().fetchSemanticsNode()
    val titleNode = composeTestRule.onNodeWithTag("order_placed_title").fetchSemanticsNode()
    val animNode = composeTestRule.onNodeWithTag("order_placed_lottie_animation").fetchSemanticsNode()
    assertTrue("Title must appear below animation", titleNode.boundsInRoot.top >= animNode.boundsInRoot.bottom - 1f)
    assertTrue("Button must appear below title", buttonNode.boundsInRoot.top >= titleNode.boundsInRoot.bottom - 1f)
    assertTrue(
      "Check Progress button must be compact rather than spanning wide sideways",
      buttonNode.boundsInRoot.width < rootNode.boundsInRoot.width * 0.7f
    )

    composeTestRule.onNodeWithText("Check Progress").assertIsDisplayed()
    composeTestRule.onNodeWithTag("order_placed_check_progress_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(100L)
    assertEquals(1, checkProgressClickedCount)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun ordersScreen_threeTabs_prominentActiveCards_completedOrderAgain_cancelledTab() {
    val placedOrder = sampleOrder(
      orderNumber = "#0001",
      status = "PAYMENT_SUBMITTED",
      paymentStatus = "PENDING_VERIFICATION"
    )
    val cookingOrder = sampleOrder(
      orderNumber = "#0002",
      status = "PREPARING",
      paymentStatus = "VERIFIED"
    ).copy(
      items = listOf(
        com.example.model.CartItem(
          id = "chapati",
          menuItemCode = "chapati",
          name = "Chapati",
          description = "Flaky chapati",
          unitPrice = 1000,
          quantity = 2,
          imageRes = R.drawable.food_chapati
        ),
        com.example.model.CartItem(
          id = "beans",
          menuItemCode = "beans",
          name = "Beans",
          description = "Spiced beans",
          unitPrice = 3000,
          quantity = 1,
          imageRes = R.drawable.food_beans
        )
      ),
      totalSpent = 5000
    )
    val cancelledOrder = sampleOrder(
      orderNumber = "#0003",
      status = "CANCELLED",
      paymentStatus = "REJECTED"
    ).copy(rejectionReason = "Customer requested cancellation")

    val completedPastOrder = com.example.model.PastOrder(
      id = "doc_completed_0004",
      orderNumber = "#0004",
      status = "Delivered",
      isDelivered = true,
      timeText = "07:15 PM",
      priceTzs = "TZS 1,200",
      dateCompletedMillis = System.currentTimeMillis() - 1_800_000L,
      totalAmountTzs = 1200,
      items = placedOrder.items
    )
    OrderRepository.setInMemoryPastOrdersForTest(listOf(completedPastOrder))

    var reorderedId: String? = null
    composeTestRule.setContent {
      PeterChapatiTheme {
        OrdersScreen(
          activeOrders = listOf(placedOrder, cookingOrder, cancelledOrder),
          onNavigateTab = {},
          onBack = {},
          onReorder = { reorderedId = it }
        )
      }
    }
    composeTestRule.waitForIdle()

    // Centered "My Orders" header and contextual count subtitle
    composeTestRule.onNodeWithText("My Orders").assertIsDisplayed()
    composeTestRule.onNodeWithTag("orders_count_subtitle").assertTextEquals("2 orders placed")

    // Three tabs are present: Active, Completed, Cancelled, with a perfect circle active count badge
    composeTestRule.onNodeWithTag("tab_active_orders").assertIsDisplayed()
    val countBadgeBounds = composeTestRule.onNodeWithTag("tab_active_orders_count_badge", useUnmergedTree = true)
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    assertTrue(
      "Active count badge must be a perfect circle (width=${countBadgeBounds.width}, height=${countBadgeBounds.height})",
      kotlin.math.abs(countBadgeBounds.width - countBadgeBounds.height) < 2f
    )
    composeTestRule.onNodeWithTag("tab_completed_orders").assertIsDisplayed()
    composeTestRule.onNodeWithTag("tab_cancelled_orders").assertIsDisplayed()

    // Active tab shows minimalistic order cards (Order #0001, Order #0002) without Track Order CTA
    composeTestRule.onNodeWithTag("active_order_number_#0001", useUnmergedTree = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("active_order_status_#0001", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithTag("active_order_thumbnail_#0001", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("active_order_total_#0001", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("active_order_progress_bar_#0001", useUnmergedTree = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("track_order_button_#0001", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())

    val cardBounds = composeTestRule.onNodeWithTag("active_order_card_#0002").performScrollTo().fetchSemanticsNode().boundsInRoot
    composeTestRule.onNodeWithTag("active_order_number_#0002", useUnmergedTree = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("active_order_status_#0002", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    val thumbBounds = composeTestRule.onNodeWithTag("active_order_thumbnail_#0002", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    val thumb0Bounds = composeTestRule.onNodeWithTag("active_order_thumbnail_item_#0002_0", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    val thumb1Bounds = composeTestRule.onNodeWithTag("active_order_thumbnail_item_#0002_1", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    assertEquals(thumb0Bounds.top, thumb1Bounds.top, 2f)
    assertTrue("Food thumbnails must overlap horizontally (thumb1.left=${thumb1Bounds.left} between thumb0.left=${thumb0Bounds.left} and thumb0.right=${thumb0Bounds.right})",
      thumb1Bounds.left > thumb0Bounds.left && thumb1Bounds.left < thumb0Bounds.right)

    val progressBounds = composeTestRule.onNodeWithTag("active_order_progress_bar_#0002", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    assertTrue(
      "QR icon must NOT appear while #0002 is still Cooking",
      composeTestRule.onAllNodesWithTag("show_order_qr_button_#0002", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
    )
    assertTrue("Minimalistic progress bar sits cleanly below thumbnails", progressBounds.top > thumbBounds.bottom)
    assertTrue(composeTestRule.onAllNodesWithTag("track_order_button_#0002", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Track Order", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Delivery to:", substring = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("order_cooking_chapati_loader").fetchSemanticsNodes().isEmpty())

    // Tapping the active card does NOT open Track Order sheet
    composeTestRule.onNodeWithTag("active_order_card_#0002").performClick()
    composeTestRule.waitForIdle()
    assertTrue(composeTestRule.onAllNodesWithTag("active_order_detail_sheet").fetchSemanticsNodes().isEmpty())

    // Switch to Completed tab: shows minimalist card with Order #0004, thumbnails, Order Again CTA, and NO Delivered pill, inline QR, or View Details button
    composeTestRule.onNodeWithTag("tab_completed_orders").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("completed_orders_view").performScrollTo().assertIsDisplayed()
    val completedCardBounds = composeTestRule.onNodeWithTag("recent_order_card_doc_completed_0004")
      .performScrollTo()
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    val maxCompactHeightPx = with(composeTestRule.density) { 112.dp.toPx() }
    assertTrue(
      "Completed order card must be compact vertically (<= 112dp, got ${completedCardBounds.height}px)",
      completedCardBounds.height <= maxCompactHeightPx
    )
    composeTestRule.onNodeWithText("Order #0004", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    val completedThumbBounds = composeTestRule.onNodeWithTag("completed_order_thumbnail_#0004", useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    assertTrue(composeTestRule.onAllNodesWithText("Delivered", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    val reorderBounds = composeTestRule.onNodeWithTag("reorder_button_doc_completed_0004").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
    assertTrue(
      "Thumbnails and Order Again button must align on the same compact horizontal row",
      kotlin.math.abs(completedThumbBounds.center.y - reorderBounds.center.y) < with(composeTestRule.density) { 16.dp.toPx() }
    )
    composeTestRule.onNodeWithText("Order Again", useUnmergedTree = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("show_past_order_qr_button_#0004", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("completed_view_details_button_doc_completed_0004", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithTag("reorder_button_doc_completed_0004").performScrollTo().performClick()
    assertEquals("doc_completed_0004", reorderedId)

    // Switch to Cancelled tab: shows minimalist Order #0003 with "Order declined" + Call/Message/WhatsApp icons and NO rejection reason / red X
    composeTestRule.onNodeWithTag("tab_cancelled_orders").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cancelled_orders_view").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancelled_order_card_#0003").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancelled_order_thumbnail_#0003", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancelled_order_status_#0003", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Order #0003", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Order declined", useUnmergedTree = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("Customer requested cancellation", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Rejected", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithTag("cancelled_order_call_#0003", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancelled_order_message_#0003", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancelled_order_whatsapp_#0003", useUnmergedTree = true).assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("cancelled_view_details_button_#0003", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("show_order_qr_button_#0003").fetchSemanticsNodes().isEmpty())

    // Clicking the cancelled card opens the minimalist pull-up sheet without Accepted/Rejected top-corner pills
    composeTestRule.onNodeWithTag("cancelled_order_card_#0003").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("active_order_detail_sheet").assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("Accepted", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("Rejected", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithTag("active_order_detail_close_button").performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun noConnectionLottie_showsOnOfflinePaymentAndOrders_neverOnProducts() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val noConnJson = context.resources.openRawResource(R.raw.no_connection).bufferedReader().use { it.readText() }
    assertTrue(noConnJson.contains("\"nm\":\" No internet\""))
    assertTrue(noConnJson.contains("\"v\":\"5.7.0\""))

    val sampleCartItem = CartItem(
      id = "chapati",
      menuItemCode = "chapati",
      name = "Chapati",
      description = "Flaky chapati",
      unitPrice = 600,
      quantity = 2,
      imageRes = R.drawable.food_chapati
    )
    val pendingOrder = sampleOrder(
      orderNumber = "#0001",
      status = "PAYMENT_SUBMITTED",
      paymentStatus = "PENDING_VERIFICATION"
    )

    var activeSection by mutableStateOf("products")
    composeTestRule.mainClock.autoAdvance = false

    try {
      com.example.util.NetworkConnectivityObserver.setOnlineForTest(false)
      OrderRepository.setInMemoryOrdersForTest(listOf(pendingOrder))

      composeTestRule.setContent {
        PeterChapatiTheme {
          when (activeSection) {
            "products" -> MenuSection(
              menuItems = emptyList(),
              onAddItem = {},
              errorMessage = "Network unavailable"
            )
            "cart" -> com.example.ui.cart.FilledCartView(
              cartItems = listOf(sampleCartItem),
              onUpdateQuantity = { _, _ -> },
              onClearCart = {},
              onOrderCreated = {},
              onBack = {}
            )
            "orders" -> OrdersScreen(
              activeOrders = listOf(pendingOrder),
              onNavigateTab = {},
              onBack = {}
            )
            "order_qr" -> OrderQrScreen(
              order = pendingOrder.copy(status = "PREPARING", paymentStatus = "VERIFIED"),
              onBack = {},
              tokenFlowProvider = { flowOf(Result.success(null)) }
            )
            "admin_orders" -> AdminDashboardScreen(
              onSignOut = {},
              skipRepositoryInitForTest = true,
              initialTab = com.example.ui.admin.AdminNavTab.ORDERS
            )
            "admin_scanner" -> AdminQrScannerScreen(
              onBack = {},
              initialUiState = AdminScannerUiState.Scanning,
              skipCameraPreviewForTest = true
            )
          }
        }
      }

      // 1. Products (MenuSection) must NOT show the No Connection Lottie animation
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.onNodeWithTag("menu_error_card").assertIsDisplayed()
      assertTrue(
        "No Connection Lottie must NOT appear on products",
        composeTestRule.onAllNodesWithTag("no_connection_lottie", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
      )

      // 2. Cart & Payment modal offline MUST show the No Connection Lottie animation
      activeSection = "cart"
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.onNodeWithTag("cart_offline_banner").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("no_connection_lottie", useUnmergedTree = true).assertIsDisplayed()

      composeTestRule.onNodeWithTag("go_to_checkout_button").performClick()
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.onNodeWithTag("payment_modal_offline_banner").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("no_connection_lottie", useUnmergedTree = true).assertIsDisplayed()
      composeTestRule.onNodeWithTag("checkout_back_button").performClick()
      composeTestRule.mainClock.advanceTimeBy(200L)

      // 3. Customer Orders & Order QR screen offline MUST show No Connection Lottie
      activeSection = "orders"
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.onNodeWithTag("orders_inline_error_banner").assertIsDisplayed()
      composeTestRule.onNodeWithTag("no_connection_lottie", useUnmergedTree = true).assertIsDisplayed()

      activeSection = "order_qr"
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.onNodeWithTag("order_qr_error_card").assertIsDisplayed()
      composeTestRule.onNodeWithTag("no_connection_lottie", useUnmergedTree = true).assertIsDisplayed()

      // 4. Admin confirming order offline MUST show action error banner with No Connection Lottie
      activeSection = "admin_orders"
      composeTestRule.mainClock.advanceTimeBy(400L)
      composeTestRule.onNodeWithTag("admin_orders_inline_error_banner").assertIsDisplayed()
      composeTestRule.onNodeWithTag("pending_inspect_#0001").performScrollTo().performClick()
      composeTestRule.mainClock.advanceTimeBy(200L)
      composeTestRule.onNodeWithTag("accept_button_#0001").performScrollTo().performClick()
      composeTestRule.mainClock.advanceTimeBy(200L)
      composeTestRule.onNodeWithTag("admin_action_error_banner").assertIsDisplayed()
      assertTrue(
        composeTestRule.onAllNodesWithTag("no_connection_lottie", useUnmergedTree = true)
          .fetchSemanticsNodes()
          .isNotEmpty()
      )

      // 5. Admin QR scanner while offline MUST show offline banner with No Connection Lottie
      activeSection = "admin_scanner"
      composeTestRule.mainClock.advanceTimeBy(300L)
      composeTestRule.onNodeWithTag("scanner_offline_banner").assertIsDisplayed()
      composeTestRule.onNodeWithTag("no_connection_lottie", useUnmergedTree = true).assertIsDisplayed()
    } finally {
      com.example.util.NetworkConnectivityObserver.setOnlineForTest(null)
      OrderRepository.clearInMemoryOrdersForTest()
    }
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun ordersScreen_readyBadgeHumsAndOpensContactSheet_withWhatsappAndCall() {
    composeTestRule.mainClock.autoAdvance = false
    val readyOrder = sampleOrder(
      orderNumber = "#RDY-77",
      status = "READY",
      paymentStatus = "VERIFIED"
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        OrdersScreen(
          activeOrders = listOf(readyOrder),
          onNavigateTab = {},
          onBack = {}
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(700L)

    // Humming waves + circular Ready button appear centered
    composeTestRule.onNodeWithTag("active_order_ready_waves", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("active_order_ready_badge", useUnmergedTree = true).assertIsDisplayed()

    // Clicking Ready opens the slide-up kitchen contact sheet with WhatsApp & Normal Call
    composeTestRule.onNodeWithTag("active_order_ready_badge", useUnmergedTree = true).performClick()
    composeTestRule.mainClock.advanceTimeBy(400L)

    composeTestRule.onNodeWithTag("ready_contact_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithText("Order #RDY-77 is Ready", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("ready_contact_whatsapp_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("WhatsApp", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("ready_contact_call_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Normal Call", useUnmergedTree = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("ready_contact_whatsapp_button").performClick()
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.onNodeWithTag("ready_contact_feedback", useUnmergedTree = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("ready_contact_close_button").performClick()
    composeTestRule.mainClock.advanceTimeBy(400L)
    assertTrue(composeTestRule.onAllNodesWithTag("ready_contact_sheet").fetchSemanticsNodes().isEmpty())
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun emptySections_renderLottieAnimationsAndHelpfulGuidance() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val ordersComposition = com.airbnb.lottie.LottieCompositionFactory.fromRawResSync(
      context,
      R.raw.empty_state_orders
    ).value
    val cartComposition = com.airbnb.lottie.LottieCompositionFactory.fromRawResSync(
      context,
      R.raw.empty_state_cart
    ).value
    assertTrue("empty_state_orders Lottie composition must load cleanly", ordersComposition != null)
    assertTrue("empty_state_cart Lottie composition must load cleanly", cartComposition != null)

    OrderRepository.setInMemoryOrdersForTest(emptyList())
    OrderRepository.setInMemoryPastOrdersForTest(emptyList())
    var showCart by mutableStateOf(false)
    composeTestRule.mainClock.autoAdvance = false

    try {
      composeTestRule.setContent {
        PeterChapatiTheme {
          if (!showCart) {
            OrdersScreen(
              activeOrders = emptyList(),
              onNavigateTab = {},
              onBack = {},
              onBrowseMenus = {}
            )
          } else {
            com.example.ui.cart.CartScreen(
              cartItems = emptyList(),
              onUpdateQuantity = { _, _ -> },
              onClearCart = {},
              onBrowseMenus = {},
              onNavigateTab = {},
              onBack = {}
            )
          }
        }
      }

      // Active empty state
      composeTestRule.mainClock.advanceTimeBy(800L)
      composeTestRule.onNodeWithTag("orders_empty_lottie", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithText("No active orders").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("orders_browse_menus_button").performScrollTo().assertIsDisplayed()

      // Completed empty state
      composeTestRule.onNodeWithTag("tab_completed_orders").performScrollTo().performClick()
      composeTestRule.mainClock.advanceTimeBy(800L)
      composeTestRule.onNodeWithTag("completed_empty_lottie", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithText("No completed orders yet").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("completed_browse_menus_button").performScrollTo().assertIsDisplayed()

      // Cancelled empty state
      composeTestRule.onNodeWithTag("tab_cancelled_orders").performScrollTo().performClick()
      composeTestRule.mainClock.advanceTimeBy(800L)
      composeTestRule.onNodeWithTag("cancelled_empty_lottie", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithText("No cancelled orders").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("cancelled_browse_menus_button").performScrollTo().assertIsDisplayed()

      // Empty Cart state
      showCart = true
      composeTestRule.mainClock.advanceTimeBy(900L)
      val titleBounds = composeTestRule.onNodeWithTag("cart_empty_title").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
      val backBounds = composeTestRule.onNodeWithTag("cart_empty_back_button").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
      assertTrue(
        "Expected 'Your Cart' title to be centered rather than next to the left back button",
        titleBounds.center.x > backBounds.right + 100f
      )
      composeTestRule.onNodeWithTag("cart_empty_lottie", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithText("Your cart is empty").performScrollTo().assertIsDisplayed()
      composeTestRule.onNodeWithTag("browse_menus_button").performScrollTo().assertIsDisplayed()
    } finally {
      OrderRepository.clearInMemoryOrdersForTest()
    }
  }
}
