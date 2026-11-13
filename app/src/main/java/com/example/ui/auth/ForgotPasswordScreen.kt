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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.RoyalBlue
import kotlinx.coroutines.launch

@Composable
fun ForgotPasswordScreen(
  initialEmail: String = "",
  onBackToLogin: () -> Unit,
  modifier: Modifier = Modifier
) {
  val coroutineScope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current

  var email by remember { mutableStateOf(initialEmail) }
  var emailError by remember { mutableStateOf<String?>(null) }
  var isLoading by remember { mutableStateOf(false) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var isSuccess by remember { mutableStateOf(false) }

  fun handleSubmit() {
    focusManager.clearFocus()
    val trimmed = email.trim()
    if (trimmed.isEmpty() || !AuthRepository.isValidEmail(trimmed)) {
      emailError = "Please enter a valid email address"
      return
    }
    emailError = null
    isLoading = true
    statusMessage = null

    coroutineScope.launch {
      val result = AuthRepository.requestPasswordReset(trimmed)
      isLoading = false
      if (result.isSuccess) {
        isSuccess = true
        statusMessage = "A secure password reset link has been sent to $trimmed. Please check your inbox."
      } else {
        isSuccess = false
        statusMessage = result.exceptionOrNull()?.message
          ?: result.exceptionOrNull()?.localizedMessage
          ?: "Failed to send reset email. Please try again."
      }
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color.White)
      .testTag("forgot_password_screen_root")
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.Start,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Back Button
        Surface(
          shape = CircleShape,
          color = Color(0xFFF9FAFB),
          border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5E7EB)),
          modifier = Modifier.size(38.dp)
        ) {
          IconButton(
            onClick = onBackToLogin,
            modifier = Modifier.testTag("forgot_back_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = Color(0xFF1F2937),
              modifier = Modifier.size(18.dp)
            )
          }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
          text = "Reset Password",
          fontSize = 24.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF111827)
        )

        Text(
          text = "Enter your account email to receive a password recovery link.",
          fontSize = 13.sp,
          color = Color(0xFF6B7280),
          lineHeight = 18.sp,
          modifier = Modifier.padding(top = 6.dp, bottom = 24.dp)
        )

        Text(
          text = "Email Address",
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          color = Color(0xFF1F2937),
          modifier = Modifier.padding(bottom = 4.dp)
        )

        OutlinedTextField(
          value = email,
          onValueChange = {
            email = it
            if (emailError != null) emailError = null
          },
          placeholder = { Text("yourname@gmail.com", color = Color(0xFF9CA3AF), fontSize = 14.sp) },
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
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { handleSubmit() }),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("forgot_email_input")
        )

        if (emailError != null) {
          Text(emailError!!, color = ErrorRed, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }

        if (statusMessage != null) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isSuccess) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 16.dp)
          ) {
            Text(
              text = statusMessage!!,
              color = if (isSuccess) Color(0xFF047857) else ErrorRed,
              fontSize = 12.5.sp,
              lineHeight = 17.sp,
              modifier = Modifier.padding(12.dp)
            )
          }
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Button(
          onClick = { handleSubmit() },
          enabled = !isLoading,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = RoyalBlue,
            contentColor = Color.White
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("send_reset_button")
        ) {
          if (isLoading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
          } else {
            Text("Send Recovery Link", fontSize = 15.sp, fontWeight = FontWeight.Bold)
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
          text = "Back to Sign In",
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = RoyalBlue,
          modifier = Modifier
            .clickable(onClick = onBackToLogin)
            .padding(8.dp)
            .testTag("back_to_login_link")
        )
      }
    }
  }
}
