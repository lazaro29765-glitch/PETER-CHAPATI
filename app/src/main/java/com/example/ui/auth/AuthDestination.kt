package com.example.ui.auth

sealed interface AuthDestination {
  data object Login : AuthDestination
  data object SignUp : AuthDestination
  data class ForgotPassword(val initialEmail: String = "") : AuthDestination
}
