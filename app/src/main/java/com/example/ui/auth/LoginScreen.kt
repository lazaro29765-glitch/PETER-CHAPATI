package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.FirebaseAuthResult
import com.example.data.GoogleAuthHelper
import com.example.data.UserSessionManager
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.ErrorRed
import com.example.util.NetworkConnectivityObserver
import kotlinx.coroutines.launch

/**
 * Light Blue Card Login screen matching the ONBOARD AND SIGNUP SCREENS design language,
 * backed by real Firebase Email/Password and Google Sign-In authentication.
 */
@Composable
fun LoginScreen(
  onNavigateToSignUp: () -> Unit,
  onNavigateToForgotPassword: (email: String) -> Unit,
  onAuthSuccess: (email: String, name: String?, phone: String?, role: String) -> Unit,
  onBack: () -> Unit = {},
  initialNotice: String? = null,
  canDismiss: Boolean = false,
  allowGuestBrowse: Boolean = false,
  modifier: Modifier = Modifier,
  googleSignInAction: (suspend () -> GoogleAuthHelper.GoogleAuthResult)? = null
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current

  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var isPasswordVisible by remember { mutableStateOf(false) }

  var emailError by remember { mutableStateOf<String?>(null) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var generalError by remember(initialNotice) { mutableStateOf<String?>(initialNotice) }
  var isNetworkError by remember { mutableStateOf(false) }
  val isInternetAvailable by NetworkConnectivityObserver.rememberIsInternetAvailable()

  var isLoading by remember { mutableStateOf(false) }
  var isGoogleLoading by remember { mutableStateOf(false) }
  var googleAuthDialogMessage by remember { mutableStateOf<String?>(null) }
  var termsAccepted by remember { mutableStateOf(false) }
  var termsError by remember { mutableStateOf<String?>(null) }
  var showTermsPage by remember { mutableStateOf(false) }
  val scrollState = rememberScrollState()

  if (showTermsPage) {
    TermsAcceptanceScreen(
      onAccepted = {
        termsAccepted = true
        termsError = null
        UserSessionManager.setTermsAccepted(context, true)
        showTermsPage = false
      },
      onBack = { showTermsPage = false },
      modifier = modifier
    )
    return
  }

  LaunchedEffect(isInternetAvailable) {
    if (isInternetAvailable && isNetworkError) {
      generalError = null
      isNetworkError = false
    }
  }

  LaunchedEffect(generalError) {
    if (generalError != null) {
      scrollState.animateScrollTo(0)
    }
  }

  fun handleEmailSignIn() {
    focusManager.clearFocus()
    val trimmedEmail = email.trim()
    var isValid = true

    if (trimmedEmail.isEmpty() || !AuthRepository.isValidEmail(trimmedEmail)) {
      emailError = "Please enter a valid email address"
      isValid = false
    } else {
      emailError = null
    }

    if (password.isBlank()) {
      passwordError = "Please enter your password"
      isValid = false
    } else {
      passwordError = null
    }

    if (!termsAccepted) {
      termsError = "Please tick the Terms & Conditions box to sign in."
      isValid = false
    } else {
      termsError = null
    }

    if (!isValid || isLoading || isGoogleLoading) return

    if (!NetworkConnectivityObserver.isNetworkAvailable(context)) {
      isNetworkError = true
      generalError = "No internet connection. Please connect to sign in."
      return
    }

    isLoading = true
    generalError = null
    isNetworkError = false
    coroutineScope.launch {
      when (val result = AuthRepository.signInWithEmailAndPassword(context, trimmedEmail, password)) {
        is FirebaseAuthResult.Success -> {
          UserSessionManager.setTermsAccepted(context, true)
          isLoading = false
          onAuthSuccess(result.email, result.fullName, result.phone, result.role)
        }
        is FirebaseAuthResult.Error -> {
          isLoading = false
          isNetworkError = isLikelyNetworkAuthError(result.message) || !NetworkConnectivityObserver.isNetworkAvailable(context)
          generalError = result.message
        }
      }
    }
  }

  fun handleGoogleSignIn() {
    if (isGoogleLoading || isLoading) return
    if (!termsAccepted) {
      termsError = "Please tick the Terms & Conditions box to sign in."
      return
    }
    termsError = null
    if (!NetworkConnectivityObserver.isNetworkAvailable(context)) {
      isNetworkError = true
      generalError = "No internet connection. Please connect to sign in with Google."
      return
    }
    isGoogleLoading = true
    generalError = null
    isNetworkError = false

    coroutineScope.launch {
      when (val result = googleSignInAction?.invoke() ?: GoogleAuthHelper.signInWithGoogle(context)) {
        is GoogleAuthHelper.GoogleAuthResult.Success -> {
          when (val firebaseResult = AuthRepository.signInWithGoogleIdToken(
            context = context,
            idToken = result.idToken,
            fallbackEmail = result.email,
            fallbackName = result.displayName,
            fallbackPhotoUrl = result.profilePictureUri
          )) {
            is FirebaseAuthResult.Success -> {
              UserSessionManager.setTermsAccepted(context, true)
              isGoogleLoading = false
              onAuthSuccess(
                firebaseResult.email,
                firebaseResult.fullName,
                firebaseResult.phone,
                firebaseResult.role
              )
            }
            is FirebaseAuthResult.Error -> {
              isGoogleLoading = false
              isNetworkError = isLikelyNetworkAuthError(firebaseResult.message) ||
                !NetworkConnectivityObserver.isNetworkAvailable(context)
              generalError = firebaseResult.message
            }
          }
        }
        is GoogleAuthHelper.GoogleAuthResult.ConfigurationRequired -> {
          isGoogleLoading = false
          googleAuthDialogMessage = result.message
        }
        is GoogleAuthHelper.GoogleAuthResult.Error -> {
          isGoogleLoading = false
          isNetworkError = isLikelyNetworkAuthError(result.message) ||
            !NetworkConnectivityObserver.isNetworkAvailable(context)
          generalError = result.message
        }
        is GoogleAuthHelper.GoogleAuthResult.Cancelled -> {
          isGoogleLoading = false
        }
      }
    }
  }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier
      .fillMaxSize()
      .background(brush = AuthLightBlueTokens.SkyGradient)
      .testTag("login_screen_root")
  ) {
    ScrollRevealContainer(scrollState = scrollState) { viewportModifier ->
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 520.dp)
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .then(viewportModifier)
        .verticalScroll(scrollState)
        .padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
      // Top Navigation Bar (shown only when caller permits dismissing/guest browsing)
      if (canDismiss || allowGuestBrowse) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index = 0),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (canDismiss) {
            AuthTopBackPillButton(
              onClick = onBack,
              testTag = "login_back_button"
            )
          } else {
            Spacer(modifier = Modifier.height(48.dp))
          }

          if (allowGuestBrowse) {
            Surface(
              shape = CircleShape,
              color = Color.White.copy(alpha = 0.72f),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack)
                .testTag("login_browse_guest_button")
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
              ) {
                Text(
                  text = "Browse as Guest",
                  fontFamily = AuthLightBlueTokens.FontFamily,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = AuthLightBlueTokens.PrimaryBlueDark
                )
              }
            }
          }
        }
      } else {
        Spacer(modifier = Modifier.height(14.dp))
      }

      // Centered Peter Chapati Logo & Title
      AuthBrandHeader(
        title = "Welcome Back",
        subtitle = "Sign in to order fresh chapatis and meals",
        logoTag = "login_logo",
        modifier = Modifier.staggeredEntrance(index = 1)
      )

      Spacer(modifier = Modifier.height(20.dp))

      // Centered White Rounded Card Form
      Surface(
        shape = RoundedCornerShape(28.dp),
        color = AuthLightBlueTokens.CardSurface,
        shadowElevation = 10.dp,
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 2)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 22.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          if (!isInternetAvailable || generalError != null) {
            val showNetwork = !isInternetAvailable || isNetworkError
            AppInlineErrorBanner(
              title = if (showNetwork) "No Internet Connection" else "Could not sign in",
              message = generalError ?: "Connect to the internet to sign in to your account.",
              isNetworkError = showNetwork,
              onDismiss = if (generalError != null) {
                {
                  generalError = null
                  isNetworkError = false
                }
              } else {
                null
              },
              testTag = if (showNetwork) "login_offline_banner" else "login_error_banner"
            )
          }

          AuthPillTextField(
            label = "Email Address",
            value = email,
            onValueChange = {
              email = it
              if (emailError != null) emailError = null
              if (generalError != null) generalError = null
            },
            placeholder = "alex@example.com",
            leadingIcon = Icons.Outlined.Mail,
            errorText = emailError,
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Email,
              imeAction = ImeAction.Next
            ),
            inputTestTag = "login_email_input"
          )

          AuthPillTextField(
            label = "Password",
            value = password,
            onValueChange = {
              password = it
              if (passwordError != null) passwordError = null
              if (generalError != null) generalError = null
            },
            placeholder = "Enter your password",
            leadingIcon = Icons.Outlined.Lock,
            errorText = passwordError,
            isPasswordField = true,
            isPasswordVisible = isPasswordVisible,
            onTogglePasswordVisibility = { isPasswordVisible = !isPasswordVisible },
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { handleEmailSignIn() }),
            inputTestTag = "login_password_input"
          )

          // Forgot Password Link
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                .clickable { onNavigateToForgotPassword(email.trim()) }
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("login_forgot_password_link")
            ) {
              Text(
                text = "Forgot Password?",
                fontFamily = AuthLightBlueTokens.FontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = AuthLightBlueTokens.PrimaryBlueDark
              )
            }
          }

          // Primary Ocean-Blue Pill CTA
          AuthPillCtaButton(
            text = "Sign In",
            onClick = { handleEmailSignIn() },
            enabled = !isGoogleLoading,
            isLoading = isLoading,
            showArrow = true,
            modifier = Modifier.testTag("login_continue_button")
          )
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      // Divider & Social Auth Section
      AuthDividerLabel(
        text = "OR SIGN IN WITH",
        modifier = Modifier
          .staggeredEntrance(index = 3)
          .padding(horizontal = 16.dp)
      )

      Spacer(modifier = Modifier.height(14.dp))

      GoogleSignInButton(
        onClick = { handleGoogleSignIn() },
        text = if (isGoogleLoading) "Signing in with Google..." else "Sign in with Google",
        enabled = !isLoading && !isGoogleLoading,
        isLoading = isGoogleLoading,
        modifier = Modifier
          .staggeredEntrance(index = 4)
          .widthIn(min = 210.dp, max = 300.dp)
      )

      Spacer(modifier = Modifier.height(20.dp))

      // Footer Navigation to Sign Up
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
          .staggeredEntrance(index = 5)
          .heightIn(min = 48.dp)
          .clip(CircleShape)
          .clickable(onClick = onNavigateToSignUp)
          .padding(horizontal = 16.dp, vertical = 10.dp)
          .testTag("login_to_signup_link")
      ) {
        Text(
          text = "Don't have an account? ",
          fontFamily = AuthLightBlueTokens.FontFamily,
          fontSize = 13.5.sp,
          color = AuthLightBlueTokens.BodySlate
        )
        Text(
          text = "Sign Up",
          fontFamily = AuthLightBlueTokens.FontFamily,
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          color = AuthLightBlueTokens.PrimaryBlueDark
        )
      }

      Spacer(modifier = Modifier.height(4.dp))

      // Terms & Conditions checkbox + clickable link directly below "Don't have an account?"
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 6)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
          modifier = Modifier.fillMaxWidth()
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .clickable(role = Role.Checkbox) {
                termsAccepted = !termsAccepted
                if (termsAccepted) termsError = null
              }
              .testTag("login_terms_checkbox")
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(
                  if (termsAccepted) AuthLightBlueTokens.PrimaryBlue else AuthLightBlueTokens.CardSurface
                )
                .border(
                  width = 1.5.dp,
                  color = when {
                    termsAccepted -> AuthLightBlueTokens.PrimaryBlue
                    termsError != null -> ErrorRed
                    else -> Color(0xFF94A3B8)
                  },
                  shape = RoundedCornerShape(5.dp)
                )
            ) {
              if (termsAccepted) {
                Icon(
                  imageVector = Icons.Default.Check,
                  contentDescription = "Terms and Conditions accepted",
                  tint = Color.White,
                  modifier = Modifier.size(14.dp)
                )
              }
            }
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(8.dp))
              .clickable { showTermsPage = true }
              .padding(horizontal = 6.dp)
              .testTag("login_terms_link")
          ) {
            Text(
              text = "Terms & Conditions",
              fontFamily = AuthLightBlueTokens.FontFamily,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = AuthLightBlueTokens.PrimaryBlueDark,
              textDecoration = TextDecoration.Underline
            )
          }
        }

        if (termsError != null) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = AuthLightBlueTokens.ErrorBg,
            modifier = Modifier
              .padding(horizontal = 8.dp, vertical = 2.dp)
              .testTag("login_terms_error")
          ) {
            Text(
              text = termsError!!,
              fontFamily = AuthLightBlueTokens.FontFamily,
              color = ErrorRed,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
    }

    if (googleAuthDialogMessage != null) {
      AlertDialog(
        onDismissRequest = { googleAuthDialogMessage = null },
        title = {
          Text(
            text = "Google Sign-In",
            fontFamily = AuthLightBlueTokens.FontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
          )
        },
        text = {
          Text(
            text = googleAuthDialogMessage!!,
            fontFamily = AuthLightBlueTokens.FontFamily,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = AuthLightBlueTokens.BodySlate
          )
        },
        confirmButton = {
          Button(
            onClick = { googleAuthDialogMessage = null },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = AuthLightBlueTokens.PrimaryBlue)
          ) {
            Text("Got it", fontFamily = AuthLightBlueTokens.FontFamily)
          }
        }
      )
    }
  }
}

private fun isLikelyNetworkAuthError(message: String): Boolean {
  val lower = message.lowercase()
  return lower.contains("internet") ||
    lower.contains("network") ||
    lower.contains("connection") ||
    lower.contains("offline") ||
    lower.contains("timed out") ||
    lower.contains("timeout")
}

