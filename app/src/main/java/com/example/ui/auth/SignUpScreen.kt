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
import androidx.compose.ui.text.style.TextAlign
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
 * Compact, single-screen height Sign-Up screen prepared for Firebase Authentication.
 */
@Composable
fun SignUpScreen(
  onNavigateToLogin: () -> Unit,
  onAuthSuccess: (email: String, fullName: String?, phone: String?) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  googleSignInAction: (suspend () -> GoogleAuthHelper.GoogleAuthResult)? = null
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

  var nameError by remember { mutableStateOf<String?>(null) }
  var emailError by remember { mutableStateOf<String?>(null) }
  var passwordError by remember { mutableStateOf<String?>(null) }
  var confirmError by remember { mutableStateOf<String?>(null) }
  var generalError by remember { mutableStateOf<String?>(null) }

  var isLoading by remember { mutableStateOf(false) }
  var isGoogleLoading by remember { mutableStateOf(false) }
  var googleAuthDialogMessage by remember { mutableStateOf<String?>(null) }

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

    if (!isValid || isLoading || isGoogleLoading) return

    isLoading = true
    generalError = null
    coroutineScope.launch {
      when (val result = AuthRepository.registerWithEmailAndPassword(context, trimmedName, trimmedEmail, password)) {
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

  fun handleGoogleSignUp() {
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
      .testTag("signup_screen_root")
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
        // Top Bar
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
              modifier = Modifier.testTag("signup_back_button")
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

        Spacer(modifier = Modifier.height(8.dp))

        // PETER CHAPATI Logo
        AsyncImage(
          model = MONARCH_LOGO_URL,
          contentDescription = "Peter Chapati",
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .height(40.dp)
            .align(Alignment.Start)
            .testTag("signup_logo")
        )

        Text(
          text = "Create your account to order and reserve fresh meals.",
          fontSize = 12.sp,
          color = Color(0xFF9CA3AF),
          lineHeight = 16.sp,
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Google Sign Up Button
        GoogleSignInButton(
          onClick = { handleGoogleSignUp() },
          text = if (isGoogleLoading) "Connecting to Google..." else "Sign up with Google",
          modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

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

        Spacer(modifier = Modifier.height(8.dp))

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

        // 1. Full Name
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Full Name",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF1F2937),
            modifier = Modifier.padding(bottom = 2.dp)
          )
          OutlinedTextField(
            value = fullName,
            onValueChange = {
              fullName = it
              if (nameError != null) nameError = null
              if (generalError != null) generalError = null
            },
            placeholder = { Text("Peter Mushi", color = Color(0xFF9CA3AF), fontSize = 13.sp) },
            isError = nameError != null,
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = Color(0xFFF9FAFB),
              unfocusedContainerColor = Color(0xFFF9FAFB),
              focusedBorderColor = RoyalBlue,
              unfocusedBorderColor = Color.Transparent,
              errorBorderColor = ErrorRed
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 44.dp)
              .testTag("signup_fullname_input")
          )
          if (nameError != null) {
            Text(nameError!!, color = ErrorRed, fontSize = 10.sp, modifier = Modifier.padding(top = 1.dp))
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 2. Email Address
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Email Address",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF1F2937),
            modifier = Modifier.padding(bottom = 2.dp)
          )
          OutlinedTextField(
            value = email,
            onValueChange = {
              email = it
              if (emailError != null) emailError = null
              if (generalError != null) generalError = null
            },
            placeholder = { Text("yourname@gmail.com", color = Color(0xFF9CA3AF), fontSize = 13.sp) },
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
              .heightIn(min = 44.dp)
              .testTag("signup_email_input")
          )
          if (emailError != null) {
            Text(emailError!!, color = ErrorRed, fontSize = 10.sp, modifier = Modifier.padding(top = 1.dp))
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 3. Password
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Password",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF1F2937),
            modifier = Modifier.padding(bottom = 2.dp)
          )
          OutlinedTextField(
            value = password,
            onValueChange = {
              password = it
              if (passwordError != null) passwordError = null
              if (generalError != null) generalError = null
            },
            placeholder = { Text("Min 8 chars, letters & numbers", color = Color(0xFF9CA3AF), fontSize = 13.sp) },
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
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 44.dp)
              .testTag("signup_password_input")
          )
          if (passwordError != null) {
            Text(passwordError!!, color = ErrorRed, fontSize = 10.sp, modifier = Modifier.padding(top = 1.dp))
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 4. Confirm Password
        Column(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "Confirm Password",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF1F2937),
            modifier = Modifier.padding(bottom = 2.dp)
          )
          OutlinedTextField(
            value = confirmPassword,
            onValueChange = {
              confirmPassword = it
              if (confirmError != null) confirmError = null
              if (generalError != null) generalError = null
            },
            placeholder = { Text("Re-enter password", color = Color(0xFF9CA3AF), fontSize = 13.sp) },
            isError = confirmError != null,
            singleLine = true,
            visualTransformation = if (isConfirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(
                onClick = { isConfirmVisible = !isConfirmVisible },
                modifier = Modifier.size(36.dp)
              ) {
                Icon(
                  imageVector = if (isConfirmVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = if (isConfirmVisible) "Hide password" else "Show password",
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
            keyboardActions = KeyboardActions(onDone = { handleEmailSignUp() }),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 44.dp)
              .testTag("signup_confirm_password_input")
          )
          if (confirmError != null) {
            Text(confirmError!!, color = ErrorRed, fontSize = 10.sp, modifier = Modifier.padding(top = 1.dp))
          }
        }
      }

      // Bottom Area: Submit Button, Terms & Login Link
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Button(
          onClick = { handleEmailSignUp() },
          enabled = !isLoading,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = RoyalBlue,
            contentColor = Color.White
          ),
          elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .testTag("signup_submit_button")
        ) {
          if (isLoading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
          } else {
            Text("Create Account", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text = "By signing up, you agree to Peter Chapati Terms & Privacy Policy.",
          fontSize = 10.5.sp,
          color = Color(0xFF9CA3AF),
          textAlign = TextAlign.Center,
          lineHeight = 14.sp,
          modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
          modifier = Modifier
            .padding(bottom = 6.dp)
            .clickable(onClick = onNavigateToLogin)
            .testTag("signup_to_login_link"),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Already have an account? ",
            fontSize = 12.5.sp,
            color = Color(0xFF6B7280)
          )
          Text(
            text = "Login",
            fontSize = 12.5.sp,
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
          Text("Google Sign-Up", fontWeight = FontWeight.Bold, fontSize = 18.sp)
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
