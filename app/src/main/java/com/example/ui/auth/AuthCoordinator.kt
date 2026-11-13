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
  onDismiss: () -> Unit,
  onAuthComplete: (email: String, name: String?, phone: String?) -> Unit
) {
  var currentDestination by remember { mutableStateOf<AuthDestination>(initialDestination) }

  BackHandler {
    when (currentDestination) {
      is AuthDestination.Login -> onDismiss()
      is AuthDestination.SignUp -> {
        if (initialDestination == AuthDestination.SignUp) {
          onDismiss()
        } else {
          currentDestination = AuthDestination.Login
        }
      }
      is AuthDestination.ForgotPassword -> {
        currentDestination = AuthDestination.Login
      }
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
          onAuthSuccess = { email, name, phone ->
            onAuthComplete(email, name, phone)
          },
          onBack = onDismiss,
          initialNotice = initialNotice
        )
      }

      is AuthDestination.SignUp -> {
        SignUpScreen(
          onNavigateToLogin = {
            currentDestination = AuthDestination.Login
          },
          onAuthSuccess = { email, name, phone ->
            onAuthComplete(email, name, phone)
          },
          onBack = {
            if (initialDestination == AuthDestination.SignUp) {
              onDismiss()
            } else {
              currentDestination = AuthDestination.Login
            }
          }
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
