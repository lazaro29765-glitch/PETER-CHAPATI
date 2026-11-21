package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.OrderRepository
import com.example.data.UserSessionManager
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.model.PastOrder
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.admin.AdminHomeAnalytics
import com.example.ui.admin.FinanceChartRange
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
    UserSessionManager.clearSession(context)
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
  fun adminDashboard_defaultsToHomepageWithIncomeAndProfitChart_andUpdatesMarginLive() {
    val now = System.currentTimeMillis()
    val yesterday = now - 24L * 60L * 60L * 1000L

    OrderRepository.setInMemoryOrdersForTest(
      listOf(
        ActiveOrder(
          orderId = "ord_home_1",
          orderNumber = "ORD-H1",
          refNumber = "ORD-H1",
          orderedTime = "09:30 AM",
          status = "READY",
          paymentStatus = "VERIFIED",
          items = listOf(CartItem("chapati", "chapati", "Chapati", "", 5000, 2, R.drawable.food_chapati)),
          itemsSubtotal = 10_000,
          totalSpent = 10_000,
          createdAtMillis = now
        )
      )
    )
    OrderRepository.setInMemoryPastOrdersForTest(
      listOf(
        PastOrder(
          id = "ord_home_2",
          orderNumber = "ORD-H2",
          status = "Delivered",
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

    // Homepage is selected by default
    composeTestRule.onNodeWithTag("admin_home_section_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_today_finance_hero_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_today_income_value").assertIsDisplayed().assertTextEquals("TZS 10,000")
    composeTestRule.onNodeWithTag("admin_today_profit_value").assertIsDisplayed().assertTextEquals("TZS 4,000")

    // Chart card + canvas + range chips render cleanly
    composeTestRule.onNodeWithTag("admin_income_profit_chart_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_income_profit_canvas").assertIsDisplayed()
    composeTestRule.onNodeWithTag("chart_range_14d").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("14-Day Income").assertIsDisplayed()
    composeTestRule.onNodeWithText("14-Day Profit").assertIsDisplayed()

    // Edit Profit Margin % -> updates today's profit gained live from 40% (4,000) to 50% (5,000)
    composeTestRule.onNodeWithTag("admin_edit_margin_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_profit_margin_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_profit_margin_input").performTextReplacement("50")
    composeTestRule.onNodeWithTag("admin_profit_margin_save_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_today_profit_value").assertTextEquals("TZS 5,000")
    assertTrue(composeTestRule.onAllNodesWithText("TZS 5,000").fetchSemanticsNodes().isNotEmpty())
    composeTestRule.onNodeWithText("Margin 50%").assertIsDisplayed()
  }

  @Test
  fun adminDashboard_homepageEmptyOrders_showsZeroValuesAndHonestEmptyChartNotice() {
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

    composeTestRule.onNodeWithTag("admin_home_section_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_income_profit_chart_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("chart_empty_notice").performScrollTo().assertIsDisplayed()
  }
}
