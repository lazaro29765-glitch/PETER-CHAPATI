package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.AuthRepository
import com.example.data.GoogleAuthHelper
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.SignUpScreen
import com.example.ui.theme.PeterChapatiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthUiRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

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
          onAuthSuccess = { _, _, _ -> authSuccessCalled = true },
          onBack = {},
          googleSignInAction = { GoogleAuthHelper.GoogleAuthResult.Cancelled }
        )
      }
    }

    composeTestRule.onNodeWithTag("google_auth_button").performClick()
    composeTestRule.waitForIdle()

    assertFalse(authSuccessCalled)
    composeTestRule.onNodeWithTag("login_screen_root").assertIsDisplayed()
    composeTestRule.onNodeWithText("Sign in with Google").assertIsDisplayed()
  }

  @Test
  fun loginScreen_googleSignInFailure_displaysClearErrorMessage() {
    var authSuccessCalled = false
    composeTestRule.setContent {
      PeterChapatiTheme {
        LoginScreen(
          onNavigateToSignUp = {},
          onNavigateToForgotPassword = {},
          onAuthSuccess = { _, _, _ -> authSuccessCalled = true },
          onBack = {},
          googleSignInAction = {
            GoogleAuthHelper.GoogleAuthResult.Error("Google authentication failed: No credentials available")
          }
        )
      }
    }

    composeTestRule.onNodeWithTag("google_auth_button").performClick()
    composeTestRule.waitForIdle()

    assertFalse(authSuccessCalled)
    composeTestRule.onNodeWithText("Google authentication failed: No credentials available").assertIsDisplayed()
  }

  @Test
  fun signUpScreen_validatesWeakAndMismatchedPasswords_andHandlesGoogleCancellation() {
    var authSuccessCalled = false
    composeTestRule.setContent {
      PeterChapatiTheme {
        SignUpScreen(
          onNavigateToLogin = {},
          onAuthSuccess = { _, _, _ -> authSuccessCalled = true },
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
}
