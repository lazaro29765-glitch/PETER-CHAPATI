package com.example.ui.auth

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mail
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.ErrorRed
import com.example.util.NetworkConnectivityObserver
import kotlinx.coroutines.launch

@Composable
fun ForgotPasswordScreen(
  initialEmail: String = "",
  onBackToLogin: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current

  var email by remember { mutableStateOf(initialEmail) }
  var emailError by remember { mutableStateOf<String?>(null) }
  var isLoading by remember { mutableStateOf(false) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isSuccess by remember { mutableStateOf(false) }
  var isNetworkError by remember { mutableStateOf(false) }
  val isInternetAvailable by NetworkConnectivityObserver.rememberIsInternetAvailable()

  LaunchedEffect(isInternetAvailable) {
    if (isInternetAvailable && isNetworkError) {
      statusMessage = null
      isNetworkError = false
    }
  }

  fun handleSubmit() {
    focusManager.clearFocus()
    val trimmed = email.trim()
    if (trimmed.isEmpty() || !AuthRepository.isValidEmail(trimmed)) {
      emailError = "Please enter a valid email address"
      return
    }
    emailError = null
    if (!NetworkConnectivityObserver.isNetworkAvailable(context)) {
      isSuccess = false
      isNetworkError = true
      statusMessage = "No internet connection. Connect to the internet to send a recovery link."
      return
    }
    isLoading = true
    statusMessage = null
    isNetworkError = false

    coroutineScope.launch {
      val result = AuthRepository.requestPasswordReset(trimmed)
      isLoading = false
      if (result.isSuccess) {
        isSuccess = true
        isNetworkError = false
        statusMessage = "A secure password reset link has been sent to $trimmed. Please check your inbox."
      } else {
        isSuccess = false
        val mapped = AppErrorMapper.fromThrowable(result.exceptionOrNull(), ErrorContext.AUTH)
        isNetworkError = mapped.category == ErrorCategory.NETWORK ||
          !NetworkConnectivityObserver.isNetworkAvailable(context)
        statusMessage = mapped.message
      }
    }
  }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier
      .fillMaxSize()
      .background(brush = AuthLightBlueTokens.SkyGradient)
      .testTag("forgot_password_screen_root")
  ) {
    val forgotScrollState = rememberScrollState()
    ScrollRevealContainer(scrollState = forgotScrollState) { viewportModifier ->
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 520.dp)
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .then(viewportModifier)
        .verticalScroll(forgotScrollState)
        .padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 0),
        horizontalArrangement = Arrangement.Start
      ) {
        AuthTopBackPillButton(
          onClick = onBackToLogin,
          testTag = "forgot_back_button"
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      AuthBrandHeader(
        title = "Reset Password",
        subtitle = "Enter your account email to receive a password recovery link.",
        logoTag = "forgot_logo",
        modifier = Modifier.staggeredEntrance(index = 1)
      )

      Spacer(modifier = Modifier.height(22.dp))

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
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          AuthPillTextField(
            label = "Email Address",
            value = email,
            onValueChange = {
              email = it
              if (emailError != null) emailError = null
            },
            placeholder = "alex@example.com",
            leadingIcon = Icons.Outlined.Mail,
            errorText = emailError,
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.Email,
              imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { handleSubmit() }),
            inputTestTag = "forgot_email_input"
          )

          if (!isInternetAvailable && statusMessage == null) {
            AppInlineErrorBanner(
              title = "No Internet Connection",
              message = "Connect to the internet to send a password reset email.",
              isNetworkError = true,
              testTag = "forgot_offline_banner"
            )
          } else if (statusMessage != null) {
            if (isSuccess) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = AuthLightBlueTokens.SuccessBg,
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  text = statusMessage!!,
                  fontFamily = AuthLightBlueTokens.FontFamily,
                  color = AuthLightBlueTokens.SuccessText,
                  fontSize = 12.5.sp,
                  lineHeight = 18.sp,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
              }
            } else {
              val showNetwork = !isInternetAvailable || isNetworkError
              AppInlineErrorBanner(
                title = if (showNetwork) "No Internet Connection" else null,
                message = statusMessage!!,
                isNetworkError = showNetwork,
                testTag = "forgot_error_banner"
              )
            }
          }

          AuthPillCtaButton(
            text = "Send Recovery Link",
            onClick = { handleSubmit() },
            isLoading = isLoading,
            showArrow = true,
            modifier = Modifier.testTag("send_reset_button")
          )
        }
      }

      Spacer(modifier = Modifier.height(22.dp))

      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .staggeredEntrance(index = 3)
          .heightIn(min = 48.dp)
          .clip(CircleShape)
          .clickable(onClick = onBackToLogin)
          .padding(horizontal = 20.dp, vertical = 10.dp)
          .testTag("back_to_login_link")
      ) {
        Text(
          text = "Back to Sign In",
          fontFamily = AuthLightBlueTokens.FontFamily,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = AuthLightBlueTokens.PrimaryBlueDark
        )
      }
    }
    }
  }
}
