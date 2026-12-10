package com.example.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.FirebaseAuthResult
import com.example.data.GoogleAuthHelper
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.ErrorRed
import com.example.util.NetworkConnectivityObserver
import kotlinx.coroutines.launch

/**
 * Single-screen Light Blue Card Sign-Up view backed by real Firebase Authentication and Firestore profiles.
 */
@Composable
fun SignUpScreen(
  onNavigateToLogin: () -> Unit,
  onAuthSuccess: (email: String, fullName: String?, phone: String?, role: String) -> Unit,
  onBack: () -> Unit,
  allowGuestBrowse: Boolean = false,
  modifier: Modifier = Modifier,
  googleSignInAction: (suspend () -> GoogleAuthHelper.GoogleAuthResult)? = null,
  signUpAction: (suspend (fullName: String, email: String, password: String) -> FirebaseAuthResult)? = null
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current

  var fullName by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var isPasswordVisible by remember { mutableStateOf(false) }
  var isConfirmVisible by remember { mutableStateOf(false) }
  var termsAccepted by remember { mutableStateOf(true) }

  var nameError by remember { mutableStateOf<String?>(null) }
  var emailError by remember { mutableStateOf<String?>(null) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var confirmError by remember { mutableStateOf<String?>(null) }
  var termsError by remember { mutableStateOf<String?>(null) }
  var generalError by remember { mutableStateOf<String?>(null) }
  var isNetworkError by remember { mutableStateOf(false) }
  val isInternetAvailable by NetworkConnectivityObserver.rememberIsInternetAvailable()

  var isLoading by remember { mutableStateOf(false) }
  var isGoogleLoading by remember { mutableStateOf(false) }
  var googleAuthDialogMessage by remember { mutableStateOf<String?>(null) }
  var activeLegalDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
  val scrollState = rememberScrollState()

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

  fun handleEmailSignUp() {
    focusManager.clearFocus()
    var isValid = true

    val trimmedName = fullName.trim()
    if (trimmedName.isEmpty()) {
      nameError = "Please enter your full name"
      isValid = false
    } else {
      nameError = null
    }

    val trimmedEmail = email.trim()
    if (trimmedEmail.isEmpty() || !AuthRepository.isValidEmail(trimmedEmail)) {
      emailError = "Please enter a valid email address"
      isValid = false
    } else {
      emailError = null
    }

    val strengthError = AuthRepository.validatePasswordStrength(password)
    if (strengthError != null) {
      passwordError = strengthError
      isValid = false
    } else {
      passwordError = null
    }

    if (confirmPassword != password) {
      confirmError = "Passwords do not match"
      isValid = false
    } else {
      confirmError = null
    }

    if (!termsAccepted) {
      termsError = "Please agree to the Terms of Service and Privacy Policy"
      isValid = false
    } else {
      termsError = null
    }

    if (!isValid || isLoading || isGoogleLoading) return

    if (!NetworkConnectivityObserver.isNetworkAvailable(context)) {
      isNetworkError = true
      generalError = "No internet connection. Connect to the internet to create your account."
      return
    }

    isLoading = true
    generalError = null
    isNetworkError = false
    coroutineScope.launch {
      val result = signUpAction?.invoke(trimmedName, trimmedEmail, password)
        ?: AuthRepository.registerWithEmailAndPassword(context, trimmedName, trimmedEmail, password)
      when (result) {
        is FirebaseAuthResult.Success -> {
          isLoading = false
          onAuthSuccess(result.email, result.fullName, result.phone, result.role)
        }
        is FirebaseAuthResult.Error -> {
          isLoading = false
          val lower = result.message.lowercase()
          isNetworkError = lower.contains("internet") ||
            lower.contains("network") ||
            lower.contains("connection") ||
            lower.contains("offline") ||
            !NetworkConnectivityObserver.isNetworkAvailable(context)
          generalError = result.message
        }
      }
    }
  }

  fun handleGoogleSignUp() {
    if (isGoogleLoading || isLoading) return
    if (!termsAccepted) {
      termsError = "Please agree to the Terms of Service and Privacy Policy"
      return
    }
    if (!NetworkConnectivityObserver.isNetworkAvailable(context)) {
      isNetworkError = true
      generalError = "No internet connection. Connect to the internet to sign up with Google."
      return
    }
    termsError = null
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
              val lower = firebaseResult.message.lowercase()
              isNetworkError = lower.contains("internet") ||
                lower.contains("network") ||
                lower.contains("connection") ||
                lower.contains("offline") ||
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
          val lower = result.message.lowercase()
          isNetworkError = lower.contains("internet") ||
            lower.contains("network") ||
            lower.contains("connection") ||
            lower.contains("offline") ||
            !NetworkConnectivityObserver.isNetworkAvailable(context)
          generalError = result.message
        }
        is GoogleAuthHelper.GoogleAuthResult.Cancelled -> {
          isGoogleLoading = false
        }
      }
    }
  }

  val termsLinkStyles = TextLinkStyles(
    style = SpanStyle(
      color = AuthLightBlueTokens.PrimaryBlueDark,
      fontWeight = FontWeight.SemiBold,
      textDecoration = TextDecoration.Underline
    )
  )

  val termsAnnotatedText = buildAnnotatedString {
    append("I agree to ")
    withLink(
      LinkAnnotation.Clickable(
        tag = "terms",
        styles = termsLinkStyles,
        linkInteractionListener = {
          activeLegalDialog = "Terms of Service" to
            "By creating a Peter Chapati account, you agree to provide accurate delivery details, place authentic orders, and comply with standard store pickup and delivery guidelines."
        }
      )
    ) {
      append("Terms of Service")
    }
    append(" & ")
    withLink(
      LinkAnnotation.Clickable(
        tag = "privacy",
        styles = termsLinkStyles,
        linkInteractionListener = {
          activeLegalDialog = "Privacy Policy" to
            "Peter Chapati uses your name, email address, delivery location, and order history solely to fulfill food orders and keep your account secure in Firebase."
        }
      )
    ) {
      append("Privacy Policy")
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(brush = AuthLightBlueTokens.SkyGradient)
      .testTag("signup_screen_root")
  ) {
    BoxWithConstraints(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
      val viewportHeight = maxHeight

      ScrollRevealContainer(scrollState = scrollState) { viewportModifier ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .fillMaxSize()
            .then(viewportModifier)
            .verticalScroll(scrollState)
        ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceEvenly,
          modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .heightIn(min = viewportHeight)
            .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
          // 1. Safe-zone Header Group: Back button top-left, Logo & Title cleanly below camera cutout
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = 0)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              AuthTopBackPillButton(
                onClick = onBack,
                compact = true,
                testTag = "signup_back_button"
              )

              if (allowGuestBrowse) {
                Surface(
                  shape = CircleShape,
                  color = Color.White.copy(alpha = 0.72f),
                  modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .testTag("signup_browse_guest_button")
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                  ) {
                    Text(
                      text = "Browse as Guest",
                      fontFamily = AuthLightBlueTokens.FontFamily,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = AuthLightBlueTokens.PrimaryBlueDark
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(4.dp))

            AuthBrandHeader(
              title = "Create Account",
              logoTag = "signup_logo",
              logoHeight = 62.dp
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          // 2. Centered White Rounded Card Form
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = AuthLightBlueTokens.CardSurface,
            shadowElevation = 9.dp,
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = 1)
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
          if (!isInternetAvailable || generalError != null) {
            val showNetwork = !isInternetAvailable || isNetworkError
            if (showNetwork) {
              AppInlineErrorBanner(
                title = "No Internet Connection",
                message = generalError ?: "Connect to the internet to create an account.",
                isNetworkError = true,
                onDismiss = if (generalError != null) {
                  {
                    generalError = null
                    isNetworkError = false
                  }
                } else {
                  null
                },
                testTag = "signup_offline_banner"
              )
            } else {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = AuthLightBlueTokens.ErrorBg,
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = generalError!!,
                  fontFamily = AuthLightBlueTokens.FontFamily,
                  color = ErrorRed,
                  fontSize = 12.sp,
                  lineHeight = 16.sp,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
              }
            }
          }

          AuthPillTextField(
            label = "Full Name",
            value = fullName,
            onValueChange = {
              fullName = it
              if (nameError != null) nameError = null
              if (generalError != null) generalError = null
            },
            placeholder = "e.g. Alex Morgan",
            leadingIcon = Icons.Outlined.Person,
            errorText = nameError,
            compact = true,
            keyboardOptions = KeyboardOptions(
              capitalization = KeyboardCapitalization.Words,
              imeAction = ImeAction.Next
            ),
            inputTestTag = "signup_fullname_input"
          )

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
            compact = true,
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Email,
              imeAction = ImeAction.Next
            ),
            inputTestTag = "signup_email_input"
          )

          AuthPillTextField(
            label = "Password",
            value = password,
            onValueChange = {
              password = it
              if (passwordError != null) passwordError = null
              if (generalError != null) generalError = null
            },
            placeholder = "Create a strong password",
            helperLabel = "Min. 8 characters",
            leadingIcon = Icons.Outlined.Lock,
            errorText = passwordError,
            compact = true,
            isPasswordField = true,
            isPasswordVisible = isPasswordVisible,
            onTogglePasswordVisibility = { isPasswordVisible = !isPasswordVisible },
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Next
            ),
            inputTestTag = "signup_password_input"
          )

          AuthPillTextField(
            label = "Confirm Password",
            value = confirmPassword,
            onValueChange = {
              confirmPassword = it
              if (confirmError != null) confirmError = null
              if (generalError != null) generalError = null
            },
            placeholder = "Re-enter password",
            leadingIcon = Icons.Outlined.Lock,
            errorText = confirmError,
            compact = true,
            isPasswordField = true,
            isPasswordVisible = isConfirmVisible,
            onTogglePasswordVisibility = { isConfirmVisible = !isConfirmVisible },
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Password,
              imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { handleEmailSignUp() }),
            inputTestTag = "signup_confirm_password_input"
          )

          // Single-line Terms of Service & Privacy Policy row
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 1.dp)
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .clickable(role = Role.Checkbox) {
                    termsAccepted = !termsAccepted
                    if (termsAccepted) termsError = null
                  }
                  .testTag("signup_terms_checkbox")
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(17.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                      if (termsAccepted) AuthLightBlueTokens.PrimaryBlue else AuthLightBlueTokens.InputFill
                    )
                    .border(
                      width = 1.dp,
                      color = if (termsAccepted) AuthLightBlueTokens.PrimaryBlue else Color(0xFFCBD5E1),
                      shape = RoundedCornerShape(5.dp)
                    )
                ) {
                  if (termsAccepted) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = "Terms accepted",
                      tint = Color.White,
                      modifier = Modifier.size(12.dp)
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.width(3.dp))

              Text(
                text = termsAnnotatedText,
                fontFamily = AuthLightBlueTokens.FontFamily,
                fontSize = 10.sp,
                color = AuthLightBlueTokens.BodySlate,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                  .weight(1f)
                  .testTag("signup_terms_text")
              )
            }

            if (termsError != null) {
              Text(
                text = termsError!!,
                fontFamily = AuthLightBlueTokens.FontFamily,
                color = ErrorRed,
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 8.dp, top = 2.dp)
              )
            }
          }

          // Primary Ocean-Blue Pill CTA
          AuthPillCtaButton(
            text = "Create Account",
            onClick = { handleEmailSignUp() },
            enabled = !isGoogleLoading,
            isLoading = isLoading,
            showArrow = true,
            buttonHeight = 44.dp,
            modifier = Modifier.testTag("signup_submit_button")
          )
        }
      }

          Spacer(modifier = Modifier.height(10.dp))

          // 3. Divider, Social Auth & Log In Footer balanced cleanly in lower safe zone
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = 2)
          ) {
            AuthDividerLabel(
              text = "OR SIGN UP WITH",
              modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            GoogleSignInButton(
              onClick = { handleGoogleSignUp() },
              text = if (isGoogleLoading) "Connecting to Google..." else "Sign up with Google",
              enabled = !isLoading && !isGoogleLoading,
              isLoading = isGoogleLoading,
              buttonHeight = 46.dp,
              modifier = Modifier
                .fillMaxWidth(0.8f)
                .widthIn(min = 210.dp, max = 300.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Footer Navigation to Log In
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier = Modifier
                .heightIn(min = 38.dp)
                .clip(CircleShape)
                .clickable(onClick = onNavigateToLogin)
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("signup_to_login_link")
            ) {
              Text(
                text = "Already have an account? ",
                fontFamily = AuthLightBlueTokens.FontFamily,
                fontSize = 13.5.sp,
                color = AuthLightBlueTokens.BodySlate
              )
              Text(
                text = "Log In",
                fontFamily = AuthLightBlueTokens.FontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = AuthLightBlueTokens.PrimaryBlueDark
              )
            }
          }
        }
      }
      }
    }

    if (googleAuthDialogMessage != null) {
      AlertDialog(
        onDismissRequest = { googleAuthDialogMessage = null },
        title = {
          Text(
            text = "Google Sign-Up",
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

    if (activeLegalDialog != null) {
      AuthLegalPolicyDialog(
        title = activeLegalDialog!!.first,
        body = activeLegalDialog!!.second,
        onDismiss = { activeLegalDialog = null }
      )
    }
  }
}
