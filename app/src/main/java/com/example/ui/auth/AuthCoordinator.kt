package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Coordinates navigation and state transitions between:
 * - LoginScreen
 * - SignUpScreen
 * - ForgotPasswordScreen
 */
@Composable
fun AuthCoordinator(
  initialDestination: AuthDestination = AuthDestination.Login,
  initialNotice: String? = null,
  canDismiss: Boolean = false,
  allowGuestBrowse: Boolean = false,
  onDismiss: () -> Unit = {},
  onBackToOnboarding: (() -> Unit)? = null,
  signUpAction: (suspend (fullName: String, email: String, password: String) -> com.example.data.FirebaseAuthResult)? = null,
  onAuthComplete: (email: String, name: String?, phone: String?, isAuthorizedAdmin: Boolean) -> Unit
) {
  var currentDestination by remember(initialDestination) {
    mutableStateOf<AuthDestination>(initialDestination)
  }

  val handleSignUpBack: () -> Unit = {
    when {
      initialDestination == AuthDestination.SignUp && onBackToOnboarding != null -> onBackToOnboarding()
      initialDestination == AuthDestination.SignUp && canDismiss -> onDismiss()
      else -> currentDestination = AuthDestination.Login
    }
  }

  BackHandler(
    enabled = canDismiss ||
      currentDestination != AuthDestination.Login ||
      (currentDestination == AuthDestination.SignUp && onBackToOnboarding != null)
  ) {
    when (currentDestination) {
      is AuthDestination.Login -> if (canDismiss) onDismiss()
      is AuthDestination.SignUp -> handleSignUpBack()
      is AuthDestination.ForgotPassword -> currentDestination = AuthDestination.Login
    }
  }

  Crossfade(
    targetState = currentDestination,
    animationSpec = tween(220),
    label = "auth_crossfade"
  ) { dest ->
    when (dest) {
      is AuthDestination.Login -> {
        LoginScreen(
          onNavigateToSignUp = {
            currentDestination = AuthDestination.SignUp
          },
          onNavigateToForgotPassword = { prefilledEmail ->
            currentDestination = AuthDestination.ForgotPassword(prefilledEmail)
          },
          onAuthSuccess = { email, name, phone, isAuthorizedAdmin ->
            onAuthComplete(email, name, phone, isAuthorizedAdmin)
          },
          onBack = onDismiss,
          initialNotice = initialNotice,
          canDismiss = canDismiss,
          allowGuestBrowse = allowGuestBrowse
        )
      }

      is AuthDestination.SignUp -> {
        SignUpScreen(
          onNavigateToLogin = {
            currentDestination = AuthDestination.Login
          },
          onAuthSuccess = { email, name, phone, isAuthorizedAdmin ->
            onAuthComplete(email, name, phone, isAuthorizedAdmin)
          },
          onBack = handleSignUpBack,
          allowGuestBrowse = allowGuestBrowse,
          signUpAction = signUpAction
        )
      }

      is AuthDestination.ForgotPassword -> {
        ForgotPasswordScreen(
          initialEmail = dest.initialEmail,
          onBackToLogin = {
            currentDestination = AuthDestination.Login
          }
        )
      }
    }
  }
}
