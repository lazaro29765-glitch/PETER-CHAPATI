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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.AuthRepository
import com.example.data.FirebaseAuthResult
import com.example.data.GoogleAuthHelper
import com.example.ui.onboarding.MONARCH_LOGO_URL
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.RoyalBlue
import kotlinx.coroutines.launch

/**
 * Compact, single-screen height Login screen prepared for Firebase Authentication.
 */
@Composable
fun LoginScreen(
  onNavigateToSignUp: () -> Unit,
  onNavigateToForgotPassword: (email: String) -> Unit,
  onAuthSuccess: (email: String, name: String?, phone: String?) -> Unit,
  onBack: () -> Unit,
  initialNotice: String? = null,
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

  var isLoading by remember { mutableStateOf(false) }
  var isGoogleLoading by remember { mutableStateOf(false) }
  var googleAuthDialogMessage by remember { mutableStateOf<String?>(null) }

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

    if (!isValid || isLoading || isGoogleLoading) return

    isLoading = true
    generalError = null
    coroutineScope.launch {
      when (val result = AuthRepository.signInWithEmailAndPassword(context, trimmedEmail, password)) {
        is FirebaseAuthResult.Success -> {
          isLoading = false
          onAuthSuccess(result.email, result.fullName, result.phone)
        }
        is FirebaseAuthResult.Error -> {
          isLoading = false
          generalError = result.message
        }
      }
    }
  }

  fun handleGoogleSignIn() {
    if (isGoogleLoading || isLoading) return
    isGoogleLoading = true
    generalError = null

    coroutineScope.launch {
      when (val result = googleSignInAction?.invoke() ?: GoogleAuthHelper.signInWithGoogle(context)) {
        is GoogleAuthHelper.GoogleAuthResult.Success -> {
          when (val firebaseResult = AuthRepository.signInWithGoogleIdToken(
            context = context,
            idToken = result.idToken,
            fallbackEmail = result.email,
            fallbackName = result.displayName
          )) {
            is FirebaseAuthResult.Success -> {
              isGoogleLoading = false
              onAuthSuccess(firebaseResult.email, firebaseResult.fullName, firebaseResult.phone)
            }
            is FirebaseAuthResult.Error -> {
              isGoogleLoading = false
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
          generalError = result.message
        }
        is GoogleAuthHelper.GoogleAuthResult.Cancelled -> {
          isGoogleLoading = false
        }
      }
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color.White)
      .testTag("login_screen_root")
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        // Top Navigation Bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            shape = CircleShape,
            color = Color(0xFFF9FAFB),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5E7EB)),
            modifier = Modifier.size(36.dp)
          ) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.testTag("login_back_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color(0xFF1F2937),
                modifier = Modifier.size(16.dp)
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFF3F4F6),
            modifier = Modifier.clickable(onClick = onBack)
          ) {
            Text(
              text = "Browse as Guest",
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              color = RoyalBlue,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // PETER CHAPATI Logo
        AsyncImage(
          model = MONARCH_LOGO_URL,
          contentDescription = "Peter Chapati",
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .height(42.dp)
            .align(Alignment.Start)
            .testTag("login_logo")
        )

        // Subtitle
        Text(
          text = "Welcome to Peter Chapati. Sign in to your account.",
          fontSize = 12.5.sp,
          color = Color(0xFF9CA3AF),
          lineHeight = 17.sp,
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Social Auth: Sign In with Google
        GoogleSignInButton(
          onClick = { handleGoogleSignIn() },
          text = if (isGoogleLoading) "Signing in with Google..." else "Sign in with Google",
          modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // OR Divider
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.fillMaxWidth()
        ) {
          HorizontalDivider(color = Color(0xFFE5E7EB))
          Text(
            text = "OR EMAIL",
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF9CA3AF),
            modifier = Modifier
              .background(Color.White)
              .padding(horizontal = 8.dp)
          )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (generalError != null) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xFFFEF2F2),
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 8.dp)
          ) {
            Text(
              text = generalError!!,
              color = ErrorRed,
              fontSize = 12.sp,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
          }
        }

        // 1. Email Address
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Email Address",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF1F2937),
            modifier = Modifier.padding(bottom = 3.dp)
          )
          OutlinedTextField(
            value = email,
            onValueChange = {
              email = it
              if (emailError != null) emailError = null
              if (generalError != null) generalError = null
            },
            placeholder = { Text("yourname@gmail.com", color = Color(0xFF9CA3AF), fontSize = 13.5.sp) },
            isError = emailError != null,
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = Color(0xFFF9FAFB),
              unfocusedContainerColor = Color(0xFFF9FAFB),
              focusedBorderColor = RoyalBlue,
              unfocusedBorderColor = Color.Transparent,
              errorBorderColor = ErrorRed
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 46.dp)
              .testTag("login_email_input")
          )
          if (emailError != null) {
            Text(emailError!!, color = ErrorRed, fontSize = 10.5.sp, modifier = Modifier.padding(top = 2.dp))
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. Password
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Password",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF1F2937),
            modifier = Modifier.padding(bottom = 3.dp)
          )
          OutlinedTextField(
            value = password,
            onValueChange = {
              password = it
              if (passwordError != null) passwordError = null
              if (generalError != null) generalError = null
            },
            placeholder = { Text("Enter your password", color = Color(0xFF9CA3AF), fontSize = 13.5.sp) },
            isError = passwordError != null,
            singleLine = true,
            visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(
                onClick = { isPasswordVisible = !isPasswordVisible },
                modifier = Modifier.size(36.dp)
              ) {
                Icon(
                  imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = if (isPasswordVisible) "Hide password" else "Show password",
                  tint = Color(0xFF9CA3AF),
                  modifier = Modifier.size(18.dp)
                )
              }
            },
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = Color(0xFFF9FAFB),
              unfocusedContainerColor = Color(0xFFF9FAFB),
              focusedBorderColor = RoyalBlue,
              unfocusedBorderColor = Color.Transparent,
              errorBorderColor = ErrorRed
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { handleEmailSignIn() }),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 46.dp)
              .testTag("login_password_input")
          )
          if (passwordError != null) {
            Text(passwordError!!, color = ErrorRed, fontSize = 10.5.sp, modifier = Modifier.padding(top = 2.dp))
          }
        }

        // Forgot Password Link
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          horizontalArrangement = Arrangement.End
        ) {
          Text(
            text = "Forgot Password?",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = RoyalBlue,
            modifier = Modifier
              .clickable { onNavigateToForgotPassword(email.trim()) }
              .padding(4.dp)
              .testTag("login_forgot_password_link")
          )
        }
      }

      // Bottom Action Area
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Button(
          onClick = { handleEmailSignIn() },
          enabled = !isLoading,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = RoyalBlue,
            contentColor = Color.White
          ),
          elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("login_continue_button")
        ) {
          if (isLoading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
          } else {
            Text("Sign In", fontSize = 15.sp, fontWeight = FontWeight.Bold)
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier
            .padding(bottom = 6.dp)
            .clickable(onClick = onNavigateToSignUp)
            .testTag("login_to_signup_link"),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Don't have an account? ",
            fontSize = 13.sp,
            color = Color(0xFF9CA3AF)
          )
          Text(
            text = "Sign Up",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = RoyalBlue
          )
        }
      }
    }

    if (googleAuthDialogMessage != null) {
      androidx.compose.material3.AlertDialog(
        onDismissRequest = { googleAuthDialogMessage = null },
        title = {
          Text("Google Sign-In", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
          Text(googleAuthDialogMessage!!, fontSize = 13.sp, lineHeight = 18.sp, color = Color(0xFF374151))
        },
        confirmButton = {
          Button(
            onClick = { googleAuthDialogMessage = null },
            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
          ) {
            Text("Got it")
          }
        }
      )
    }
  }
}
