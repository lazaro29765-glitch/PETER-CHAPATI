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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.core.app.ApplicationProvider
import com.example.data.MobilePaymentNetwork
import com.example.data.StorefrontConfigRepository
import com.example.data.UserSessionManager
import com.example.ui.account.AccountScreen
import com.example.ui.home.HomeScreen
import com.example.ui.theme.PeterChapatiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
    UserSessionManager.clearSession(context)
    StorefrontConfigRepository.resetForTest()
    com.example.data.MenuRepository.resetForTest()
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

    // 1. "Delivering to" is removed; current location appears cleanly below name
    assertEquals(0, composeTestRule.onAllNodesWithText("Delivering to").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("location_selector_row").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_current_location_text", useUnmergedTree = true)
      .assertIsDisplayed()
      .assertTextEquals("Mikocheni B, Dar es Salaam")

    // 2. Banner starts on first banner and responds immediately to swipe left and swipe right
    val banners = StorefrontConfigRepository.promoBannersFlow.value
    assertTrue("Expected at least 2 promo banners", banners.size >= 2)
    val firstBannerTag = "promo_banner_${banners[0].id}"
    val secondBannerTag = "promo_banner_${banners[1].id}"

    composeTestRule.onNodeWithTag(firstBannerTag).assertIsDisplayed()

    composeTestRule.onNodeWithTag("promo_banner_pager").performTouchInput { swipeLeft() }
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag(secondBannerTag).assertIsDisplayed()

    composeTestRule.onNodeWithTag("promo_banner_pager").performTouchInput { swipeRight() }
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag(firstBannerTag).assertIsDisplayed()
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

    // Privacy opens full page (not dialog) and navigates back
    composeTestRule.onNodeWithTag("settings_privacy").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("privacy_page_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_subpage_back_button").performClick()
    composeTestRule.waitForIdle()

    // Login & Security opens full page and navigates back
    composeTestRule.onNodeWithTag("settings_security").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("security_page_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_subpage_back_button").performClick()
    composeTestRule.waitForIdle()

    // Edit Profile opens full page and navigates back
    composeTestRule.onNodeWithTag("edit_profile_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("edit_profile_page_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_subpage_back_button").performClick()
    composeTestRule.waitForIdle()

    // Help & Support opens full page and navigates back
    composeTestRule.onNodeWithTag("settings_help_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("help_support_page_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_subpage_back_button").performClick()
    composeTestRule.waitForIdle()

    // Saved Mobile Payment opens full page supporting all 4 networks and multiple numbers
    composeTestRule.onNodeWithTag("settings_saved_payment").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("saved_payments_page_root").assertIsDisplayed()

    composeTestRule.onNodeWithTag("network_option_mixx_by_yas").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("network_option_halopesa").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("network_option_mpesa").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("network_option_airtel_money").performScrollTo().assertIsDisplayed()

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
  }
}
