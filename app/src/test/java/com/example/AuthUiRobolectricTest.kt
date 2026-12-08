package com.example

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuthRepository
import com.example.data.FirebaseAuthResult
import com.example.data.GoogleAuthHelper
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.SessionRestoreResult
import com.example.data.UserSessionManager
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.ui.account.AccountScreen
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.SignUpScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.MenuItem
import com.example.ui.home.NavigationTab
import com.example.ui.home.NotificationsScreen
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.theme.PeterChapatiTheme
import com.example.util.NotificationHelper
import kotlinx.coroutines.CompletableDeferred
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthUiRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Before
  fun setUpFirebaseForUiTests() {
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
    FirebaseAuth.getInstance().signOut()
    OrderRepository.clearInMemoryOrdersForTest()
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    UserSessionManager.clearSession(context)
    UserSessionManager.setOnboardingCompleted(context, false)
  }

  @Test
  fun authRepository_passwordStrengthAndEmailValidation() {
    assertTrue(AuthRepository.isValidEmail("customer@chapati.tz"))
    assertFalse(AuthRepository.isValidEmail("not-an-email"))
    assertFalse(AuthRepository.isValidEmail(""))

    assertNotNull(AuthRepository.validatePasswordStrength("short1"))
    assertNotNull(AuthRepository.validatePasswordStrength("onlyletters"))
    assertNotNull(AuthRepository.validatePasswordStrength("12345678"))
    assertNull(AuthRepository.validatePasswordStrength("Chapati2026"))
  }

  @Test
  fun loginScreen_googleSignInCancelled_resetsLoadingAndStaysOnLoginWithoutError() {
    var authSuccessCalled = false
    composeTestRule.setContent {
      PeterChapatiTheme {
        LoginScreen(
          onNavigateToSignUp = {},
          onNavigateToForgotPassword = {},
          onAuthSuccess = { _, _, _, _ -> authSuccessCalled = true },
          onBack = {},
          googleSignInAction = { GoogleAuthHelper.GoogleAuthResult.Cancelled }
        )
      }
    }

    composeTestRule.onNodeWithTag("google_auth_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertFalse(authSuccessCalled)
    composeTestRule.onNodeWithTag("login_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithText("Sign in with Google").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun loginScreen_googleSignInFailure_displaysClearErrorMessage() {
    var authSuccessCalled = false
    composeTestRule.setContent {
      PeterChapatiTheme {
        LoginScreen(
          onNavigateToSignUp = {},
          onNavigateToForgotPassword = {},
          onAuthSuccess = { _, _, _, _ -> authSuccessCalled = true },
          onBack = {},
          googleSignInAction = {
            GoogleAuthHelper.GoogleAuthResult.Error("Google authentication failed: No credentials available")
          }
        )
      }
    }

    composeTestRule.onNodeWithTag("google_auth_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertFalse(authSuccessCalled)
    composeTestRule.onNodeWithText("Google authentication failed: No credentials available")
      .performScrollTo()
      .assertIsDisplayed()
  }

  @Test
  fun signUpScreen_validatesWeakAndMismatchedPasswords_andHandlesGoogleCancellation() {
    var authSuccessCalled = false
    composeTestRule.setContent {
      PeterChapatiTheme {
        SignUpScreen(
          onNavigateToLogin = {},
          onAuthSuccess = { _, _, _, _ -> authSuccessCalled = true },
          onBack = {},
          googleSignInAction = { GoogleAuthHelper.GoogleAuthResult.Cancelled }
        )
      }
    }

    composeTestRule.onNodeWithTag("signup_fullname_input").performTextInput("Peter Mushi")
    composeTestRule.onNodeWithTag("signup_email_input").performTextInput("peter@chapati.tz")
    composeTestRule.onNodeWithTag("signup_password_input").performTextInput("weak")
    composeTestRule.onNodeWithTag("signup_confirm_password_input").performTextInput("different")
    composeTestRule.onNodeWithTag("signup_submit_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Password must be at least 8 characters long.").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Passwords do not match").performScrollTo().assertIsDisplayed()
    assertFalse(authSuccessCalled)

    composeTestRule.onNodeWithTag("google_auth_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Sign up with Google").performScrollTo().assertIsDisplayed()
    assertFalse(authSuccessCalled)
    assertEquals(false, authSuccessCalled)
  }

  @Test
  fun homeScreen_hasNoAdminPortalSwitcherRendered() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        HomeScreen(
          selectedNavTab = NavigationTab.HOME,
          onNavigateTab = {},
          onAddItemToCart = {},
          onSelectCategory = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_shortcut_header_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("ADMIN").fetchSemanticsNodes().size)
  }

  @Test
  fun loginScreen_hidesBackAndGuestBypassByDefault() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        LoginScreen(
          onNavigateToSignUp = {},
          onNavigateToForgotPassword = {},
          onAuthSuccess = { _, _, _, _ -> }
        )
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithText("Browse as Guest").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("login_back_button").fetchSemanticsNodes().size)
  }

  @Test
  fun signUpScreen_hidesGuestBypassByDefault() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        SignUpScreen(
          onNavigateToLogin = {},
          onAuthSuccess = { _, _, _, _ -> },
          onBack = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithText("Browse as Guest").fetchSemanticsNodes().size)
  }

  @Test
  fun adminDashboardScreen_rendersNormalStaffSettingsWithoutPermissionsAndWithCustomerSwitch() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminDashboardScreen(onSignOut = {})
      }
    }
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_switch_to_customer_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Customer App").fetchSemanticsNodes().size)

    composeTestRule.onNodeWithText("Settings").performClick()
    composeTestRule.waitForIdle()
    // Staff Settings uses a normal Settings screen without permission wording, inline switch buttons, or developer-only controls
    assertEquals(0, composeTestRule.onAllNodesWithText("Staff Permissions", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("permission", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("store operations access", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("staff_switch_to_customer_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Switch to Customer Mode").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("staff_account_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("staff_settings_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Green verified badge")
    composeTestRule.onNodeWithTag("settings_mode_switch_icon").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_switcher_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mode_option_staff").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mode_option_customer").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("mode_option_developer").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("mode_switcher_close_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("mode_switcher_overlay").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_settings_item_products").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_settings_item_banners").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_settings_item_delivery").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_settings_item_notifications").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("developer_settings_item_roles").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("admin_sign_out_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun mainAppNavHost_customerAlwaysRemainsCustomer_whileStaffCanSwitchToCustomerModeAndBack() {
    // 1. Regular Customer never sees any role-switch icon in Settings
    var showCustomerOnly by mutableStateOf(true)
    composeTestRule.setContent {
      PeterChapatiTheme {
        if (showCustomerOnly) {
          MainAppNavHost(
            initialFlowState = AppFlowState.MAIN,
            isSignedInProvider = { true },
            userRoleProvider = { UserSessionManager.ROLE_CUSTOMER },
            observeFirebaseAuth = false
          )
        } else {
          MainAppNavHost(
            initialFlowState = AppFlowState.STAFF,
            isSignedInProvider = { true },
            userRoleProvider = { UserSessionManager.ROLE_STAFF },
            observeFirebaseAuth = false
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Blue verified badge")
    composeTestRule.onNodeWithTag("nav_account").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("settings_mode_switch_icon").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("customer_switch_back_role_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Switch to Staff Mode").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Switch to Developer Mode").fetchSemanticsNodes().size)

    // 2. Staff user opens blurred mode switcher via revolving icon after username, switches to Customer Mode, then back to Staff Mode
    showCustomerOnly = false
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_dashboard_root").assertIsDisplayed()
    composeTestRule.onNodeWithText("Settings").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("staff_switch_to_developer_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("staff_switch_to_customer_button").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("settings_mode_switch_icon").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_switcher_overlay").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("mode_option_developer").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("mode_option_customer").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("home_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Green verified badge")
    composeTestRule.onNodeWithTag("nav_account").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("customer_switch_back_role_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("customer_switch_to_staff_button").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("settings_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Green verified badge")
    composeTestRule.onNodeWithTag("settings_mode_switch_icon").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_switcher_overlay").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("mode_option_developer").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("mode_option_staff").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_dashboard_root").assertIsDisplayed()
  }

  @Test
  fun mainAppNavHost_developerCanSwitchToCustomerModeToOrderFood_andSwitchBack() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.DEVELOPER,
          isSignedInProvider = { true },
          userRoleProvider = { UserSessionManager.ROLE_DEVELOPER },
          observeFirebaseAuth = false
        )
      }
    }
    composeTestRule.waitForIdle()

    // Developer -> Customer Mode -> back to Developer Mode, keeping Gold verified tick throughout
    composeTestRule.onNodeWithTag("developer_dashboard_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("developer_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Gold verified badge")
    composeTestRule.onNodeWithTag("developer_nav_settings").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithTag("developer_switch_to_staff_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("developer_switch_to_customer_button").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithTag("developer_settings_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Gold verified badge")
    composeTestRule.onNodeWithTag("settings_mode_switch_icon").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_switcher_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mode_option_developer").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mode_option_staff").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mode_option_customer").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("home_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Gold verified badge")
    composeTestRule.onNodeWithTag("nav_account").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Gold verified badge")
    composeTestRule.onNodeWithTag("settings_mode_switch_icon").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_switcher_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mode_option_developer").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("developer_dashboard_root").assertIsDisplayed()
  }

  @Test
  fun mainAppNavHost_developerCanSwitchBetweenAllThreeModes_developerStaffAndCustomer() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.DEVELOPER,
          isSignedInProvider = { true },
          userRoleProvider = { UserSessionManager.ROLE_DEVELOPER },
          observeFirebaseAuth = false
        )
      }
    }
    composeTestRule.waitForIdle()

    // 1. Developer -> Staff Mode via blurred mode switcher
    composeTestRule.onNodeWithTag("developer_dashboard_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("developer_nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_mode_switch_icon").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_option_staff").performClick()
    composeTestRule.waitForIdle()

    // 2. Inside Staff Mode, Developer's verified badge remains GOLD in both header and settings
    composeTestRule.onNodeWithTag("admin_dashboard_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Gold verified badge")
    composeTestRule.onNodeWithTag("admin_nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("staff_settings_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Gold verified badge")
    composeTestRule.onNodeWithTag("settings_mode_switch_icon").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_option_developer").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mode_option_customer").performClick()
    composeTestRule.waitForIdle()

    // 3. Inside Customer Mode, Developer keeps GOLD badge on Home & Account and can switch directly to Staff Mode
    composeTestRule.onNodeWithTag("home_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Gold verified badge")
    composeTestRule.onNodeWithTag("nav_account").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Gold verified badge")
    composeTestRule.onNodeWithTag("settings_mode_switch_icon").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_option_staff").performClick()
    composeTestRule.waitForIdle()

    // 4. Back in Staff Mode (still GOLD badge) -> switch back to Developer Mode
    composeTestRule.onNodeWithTag("admin_dashboard_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_verified_badge", useUnmergedTree = true)
      .assertContentDescriptionEquals("Gold verified badge")
    composeTestRule.onNodeWithTag("admin_nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_mode_switch_icon").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mode_option_developer").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("developer_dashboard_root").assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w360dp-h740dp-xxhdpi")
  fun signUpScreen_fitsAllControlsOnOnePage_withProperCreateAccountSpacingAndSingleLineTerms() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        SignUpScreen(
          onNavigateToLogin = {},
          onAuthSuccess = { _, _, _, _ -> },
          onBack = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    // Exact 2-word spacing for Create Account header and CTA button
    assertEquals(2, composeTestRule.onAllNodesWithText("Create Account").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("CreateAccount").fetchSemanticsNodes().size)

    // All key controls fit on one compact phone screen without calling performScrollTo()
    val backNode = composeTestRule.onNodeWithTag("signup_back_button")
    val logoNode = composeTestRule.onNodeWithTag("signup_logo")
    backNode.assertIsDisplayed()
    logoNode.assertIsDisplayed()
    val backBounds = backNode.fetchSemanticsNode().boundsInRoot
    val logoBounds = logoNode.fetchSemanticsNode().boundsInRoot
    assertTrue(
      "Logo should sit cleanly below the top bar safe zone (logoTop=${logoBounds.top}, backBottom=${backBounds.bottom})",
      logoBounds.top >= backBounds.bottom
    )
    composeTestRule.onNodeWithTag("signup_fullname_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("signup_email_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("signup_password_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("signup_confirm_password_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("signup_terms_checkbox").assertIsDisplayed()
    val termsNode = composeTestRule.onNodeWithTag("signup_terms_text")
    termsNode.assertIsDisplayed()
    val termsHeightDp = termsNode.fetchSemanticsNode().boundsInRoot.height / composeTestRule.density.density
    assertTrue("Terms text should stay single-line (heightDp=$termsHeightDp)", termsHeightDp <= 28f)
    composeTestRule.onNodeWithTag("signup_submit_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("google_auth_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("signup_to_login_link").assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun mainAppNavHost_firstTimeCustomerSignUp_routesDirectlyToCustomerHome() {
    var simulatedSignedIn by mutableStateOf(false)
    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.SPLASH,
          restoreSessionAction = { SessionRestoreResult.Unauthenticated },
          signUpAction = { fullName, email, _ ->
            simulatedSignedIn = true
            FirebaseAuthResult.Success(
              userId = "uid_signup_test",
              email = email,
              fullName = fullName,
              phone = null,
              role = "CUSTOMER",
              isAuthorizedAdmin = false
            )
          },
          isSignedInProvider = { simulatedSignedIn },
          userRoleProvider = { UserSessionManager.ROLE_CUSTOMER },
          onboardingCompletedProvider = { false },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("splash_screen_root").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("login_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("login_to_signup_link").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("signup_screen_root").assertIsDisplayed()
    val uniqueEmail = "signup_${System.currentTimeMillis()}@chapati.tz"
    composeTestRule.onNodeWithTag("signup_fullname_input").performTextInput("Neema Juma")
    composeTestRule.onNodeWithTag("signup_email_input").performTextInput(uniqueEmail)
    composeTestRule.onNodeWithTag("signup_password_input").performTextInput("Chapati2026")
    composeTestRule.onNodeWithTag("signup_confirm_password_input").performTextInput("Chapati2026")
    composeTestRule.onNodeWithTag("signup_submit_button").performClick()

    composeTestRule.waitUntil(timeoutMillis = 15_000) {
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      composeTestRule.onAllNodesWithTag("home_screen_root").fetchSemanticsNodes().isNotEmpty()
    }

    composeTestRule.onNodeWithTag("home_screen_root").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("login_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("signup_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_dashboard_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("developer_dashboard_root").fetchSemanticsNodes().size)
  }

  @Test
  fun mainAppNavHost_verifiedDeveloperSessionRestore_keepsSplashWhileRestoringAndRoutesToDeveloper() {
    val gate = CompletableDeferred<SessionRestoreResult>()
    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.SPLASH,
          restoreSessionAction = { gate.await() },
          isSignedInProvider = { true },
          userRoleProvider = { UserSessionManager.ROLE_DEVELOPER },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("splash_screen_root").performClick()
    composeTestRule.waitForIdle()

    // While Firebase session restoration is still running, Splash stays visible (never flashes Login/Onboarding/Home)
    composeTestRule.onNodeWithTag("splash_screen_root").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("login_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("onboarding_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("home_screen_root").fetchSemanticsNodes().size)

    gate.complete(
      SessionRestoreResult.Authenticated(
        userId = "dev-uid-1",
        email = "lazarobenitho.dev@gmail.com",
        fullName = "Lazaro Dev",
        phone = "",
        role = UserSessionManager.ROLE_DEVELOPER,
        isAuthorizedAdmin = true
      )
    )
    composeTestRule.waitForIdle()

    // Navigates straight from Splash -> Developer Portal with no intermediate Onboarding/Login/Customer screens
    composeTestRule.onNodeWithTag("developer_dashboard_root").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("onboarding_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("signup_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("login_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("home_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_dashboard_root").fetchSemanticsNodes().size)
  }

  @Test
  fun mainAppNavHost_verifiedStaffSessionRestore_routesDirectlyToStaffPortal() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.SPLASH,
          restoreSessionAction = {
            SessionRestoreResult.Authenticated(
              userId = "staff-uid-1",
              email = "staff@chapati.tz",
              fullName = "Amina Staff",
              phone = "",
              role = UserSessionManager.ROLE_STAFF,
              isAuthorizedAdmin = true
            )
          },
          isSignedInProvider = { true },
          userRoleProvider = { UserSessionManager.ROLE_STAFF },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("splash_screen_root").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_dashboard_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("staff_role_badge").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("developer_dashboard_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("home_screen_root").fetchSemanticsNodes().size)
  }

  @Test
  fun mainAppNavHost_returningCustomerSessionRestore_routesDirectlyToCustomerHomeAfterSplash() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.SPLASH,
          restoreSessionAction = {
            SessionRestoreResult.Authenticated(
              userId = "customer-uid-1",
              email = "customer@chapati.tz",
              fullName = "Asha Customer",
              phone = "+255712345678",
              role = "CUSTOMER",
              isAuthorizedAdmin = false
            )
          },
          isSignedInProvider = { true },
          userRoleProvider = { UserSessionManager.ROLE_CUSTOMER },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("splash_screen_root").performClick()
    composeTestRule.waitForIdle()

    // Navigates straight from Splash -> Customer Home with zero Onboarding/SignUp/Login/Staff screens
    composeTestRule.onNodeWithTag("home_screen_root").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("onboarding_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("signup_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("login_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_dashboard_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_shortcut_header_button").fetchSemanticsNodes().size)
  }

  @Test
  fun mainAppNavHost_expiredSessionRestore_routesToLoginWithoutUnauthorizedAccess() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    UserSessionManager.setOnboardingCompleted(context, true)

    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.SPLASH,
          restoreSessionAction = {
            SessionRestoreResult.SessionExpired(
              "Your session has expired or is no longer active. Please sign in again."
            )
          },
          isSignedInProvider = { false },
          userRoleProvider = { UserSessionManager.ROLE_CUSTOMER },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("splash_screen_root").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("login_screen_root").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("home_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_dashboard_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("onboarding_screen_root").fetchSemanticsNodes().size)
  }

  @Test
  fun signUpScreen_uncheckedTermsShowsValidationError() {
    var authSuccessCalled = false
    composeTestRule.setContent {
      PeterChapatiTheme {
        SignUpScreen(
          onNavigateToLogin = {},
          onAuthSuccess = { _, _, _, _ -> authSuccessCalled = true },
          onBack = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("signup_fullname_input").performTextInput("Amina Hassan")
    composeTestRule.onNodeWithTag("signup_email_input").performTextInput("amina@chapati.tz")
    composeTestRule.onNodeWithTag("signup_password_input").performTextInput("Chapati2026")
    composeTestRule.onNodeWithTag("signup_confirm_password_input").performTextInput("Chapati2026")
    composeTestRule.onNodeWithTag("signup_terms_checkbox").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("signup_submit_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Please agree to the Terms of Service and Privacy Policy")
      .performScrollTo()
      .assertIsDisplayed()
    assertFalse(authSuccessCalled)
  }

  @Test
  fun onboardingScreen_stepsThroughAllFourScreens_backNextSkipAndGetStarted() {
    var finishedToSignUp = 0
    var skippedToSignUp = 0
    composeTestRule.setContent {
      PeterChapatiTheme {
        OnboardingScreen(
          onFinishOnboardingToSignUp = { finishedToSignUp++ },
          onSkipToSignUp = { skippedToSignUp++ }
        )
      }
    }

    composeTestRule.onNodeWithTag("onboarding_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithText("Delicious meals").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_cta_button_1").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Healthy & Refreshing").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Delicious meals").assertIsDisplayed()

    composeTestRule.onNodeWithTag("onboarding_cta_button_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_cta_button_2").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Nutritious & Yummy").assertIsDisplayed()
    composeTestRule.onNodeWithText("Next").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_cta_button_3").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Fast & Reliable Delivery").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_delivery_lottie").assertIsDisplayed()
    composeTestRule.onNodeWithText("Get Started").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_cta_button_4").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, finishedToSignUp)

    composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, skippedToSignUp)
  }

  @Test
  fun mainAppNavHost_firstTimeUnauthenticatedSplash_skipOnboardingRoutesToLoginAndSavesPreference() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertFalse(UserSessionManager.hasCompletedOnboarding(context))

    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.SPLASH,
          restoreSessionAction = { SessionRestoreResult.Unauthenticated },
          isSignedInProvider = { false },
          userRoleProvider = { UserSessionManager.ROLE_CUSTOMER },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("splash_screen_root").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("onboarding_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithText("Delicious meals").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("home_screen_root").fetchSemanticsNodes().size)

    composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
    composeTestRule.waitForIdle()

    assertTrue(UserSessionManager.hasCompletedOnboarding(context))
    composeTestRule.onNodeWithTag("login_screen_root").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("Browse as Guest").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("home_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_dashboard_root").fetchSemanticsNodes().size)
  }

  @Test
  fun mainAppNavHost_firstTimeUnauthenticatedSplash_completeOnboardingRoutesToLoginAndSavesPreference() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertFalse(UserSessionManager.hasCompletedOnboarding(context))

    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.SPLASH,
          restoreSessionAction = { SessionRestoreResult.Unauthenticated },
          isSignedInProvider = { false },
          userRoleProvider = { UserSessionManager.ROLE_CUSTOMER },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("splash_screen_root").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("onboarding_cta_button_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_cta_button_2").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_cta_button_3").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("onboarding_delivery_lottie").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_cta_button_4").performClick()
    composeTestRule.waitForIdle()

    assertTrue(UserSessionManager.hasCompletedOnboarding(context))
    composeTestRule.onNodeWithTag("login_screen_root").assertIsDisplayed()
  }

  @Test
  fun mainAppNavHost_unauthenticatedSplash_routesToLoginWithoutGuestBypass() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.SPLASH,
          restoreSessionAction = { SessionRestoreResult.Unauthenticated },
          isSignedInProvider = { false },
          userRoleProvider = { UserSessionManager.ROLE_CUSTOMER },
          onboardingCompletedProvider = { true },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("splash_screen_root").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("login_screen_root").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("Browse as Guest").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("home_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_dashboard_root").fetchSemanticsNodes().size)
  }

  @Test
  fun mainAppNavHost_staffSignOut_clearsSessionAndRequiresReauthentication() {
    var signedIn = true
    var currentRole = UserSessionManager.ROLE_STAFF
    var signOutCalls = 0

    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.STAFF,
          isSignedInProvider = { signedIn },
          userRoleProvider = { currentRole },
          signOutAction = {
            signOutCalls++
            signedIn = false
            currentRole = UserSessionManager.ROLE_CUSTOMER
          },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("admin_dashboard_root").assertIsDisplayed()
    composeTestRule.onNodeWithText("Settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_sign_out_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, signOutCalls)
    assertTrue(UserSessionManager.hasCompletedOnboarding(ApplicationProvider.getApplicationContext()))
    composeTestRule.onNodeWithTag("login_screen_root").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_dashboard_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("home_screen_root").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Browse as Guest").fetchSemanticsNodes().size)
  }

  @Test
  fun mainAppNavHost_developerSignOut_clearsSessionAndRequiresReauthentication() {
    var signedIn = true
    var currentRole = UserSessionManager.ROLE_DEVELOPER
    var signOutCalls = 0

    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.DEVELOPER,
          isSignedInProvider = { signedIn },
          userRoleProvider = { currentRole },
          signOutAction = {
            signOutCalls++
            signedIn = false
            currentRole = UserSessionManager.ROLE_CUSTOMER
          },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("developer_dashboard_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("developer_nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("developer_sign_out_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, signOutCalls)
    composeTestRule.onNodeWithTag("login_screen_root").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("developer_dashboard_root").fetchSemanticsNodes().size)
  }

  @Test
  fun mainAppNavHost_customerLogout_clearsSessionAndReturnsToLogin() {
    var signedIn = true
    var signOutCalls = 0

    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.MAIN,
          isSignedInProvider = { signedIn },
          userRoleProvider = { UserSessionManager.ROLE_CUSTOMER },
          signOutAction = {
            signOutCalls++
            signedIn = false
          },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("home_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_account").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Version 1.0.0").performScrollTo()
    composeTestRule.onNodeWithTag("logout_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Are you sure you want to log out of Peter Chapati?").assertExists()
    composeTestRule.onNodeWithTag("confirm_logout_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, signOutCalls)
    assertTrue(UserSessionManager.hasCompletedOnboarding(ApplicationProvider.getApplicationContext()))
    composeTestRule.onNodeWithTag("login_screen_root").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("home_screen_root").fetchSemanticsNodes().size)
  }

  @Test
  fun notificationHelper_andNotificationsDialog_useOfficialLogoWithoutUsernamesOrDuplicates() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val shadowManager = Shadows.shadowOf(notificationManager)
    notificationManager.cancelAll()
    UserSessionManager.saveSession(
      context = context,
      email = "customer@chapati.tz",
      fullName = "Asha Juma",
      userId = "cust-notif-uid",
      role = "CUSTOMER"
    )

    NotificationHelper.notifyCustomerOrderSubmitted(context, "#PC-901")
    NotificationHelper.notifyOrderAccepted(context, "#PC-901", "Lazaro Benitho")
    NotificationHelper.notifyOrderCooking(context, "#PC-901")
    NotificationHelper.notifyOrderReady(context, "#PC-901", "Lazaro Benitho")
    NotificationHelper.notifyOrderCompleted(context, "#PC-901")

    // Updating the same order number reuses its notification ID so duplicates do not accumulate
    val dispatched = shadowManager.allNotifications
    assertEquals(1, dispatched.size)
    val latest = dispatched.first()
    assertEquals(R.drawable.ic_notification_logo, latest.smallIcon.resId)
    assertNull(latest.getLargeIcon())

    // Inspect every notification variant built by NotificationHelper to confirm zero usernames/app name repetition
    val variants = listOf(
      NotificationHelper.buildOrderNotification(context, "Order Received", "Order #PC-901 has been received and is awaiting review."),
      NotificationHelper.buildOrderNotification(context, "Order Accepted", "Order #PC-901 has been accepted."),
      NotificationHelper.buildOrderNotification(context, "Order Ready", "Order #PC-901 is ready for collection.")
    )
    variants.forEach { notif ->
      val title = notif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
      val text = notif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
      assertEquals(R.drawable.ic_notification_logo, notif.smallIcon.resId)
      assertNull(notif.getLargeIcon())
      assertFalse(title.contains("Lazaro", ignoreCase = true))
      assertFalse(text.contains("Lazaro", ignoreCase = true))
      assertFalse(text.contains("Benitho", ignoreCase = true))
      assertFalse(text.contains("Valued Customer", ignoreCase = true))
      assertFalse(text.contains("Peter Chapati", ignoreCase = true))
    }

    // Also verify no leakage when calling helper methods directly for distinct orders
    notificationManager.cancelAll()
    NotificationHelper.notifyOrderAccepted(context, "#PC-902", "Lazaro Benitho")
    NotificationHelper.notifyOrderReady(context, "#PC-903", "Asha Juma")
    val distinct = shadowManager.allNotifications
    assertEquals(2, distinct.size)
    distinct.forEach { notif ->
      val title = notif.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
      val text = notif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
      assertEquals(R.drawable.ic_notification_logo, notif.smallIcon.resId)
      assertFalse(title.contains("Lazaro", ignoreCase = true) || text.contains("Lazaro", ignoreCase = true))
      assertFalse(title.contains("Asha", ignoreCase = true) || text.contains("Asha", ignoreCase = true))
      assertFalse(text.contains("Dear", ignoreCase = true))
    }

    // Verify in-app customer NotificationsDialog also strips usernames
    val sampleOrders = listOf(
      ActiveOrder(
        orderNumber = "#PC-901",
        refNumber = "#PC-901",
        orderedTime = "10:15 AM",
        status = "ACCEPTED",
        items = emptyList(),
        totalSpent = 5000,
        senderName = "Lazaro Benitho",
        paymentStatus = "VERIFIED"
      ),
      ActiveOrder(
        orderNumber = "#PC-902",
        refNumber = "#PC-902",
        orderedTime = "10:20 AM",
        status = "READY",
        items = emptyList(),
        totalSpent = 7000,
        senderName = "Asha Juma",
        paymentStatus = "VERIFIED"
      )
    )
    composeTestRule.setContent {
      PeterChapatiTheme {
        NotificationsScreen(
          activeOrders = sampleOrders,
          onDismiss = {},
          onViewOrders = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notifications_full_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notifications_back_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Order #PC-901 has been accepted.").assertIsDisplayed()
    composeTestRule.onNodeWithText("Order #PC-902 is ready for collection.").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("Lazaro", substring = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Asha", substring = true).fetchSemanticsNodes().size)
  }

  @Test
  fun adminActivity_isNotExportedInManifest_andUnauthorizedLaunchRedirectsToMainAndFinishes() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val activityInfo = context.packageManager.getActivityInfo(
      ComponentName(context, AdminActivity::class.java),
      PackageManager.GET_META_DATA
    )
    assertFalse("AdminActivity must not be exported", activityInfo.exported)

    val controller = Robolectric.buildActivity(AdminActivity::class.java).create()
    val activity = controller.get()
    assertTrue("Unauthorized AdminActivity launch must finish immediately", activity.isFinishing)
    val startedIntent = Shadows.shadowOf(activity).nextStartedActivity
    assertNotNull("Expected redirect Intent to MainActivity", startedIntent)
    assertEquals(MainActivity::class.java.name, startedIntent?.component?.className)
  }

  @Test
  fun adminDashboardScreen_rendersBrandedWelcomeHeader_andOnlyTwoOrderTabs_withoutMonarchOrToasts() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    OrderRepository.clearInMemoryOrdersForTest()
    UserSessionManager.saveSession(
      context = context,
      email = "lazarobenitho.dev@gmail.com",
      fullName = "LazaroMandele",
      phone = "+255700000001",
      userId = "admin-uid-header"
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        AdminDashboardScreen(onSignOut = {})
      }
    }
    composeTestRule.waitForIdle()

    // Branded header: user icon + Welcome + username + blue verified badge (no company logo beside username)
    composeTestRule.onNodeWithTag("admin_profile_header").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_header_user_avatar").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_company_logo", useUnmergedTree = true).fetchSemanticsNodes().size)
    composeTestRule.onNodeWithText("Welcome").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_header_username").assertIsDisplayed()
    composeTestRule.onNodeWithText("LazaroMandele").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_verified_badge").assertIsDisplayed()

    // Removed old Monarch/ADMIN/Operations/Refresh chrome
    assertEquals(0, composeTestRule.onAllNodesWithText("Monarch", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Peter Chapati", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Operations & Kitchen Portal", substring = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("ADMIN").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Refresh").fetchSemanticsNodes().size)

    // Switch to Orders tab and verify only 2 tabs: Pending and Ready
    composeTestRule.onNodeWithTag("admin_nav_orders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_orders_pipeline_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pipeline_tab_pending").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pipeline_tab_ready").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("pipeline_tab_accepted").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("pipeline_tab_cooking").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("admin_ready_section_button").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Accepted").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Cooking").fetchSemanticsNodes().size)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun adminDashboardScreen_twoTabPipeline_acceptMovesToMarkReadyAndReadyTabWithoutToasts() {
    OrderRepository.clearInMemoryOrdersForTest()
    val testOrder = ActiveOrder(
      orderId = "ord_two_tab_1",
      orderNumber = "ORD-PC-201",
      refNumber = "ORD-PC-201",
      orderedTime = "11:00 AM",
      status = "PAYMENT_SUBMITTED",
      items = listOf(
        CartItem(
          id = "chapati",
          menuItemCode = "chapati",
          name = "Chapati",
          description = "Handmade flaky chapati",
          unitPrice = 600,
          quantity = 3,
          imageRes = R.drawable.food_chapati
        )
      ),
      itemsSubtotal = 1800,
      totalSpent = 1800,
      paymentProvider = "M-Pesa",
      senderPhone = "+255712345678",
      senderName = "Amina Customer",
      paymentStatus = "PENDING_VERIFICATION",
      userId = "cust_201"
    )
    OrderRepository.setInMemoryOrdersForTest(listOf(testOrder))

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

    composeTestRule.onNodeWithTag("pending_card_ORD-PC-201").assertIsDisplayed()
    composeTestRule.onNodeWithTag("accept_button_ORD-PC-201").performClick()
    composeTestRule.waitForIdle()

    // Accepting moves order directly to PREPARING + VERIFIED right inside Pending tab with Mark Ready CTA & zero toast popups
    composeTestRule.onNodeWithTag("mark_ready_button_ORD-PC-201").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithText("accepted!", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Moved to", substring = true, ignoreCase = true).fetchSemanticsNodes().size)

    // Clicking Mark Ready moves order to the Ready tab with zero toast popups
    composeTestRule.onNodeWithTag("mark_ready_button_ORD-PC-201").performClick()
    composeTestRule.waitForIdle()
    assertEquals(0, composeTestRule.onAllNodesWithText("READY! Customer notified.", substring = true).fetchSemanticsNodes().size)

    composeTestRule.onNodeWithTag("pipeline_tab_ready").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ready_card_ORD-PC-201").assertIsDisplayed()
    composeTestRule.onNodeWithTag("complete_handover_button_ORD-PC-201").assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun homeScreen_rendersBrandedWelcomeHeader_andAddsToCartWithoutToastPopup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    UserSessionManager.saveSession(
      context = context,
      email = "customer@chapati.tz",
      fullName = "LazaroMandele",
      phone = "+255711223344",
      userId = "cust-header-uid"
    )
    MenuRepository.setCachedMenuItems(
      listOf(
        MenuItem(
          id = "chapati",
          name = "Chapati",
          subtitle = "Flaky handmade chapati",
          priceTzs = 600,
          imageRes = R.drawable.food_chapati
        )
      )
    )

    var addedCount = 0
    composeTestRule.setContent {
      PeterChapatiTheme {
        HomeScreen(
          selectedNavTab = NavigationTab.HOME,
          onNavigateTab = {},
          onAddItemToCart = { addedCount++ },
          onSelectCategory = {}
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("profile_header_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_user_avatar", useUnmergedTree = true).assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("customer_company_logo", useUnmergedTree = true).fetchSemanticsNodes().size)
    composeTestRule.onNodeWithText("Welcome", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_header_username", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("LazaroMandele", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_verified_badge", useUnmergedTree = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("add_button_chapati").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(1, addedCount)
    assertEquals(0, composeTestRule.onAllNodesWithText("to cart", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithText("Added Chapati", substring = true, ignoreCase = true).fetchSemanticsNodes().size)
  }

  @Test
  fun notificationHelper_strictlyIsolatesAdminAndCustomerNotifications() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val shadowManager = Shadows.shadowOf(notificationManager)
    notificationManager.cancelAll()

    // 1. Unauthenticated / signed-out state receives neither admin nor customer notifications
    UserSessionManager.clearSession(context)
    NotificationHelper.notifyAdminNewOrder(context, "#PC-UNAUTH-1")
    NotificationHelper.notifyCustomerOrderSubmitted(context, "#PC-UNAUTH-2")
    NotificationHelper.notifyOrderReady(context, "#PC-UNAUTH-3")
    assertEquals(0, shadowManager.allNotifications.size)

    // 2. Logged in as STAFF: ALL customer notifications are strictly blocked; only staff alerts fire
    UserSessionManager.saveSession(
      context = context,
      email = "staff@chapati.tz",
      fullName = "LazaroStaff",
      userId = "staff-uid-notif",
      role = UserSessionManager.ROLE_STAFF
    )
    NotificationHelper.notifyCustomerOrderSubmitted(context, "#PC-CUST-1")
    NotificationHelper.notifyOrderAccepted(context, "#PC-CUST-1")
    NotificationHelper.notifyOrderCooking(context, "#PC-CUST-1")
    NotificationHelper.notifyOrderReady(context, "#PC-CUST-1")
    NotificationHelper.notifyOrderCompleted(context, "#PC-CUST-1")
    NotificationHelper.notifyOrderRejected(context, "#PC-CUST-1")
    assertEquals("Staff must receive 0 customer notifications", 0, shadowManager.allNotifications.size)

    NotificationHelper.notifyStaffNewOrder(context, "#PC-STF-1")
    assertEquals("Staff should receive new-order notification", 1, shadowManager.allNotifications.size)
    val staffNotifTitle = shadowManager.allNotifications.first().extras
      .getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    assertEquals("New Customer Order", staffNotifTitle)

    // 3. Signing out clears prior role notifications
    AuthRepository.signOut(context)
    assertEquals(0, shadowManager.allNotifications.size)

    // 4. Logged in as DEVELOPER: isolated from both customer progress & staff new-order notifications
    UserSessionManager.saveSession(
      context = context,
      email = "peterchapati.dev@gmail.com",
      fullName = "Peter Dev",
      userId = "dev-uid-notif",
      role = UserSessionManager.ROLE_DEVELOPER
    )
    NotificationHelper.notifyCustomerOrderSubmitted(context, "#PC-DEV-1")
    NotificationHelper.notifyStaffNewOrder(context, "#PC-DEV-2")
    assertEquals("Developer should stay isolated from customer & staff order popups", 0, shadowManager.allNotifications.size)

    AuthRepository.signOut(context)

    // 5. Logged in as CUSTOMER: ALL staff notifications are strictly blocked; only customer alerts fire
    UserSessionManager.saveSession(
      context = context,
      email = "asha@chapati.tz",
      fullName = "Asha Customer",
      userId = "cust-uid-notif",
      role = "CUSTOMER"
    )
    NotificationHelper.notifyStaffNewOrder(context, "#PC-ADM-2")
    NotificationHelper.notifyNewOrder(context, "#PC-ADM-3")
    assertEquals("Customer must receive 0 staff notifications", 0, shadowManager.allNotifications.size)

    NotificationHelper.notifyOrderReady(context, "#PC-CUST-2")
    assertEquals("Customer should receive customer notification", 1, shadowManager.allNotifications.size)
    val custNotifTitle = shadowManager.allNotifications.first().extras
      .getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    assertEquals("Order Ready", custNotifTitle)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun accountScreen_andHomeScreen_renderInitialsMonogramWhenNoGooglePhoto() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    UserSessionManager.clearSession(context)
    UserSessionManager.saveSession(
      context = context,
      email = "lazaro@chapati.tz",
      fullName = "lazaro benitho",
      phone = "+255712345678",
      userId = "uid_initials_test",
      photoUrl = null,
      clearPhotoUrl = true
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        AccountScreen(
          onNavigateTab = {},
          onBack = {},
          isLoggedIn = true,
          userName = "lazaro benitho",
          userEmail = "lazaro@chapati.tz",
          userPhone = "+255712345678",
          userPhotoUrl = null
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_user_icon", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("LB", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("lazaro benitho", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun homeScreen_rendersUserAvatarWithInitialsMonogram() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    UserSessionManager.clearSession(context)
    UserSessionManager.saveSession(
      context = context,
      email = "lazaro@chapati.tz",
      fullName = "lazaro benitho",
      userId = "uid_home_initials_test",
      photoUrl = null,
      clearPhotoUrl = true
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        HomeScreen(
          userName = "lazaro benitho",
          userPhotoUrl = null,
          isLoggedIn = true
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("home_user_avatar", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("LB", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun mainAppNavHost_failingSessionRestoreAfterSplash_routesSafelyWithoutCrashing() {
    composeTestRule.setContent {
      PeterChapatiTheme {
        MainAppNavHost(
          initialFlowState = AppFlowState.SPLASH,
          restoreSessionAction = { error("Simulated uninitialized FirebaseApp") },
          onboardingCompletedProvider = { false },
          observeFirebaseAuth = false
        )
      }
    }

    composeTestRule.onNodeWithTag("splash_screen_root").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("onboarding_screen_root").assertIsDisplayed()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w400dp-h840dp-xxhdpi")
  fun accountScreen_notificationsTogglePersistsPreferenceAndSuppressesCustomerAlerts() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val shadowManager = Shadows.shadowOf(notificationManager)
    notificationManager.cancelAll()

    UserSessionManager.clearSession(context)
    UserSessionManager.setNotificationsEnabled(context, true)
    UserSessionManager.saveSession(
      context = context,
      email = "customer@chapati.tz",
      fullName = "Neema Juma",
      userId = "cust-notif-pref",
      role = "CUSTOMER"
    )

    composeTestRule.setContent {
      PeterChapatiTheme {
        AccountScreen(
          onNavigateTab = {},
          onBack = {},
          isLoggedIn = true,
          userName = "Neema Juma",
          userEmail = "customer@chapati.tz"
        )
      }
    }
    composeTestRule.waitForIdle()

    // Turning off Notifications persists the preference and suppresses customer notifications
    composeTestRule.onNodeWithTag("notifications_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertFalse(UserSessionManager.isNotificationsEnabled(context))
    NotificationHelper.notifyOrderReady(context, "#PC-MUTED-1")
    assertEquals(0, shadowManager.allNotifications.size)

    // Re-enabling Notifications restores delivery
    composeTestRule.onNodeWithTag("notifications_switch").performClick()
    composeTestRule.waitForIdle()

    assertTrue(UserSessionManager.isNotificationsEnabled(context))
    NotificationHelper.notifyOrderReady(context, "#PC-ACTIVE-1")
    assertEquals(1, shadowManager.allNotifications.size)
  }
}
