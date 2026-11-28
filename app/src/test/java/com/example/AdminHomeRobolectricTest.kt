package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ApplicationProvider
import com.example.data.OrderRepository
import com.example.data.StorefrontConfigRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.FirestoreUserProfile
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.model.PastOrder
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.admin.AdminHomeAnalytics
import com.example.ui.admin.FinanceChartRange
import com.example.ui.admin.RegisteredCustomerRowCard
import com.example.ui.admin.RegisteredCustomerSummary
import com.example.ui.theme.PeterChapatiTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
class AdminHomeRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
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
    com.example.data.MenuRepository.resetForTest()
    StorefrontConfigRepository.resetForTest()
    UserSessionManager.clearSession(context)
    UserSessionManager.clearDismissedAnnouncementId(context)
    UserSessionManager.setProfitMarginPercentPref(context, 40)
  }

  @Test
  fun analytics_aggregatesRealDailyIncomeAndProfit_andExcludesRejectedOrUnverifiedOrders() {
    val dayMs = 24L * 60L * 60L * 1000L
    val fixedNow = 1_760_000_000_000L // Deterministic timestamp

    val activeOrders = listOf(
      ActiveOrder(
        orderId = "ord_today_verified",
        orderNumber = "ORD-101",
        refNumber = "ORD-101",
        orderedTime = "10:00 AM",
        status = "PREPARING",
        paymentStatus = "VERIFIED",
        items = listOf(CartItem("chapati", "chapati", "Chapati", "", 1000, 10, R.drawable.food_chapati)),
        itemsSubtotal = 10_000,
        totalSpent = 10_000,
        createdAtMillis = fixedNow
      ),
      ActiveOrder(
        orderId = "ord_today_rejected",
        orderNumber = "ORD-102",
        refNumber = "ORD-102",
        orderedTime = "10:15 AM",
        status = "REJECTED",
        paymentStatus = "REJECTED",
        items = emptyList(),
        totalSpent = 50_000,
        createdAtMillis = fixedNow
      ),
      ActiveOrder(
        orderId = "ord_today_unverified",
        orderNumber = "ORD-103",
        refNumber = "ORD-103",
        orderedTime = "10:30 AM",
        status = "PAYMENT_SUBMITTED",
        paymentStatus = "PENDING_VERIFICATION",
        items = emptyList(),
        totalSpent = 30_000,
        createdAtMillis = fixedNow
      )
    )

    val pastOrders = listOf(
      PastOrder(
        id = "ord_yesterday_1",
        orderNumber = "ORD-099",
        status = "Delivered",
        isDelivered = true,
        timeText = "4:00 PM",
        priceTzs = "TZS 20,000",
        dateCompletedMillis = fixedNow - dayMs,
        totalAmountTzs = 20_000
      ),
      PastOrder(
        id = "ord_3days_ago",
        orderNumber = "ORD-095",
        status = "Delivered",
        isDelivered = true,
        timeText = "1:00 PM",
        priceTzs = "TZS 15,000",
        dateCompletedMillis = fixedNow - (3 * dayMs),
        totalAmountTzs = 15_000
      )
    )

    val summary = AdminHomeAnalytics.buildSummary(
      activeOrders = activeOrders,
      pastOrders = pastOrders,
      range = FinanceChartRange.SEVEN_DAYS,
      profitMarginPercent = 40,
      nowMillis = fixedNow,
      timeZone = TimeZone.getTimeZone("UTC")
    )

    assertEquals(7, summary.dailyPoints.size)
    assertEquals(10_000L, summary.todayIncomeTzs)
    assertEquals(4_000L, summary.todayProfitTzs)
    assertEquals(1, summary.todayOrderCount)
    assertEquals(45_000L, summary.periodIncomeTzs)
    assertEquals(18_000L, summary.periodProfitTzs)
    assertEquals(3, summary.periodOrderCount)
    assertEquals(2, summary.pendingReviewCount)
    assertEquals(-50, summary.incomeDeltaVsYesterdayPercent)
    assertTrue(summary.dailyPoints.last().isToday)
  }

  @Test
  fun adminDashboard_defaultsToHomepageWithEarningsPendingAndCompleted_withoutGraph() {
    val now = System.currentTimeMillis()
    val yesterday = now - 24L * 60L * 60L * 1000L

    OrderRepository.setInMemoryOrdersForTest(
      listOf(
        ActiveOrder(
          orderId = "ord_home_ready_1",
          orderNumber = "ORD-H1",
          refNumber = "ORD-H1",
          orderedTime = "09:30 AM",
          status = "READY",
          paymentStatus = "VERIFIED",
          items = listOf(CartItem("chapati", "chapati", "Chapati", "", 5000, 2, R.drawable.food_chapati)),
          itemsSubtotal = 10_000,
          totalSpent = 10_000,
          createdAtMillis = now
        ),
        ActiveOrder(
          orderId = "ord_home_pending_1",
          orderNumber = "ORD-P1",
          refNumber = "ORD-P1",
          orderedTime = "10:00 AM",
          status = "PAYMENT_SUBMITTED",
          paymentStatus = "PENDING_VERIFICATION",
          senderName = "Asha Customer",
          items = listOf(CartItem("chapati", "chapati", "Chapati", "", 600, 3, R.drawable.food_chapati)),
          itemsSubtotal = 1800,
          totalSpent = 1800,
          createdAtMillis = now
        ),
        ActiveOrder(
          orderId = "ord_home_pending_2",
          orderNumber = "ORD-P2",
          refNumber = "ORD-P2",
          orderedTime = "10:15 AM",
          status = "PREPARING",
          paymentStatus = "VERIFIED",
          senderName = "Musa Buyer",
          items = listOf(CartItem("chapati", "chapati", "Chapati", "", 600, 5, R.drawable.food_chapati)),
          itemsSubtotal = 3000,
          totalSpent = 3000,
          createdAtMillis = now
        )
      )
    )
    OrderRepository.setInMemoryPastOrdersForTest(
      listOf(
        PastOrder(
          id = "ord_home_2",
          orderNumber = "ORD-H2",
          status = "Completed",
          isDelivered = true,
          timeText = "03:00 PM",
          priceTzs = "TZS 15,000",
          dateCompletedMillis = yesterday,
          totalAmountTzs = 15_000
        )
      )
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminDashboardScreen(
          onSignOut = {},
          skipRepositoryInitForTest = true
        )
      }
    }
    composeTestRule.waitForIdle()

    // Homepage is selected by default with Earnings today card (today's verified orders = 10,000 + 3,000 = 13,000)
    composeTestRule.onNodeWithTag("admin_home_section_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_today_finance_hero_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Earnings today").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_today_income_value").assertIsDisplayed().assertTextEquals("TZS 13,000")

    // Today's Earnings, Margin, Profit Gained, and Graph must be removed
    assertEquals(0, composeTestRule.onAllNodesWithText("Today's Earnings").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Profit Gained").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Margin", substring = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_today_profit_value").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_edit_margin_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_income_profit_chart_card").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_income_profit_canvas").fetchSemanticsNodes().size)

    // Pending Orders card below Earnings today displays count ("Pending 2")
    composeTestRule.onNodeWithTag("admin_home_pending_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_home_pending_count", useUnmergedTree = true).assertIsDisplayed().assertTextEquals("Pending 2")
    composeTestRule.onNodeWithText("ORD-P1 · Asha Customer", useUnmergedTree = true).assertIsDisplayed()

    // Completed card below Pending Orders displays count ("Completed 1") and completed order
    composeTestRule.onNodeWithTag("admin_home_completed_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_home_completed_count").assertIsDisplayed().assertTextEquals("Completed 1")
    composeTestRule.onNodeWithText("ORD-H2").assertIsDisplayed()

    // Clicking Pending Orders card navigates directly to Orders pipeline tab
    composeTestRule.onNodeWithTag("admin_home_pending_card").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_orders_pipeline_bar").assertIsDisplayed()

    // Settings tab shows the structured list of settings without any profile card below Settings
    composeTestRule.onNodeWithTag("admin_nav_settings").performClick()
    composeTestRule.waitForIdle()
    assertTrue(composeTestRule.onAllNodesWithText("Settings").fetchSemanticsNodes().isNotEmpty())
    composeTestRule.onNodeWithTag("admin_settings_item_products").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_settings_item_delivery").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_settings_item_banners").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_settings_item_notifications").performScrollTo().assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_settings_user_avatar", useUnmergedTree = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Admin Account").fetchSemanticsNodes().size)

    composeTestRule.onNodeWithTag("admin_settings_item_delivery").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_delivery_pricing_card").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun adminDashboard_homepageEmptyOrders_showsZeroEarningsPendingAndCompletedWithoutMockData() {
    OrderRepository.setInMemoryOrdersForTest(emptyList())
    OrderRepository.setInMemoryPastOrdersForTest(emptyList())

    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminDashboardScreen(
          onSignOut = {},
          skipRepositoryInitForTest = true
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_header_username").assertTextEquals("Admin")
    assertEquals(0, composeTestRule.onAllNodesWithText("LazaroMandele", substring = true).fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("admin_home_section_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_today_income_value").assertTextEquals("TZS 0")
    composeTestRule.onNodeWithTag("admin_home_pending_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_home_pending_count", useUnmergedTree = true).assertTextEquals("Pending 0")
    composeTestRule.onNodeWithTag("admin_home_pending_empty", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_home_completed_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_home_completed_count").assertTextEquals("Completed 0")
    composeTestRule.onNodeWithTag("admin_home_completed_empty").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_income_profit_chart_card").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Guest", substring = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("No phone", substring = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("CID-1001", substring = true).fetchSemanticsNodes().size)
  }

  @Test
  fun adminDashboard_ordersWithoutOptionalContactFields_doNotRenderFakePlaceholders() {
    OrderRepository.setInMemoryOrdersForTest(
      listOf(
        ActiveOrder(
          orderId = "",
          orderNumber = "ORD-REAL-9",
          refNumber = "ORD-REAL-9",
          orderedTime = "12:00 PM",
          status = "PAYMENT_SUBMITTED",
          paymentStatus = "PENDING_VERIFICATION",
          senderName = null,
          senderPhone = null,
          paymentProvider = null,
          items = listOf(CartItem("chapati", "chapati", "Chapati", "", 600, 1, R.drawable.food_chapati)),
          itemsSubtotal = 600,
          totalSpent = 600
        )
      )
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminDashboardScreen(
          onSignOut = {},
          skipRepositoryInitForTest = true
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_nav_orders").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("pending_card_ORD-REAL-9").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("Guest", substring = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("No phone", substring = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("CID-1001", substring = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Mobile Money", substring = true).fetchSemanticsNodes().size)
  }

  @Test
  fun registeredCustomerRowCard_showsInitialsWhenNoGooglePhoto_andNameAndOrderCountOnly() {
    val summary = RegisteredCustomerSummary(
      profile = FirestoreUserProfile(
        id = "cust_doc_1",
        uid = "cust_uid_1",
        email = "lazaro@chapati.tz",
        fullName = "Lazaro Benitho",
        phone = "+255712345678",
        role = "CUSTOMER",
        photoUrl = null
      ),
      totalOrders = 7
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        RegisteredCustomerRowCard(summary = summary)
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("customer_row_cust_uid_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_user_icon_cust_uid_1").assertIsDisplayed()
    composeTestRule.onNodeWithText("LB", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("Lazaro Benitho").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_order_count_cust_uid_1").assertIsDisplayed()
    composeTestRule.onNodeWithText("7").assertIsDisplayed()
    composeTestRule.onNodeWithText("orders").assertIsDisplayed()

    // Phone, email, and joined text must NOT be rendered
    assertEquals(0, composeTestRule.onAllNodesWithText("+255712345678").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("lazaro@chapati.tz").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Joined", substring = true).fetchSemanticsNodes().size)
  }

  @Test
  fun registeredCustomerRowCard_bindsGoogleProfilePhotoWhenAvailable() {
    val summary = RegisteredCustomerSummary(
      profile = FirestoreUserProfile(
        id = "cust_doc_2",
        uid = "cust_uid_2",
        email = "amina@gmail.com",
        fullName = "Amina Juma",
        phone = "+255700112233",
        role = "CUSTOMER",
        photoUrl = "https://lh3.googleusercontent.com/a/example-amina-avatar"
      ),
      totalOrders = 4
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        RegisteredCustomerRowCard(summary = summary)
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("customer_row_cust_uid_2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_user_icon_cust_uid_2").assertIsDisplayed()
    composeTestRule.onNode(androidx.compose.ui.test.hasContentDescription("Amina Juma user icon"), useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithText("Amina Juma").assertIsDisplayed()
    composeTestRule.onNodeWithText("4").assertIsDisplayed()
    composeTestRule.onNodeWithText("orders").assertIsDisplayed()
  }

  @Test
  fun adminHomeCompletedCard_showsOnlyFiveRecentOrdersWithOrderNumberAndPrice_andExpandsOnShowMore() {
    val baseNow = System.currentTimeMillis()
    val completedList = (1..7).map { idx ->
      PastOrder(
        id = "past_$idx",
        orderNumber = "ORD-C0$idx",
        status = "Completed",
        isDelivered = true,
        timeText = "0$idx:00 PM",
        priceTzs = "TZS ${idx * 1000}",
        itemsSummary = "Chapati x$idx",
        dateCompletedMillis = baseNow - (idx * 60_000L),
        totalAmountTzs = idx * 1000
      )
    }
    OrderRepository.setInMemoryOrdersForTest(emptyList())
    OrderRepository.setInMemoryPastOrdersForTest(completedList)

    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminDashboardScreen(
          onSignOut = {},
          skipRepositoryInitForTest = true
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_home_completed_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_home_completed_count").assertTextEquals("Completed 7")

    // First 5 most recent orders shown with order number and price only (no item summary or time text)
    (1..5).forEach { idx ->
      composeTestRule.onNodeWithText("ORD-C0$idx").assertIsDisplayed()
    }
    assertEquals(0, composeTestRule.onAllNodesWithText("ORD-C06").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("ORD-C07").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Chapati x1", substring = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("01:00 PM", substring = true).fetchSemanticsNodes().size)

    // Bottom "Show more" reveals the remaining completed orders
    composeTestRule.onNodeWithTag("admin_home_completed_show_more").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Show more").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_home_completed_show_more").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("ORD-C06").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("ORD-C07").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_home_completed_show_more").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Show less").assertIsDisplayed()
  }

  @Test
  fun adminDashboard_pullToRefreshNearTop_refreshesWithoutLosingOrdersAcrossTabs() {
    val now = System.currentTimeMillis()
    OrderRepository.setInMemoryOrdersForTest(
      listOf(
        ActiveOrder(
          orderId = "ord_ptr_1",
          orderNumber = "ORD-PTR-1",
          refNumber = "ORD-PTR-1",
          orderedTime = "11:00 AM",
          status = "PAYMENT_SUBMITTED",
          paymentStatus = "PENDING_VERIFICATION",
          senderName = "Test Buyer",
          items = listOf(CartItem("chapati", "chapati", "Chapati", "", 600, 2, R.drawable.food_chapati)),
          itemsSubtotal = 1200,
          totalSpent = 1200,
          createdAtMillis = now
        )
      )
    )
    OrderRepository.setInMemoryPastOrdersForTest(emptyList())

    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminDashboardScreen(
          onSignOut = {},
          skipRepositoryInitForTest = true
        )
      }
    }
    composeTestRule.waitForIdle()

    // Home tab pull-to-refresh from near top
    composeTestRule.onNodeWithTag("admin_pull_to_refresh").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_pull_to_refresh").performTouchInput {
      swipeDown(startY = top + 40f, endY = top + 360f)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_home_section_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_home_pending_count", useUnmergedTree = true).assertTextEquals("Pending 1")

    // Orders tab pull-to-refresh preserves live pending order
    composeTestRule.onNodeWithTag("admin_nav_orders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_pull_to_refresh").performTouchInput {
      swipeDown(startY = top + 40f, endY = top + 360f)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("pending_card_ORD-PTR-1").assertIsDisplayed()

    // Customers & Settings tabs pull-to-refresh cleanly
    composeTestRule.onNodeWithTag("admin_nav_customers").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_pull_to_refresh").performTouchInput {
      swipeDown(startY = top + 40f, endY = top + 360f)
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_pull_to_refresh").performTouchInput {
      swipeDown(startY = top + 40f, endY = top + 360f)
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_settings_item_delivery").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun adminSettingsTab_savingDeliveryFee_persistsAndShowsConfirmation() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    OrderRepository.setFixedDeliveryFee(context, 0)

    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminDashboardScreen(
          onSignOut = {},
          skipRepositoryInitForTest = true
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_settings_item_delivery").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("custom_delivery_fee_input").performScrollTo().performTextReplacement("2500")
    composeTestRule.onNodeWithTag("save_delivery_fee_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(2500, OrderRepository.getFixedDeliveryFee(context))
    composeTestRule.onNodeWithTag("delivery_fee_saved_confirmation").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Delivery fee saved").assertIsDisplayed()
  }

  @Test
  fun adminBannerSettings_editsAndPublishesBannerSyncedToCustomerHome() {
    var showCustomerHome by mutableStateOf(false)

    composeTestRule.setContent {
      PeterChapatiTheme {
        if (!showCustomerHome) {
          AdminDashboardScreen(
            onSignOut = {},
            skipRepositoryInitForTest = true
          )
        } else {
          com.example.ui.home.HomeScreen(onSelectCategory = {})
        }
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_settings_item_banners").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_banner_settings_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_add_banner_frame").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_banner_editor_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_banner_title_input").performTextInput("Weekend Chapati Combo")
    composeTestRule.onNodeWithTag("admin_banner_subtitle_input").performTextInput("Hot chapati with yellow beans delivered fast")
    composeTestRule.onNodeWithTag("admin_banner_target_beans").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("admin_save_banner_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Weekend Chapati Combo").performScrollTo().assertIsDisplayed()
    assertTrue(
      StorefrontConfigRepository.promoBannersFlow.value.any {
        it.title == "Weekend Chapati Combo" && it.targetItemId == "beans"
      }
    )

    showCustomerHome = true
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("promo_banner_fixed_container").assertIsDisplayed()
  }

  @Test
  fun adminNotificationSettings_postsCustomerPopupThatCanBeCancelledAndProceeded() {
    var showCustomerApp by mutableStateOf(false)

    composeTestRule.setContent {
      PeterChapatiTheme {
        if (!showCustomerApp) {
          AdminDashboardScreen(
            onSignOut = {},
            skipRepositoryInitForTest = true
          )
        } else {
          MainAppNavHost(
            initialFlowState = AppFlowState.MAIN,
            isSignedInProvider = { true },
            isAuthorizedAdminProvider = { false },
            onboardingCompletedProvider = { true },
            observeFirebaseAuth = false
          )
        }
      }
    }
    composeTestRule.waitForIdle()

    // Admin navigates to Settings -> Notification Settings and posts a pop-up notification
    composeTestRule.onNodeWithTag("admin_nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_settings_item_notifications").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_notification_title_input").performScrollTo().performTextInput("Hot Batch Ready!")
    composeTestRule.onNodeWithTag("admin_notification_message_input").performScrollTo().performTextInput("Fresh chapati is out of the pan now.")
    composeTestRule.onNodeWithTag("admin_post_notification_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_notification_posted_confirmation").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_active_announcement_card").performScrollTo().assertIsDisplayed()
    // Admin view itself must NOT display the customer pop-up overlay
    assertEquals(0, composeTestRule.onAllNodesWithTag("customer_announcement_popup_dialog").fetchSemanticsNodes().size)

    // Switch to Customer App: pop-up appears centered right in front of the app
    showCustomerApp = true
    composeTestRule.waitForIdle()
    val backdropBounds = composeTestRule.onNodeWithTag("customer_announcement_popup_backdrop")
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    val popupBounds = composeTestRule.onNodeWithTag("customer_announcement_popup_dialog")
      .assertIsDisplayed()
      .fetchSemanticsNode().boundsInRoot
    val verticalDelta = kotlin.math.abs(popupBounds.center.y - backdropBounds.center.y)
    assertTrue(
      "Popup dialog must be centered vertically (delta=$verticalDelta, popup=$popupBounds, backdrop=$backdropBounds)",
      verticalDelta < 40f
    )
    composeTestRule.onNodeWithTag("customer_popup_title").assertTextEquals("Hot Batch Ready!")
    composeTestRule.onNodeWithTag("customer_popup_message").assertTextEquals("Fresh chapati is out of the pan now.")

    // User cancels the pop-up and proceeds seamlessly with the customer home screen
    composeTestRule.onNodeWithTag("customer_popup_cancel_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("customer_announcement_popup_dialog").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("home_screen_root").assertIsDisplayed()
  }
}
