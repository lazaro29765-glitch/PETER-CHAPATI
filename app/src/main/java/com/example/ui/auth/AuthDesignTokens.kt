package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CartCanvasLight
import com.example.ui.theme.ErrorRed

/**
 * Unified canvas background tokens scoped to Onboarding and Auth screens.
 */
object AuthLightBlueTokens {
  val SkyTop = CartCanvasLight
  val SkyMiddle = CartCanvasLight
  val SkyBottom = CartCanvasLight
  val SkyGradient = Brush.verticalGradient(
    colors = listOf(SkyTop, SkyMiddle, SkyBottom)
  )

  val PrimaryBlue = Color(0xFF141414)
  val PrimaryBlueDark = Color(0xFF000000)
  val PrimaryCtaGradient = Brush.horizontalGradient(
    colors = listOf(PrimaryBlue, PrimaryBlueDark)
  )

  val TitleSlate = Color(0xFF0F172A)
  val LabelSlate = Color(0xFF1E293B)
  val BodySlate = Color(0xFF475569)
  val MutedSlate = Color(0xFF64748B)
  val TopActionNavy = Color(0xFF141414)

  val InputFill = Color(0xFFF4F4F6)
  val DotInactive = Color(0xFFD1D5DB)
  val CardSurface = Color.White
  val DividerSlate = Color(0xFF94A3B8).copy(alpha = 0.35f)
  val ErrorBg = Color(0xFFFEF2F2)
  val SuccessBg = Color(0xFFECFDF5)
  val SuccessText = Color(0xFF047857)

  val FontFamily = FontFamily(Font(R.font.plus_jakarta_sans))
}

@Composable
fun AuthTopBackPillButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  label: String = "Back",
  compact: Boolean = false,
  testTag: String? = null
) {
  Surface(
    shape = CircleShape,
    color = Color.White,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.06f)),
    modifier = (if (testTag != null) modifier.testTag(testTag) else modifier)
      .heightIn(min = if (compact) 38.dp else 48.dp)
      .clip(CircleShape)
      .clickable(onClick = onClick)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(
        horizontal = if (compact) 12.dp else 14.dp,
        vertical = if (compact) 7.dp else 10.dp
      )
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = label,
        tint = AuthLightBlueTokens.TopActionNavy,
        modifier = Modifier.size(if (compact) 16.dp else 18.dp)
      )
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = label,
        fontFamily = AuthLightBlueTokens.FontFamily,
        fontSize = if (compact) 13.sp else 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = AuthLightBlueTokens.TopActionNavy
      )
    }
  }
}

@Composable
fun AuthBrandHeader(
  title: String,
  subtitle: String? = null,
  logoTag: String = "auth_brand_logo",
  logoHeight: Dp = 84.dp,
  modifier: Modifier = Modifier
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.fillMaxWidth()
  ) {
    Image(
      painter = painterResource(id = R.drawable.onboarding_brand_logo),
      contentDescription = "Peter Chapati",
      contentScale = ContentScale.Fit,
      modifier = Modifier
        .height(logoHeight)
        .testTag(logoTag)
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = title,
      fontFamily = AuthLightBlueTokens.FontFamily,
      fontSize = if (logoHeight < 70.dp) 22.sp else 27.sp,
      fontWeight = FontWeight.Bold,
      color = AuthLightBlueTokens.TitleSlate,
      letterSpacing = 0.5.sp,
      textAlign = TextAlign.Center
    )
    if (!subtitle.isNullOrBlank()) {
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = subtitle,
        fontFamily = AuthLightBlueTokens.FontFamily,
        fontSize = 13.5.sp,
        color = AuthLightBlueTokens.BodySlate,
        textAlign = TextAlign.Center,
        lineHeight = 19.sp
      )
    }
  }
}

@Composable
fun AuthPillCtaButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  isLoading: Boolean = false,
  showArrow: Boolean = true,
  buttonHeight: Dp = 54.dp
) {
  Button(
    onClick = onClick,
    enabled = enabled && !isLoading,
    shape = CircleShape,
    contentPadding = PaddingValues(0.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = Color.Transparent,
      disabledContainerColor = Color.Transparent,
      contentColor = Color.White,
      disabledContentColor = Color.White.copy(alpha = 0.8f)
    ),
    elevation = ButtonDefaults.buttonElevation(
      defaultElevation = 4.dp,
      pressedElevation = 1.dp,
      disabledElevation = 0.dp
    ),
    modifier = modifier
      .fillMaxWidth()
      .height(buttonHeight)
  ) {
    val backgroundBrush = if (enabled && !isLoading) {
      AuthLightBlueTokens.PrimaryCtaGradient
    } else {
      Brush.horizontalGradient(
        colors = listOf(
          AuthLightBlueTokens.PrimaryBlue.copy(alpha = 0.55f),
          AuthLightBlueTokens.PrimaryBlueDark.copy(alpha = 0.55f)
        )
      )
    }
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .fillMaxSize()
        .background(brush = backgroundBrush, shape = CircleShape)
        .padding(horizontal = 24.dp)
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          color = Color.White,
          strokeWidth = 2.5.dp,
          modifier = Modifier
            .size(22.dp)
            .semantics { contentDescription = "Loading" }
            .testTag("auth_button_loading_indicator")
        )
      } else {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          Text(
            text = text,
            fontFamily = AuthLightBlueTokens.FontFamily,
            fontSize = if (buttonHeight < 50.dp) 15.sp else 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.45.sp
          )
          if (showArrow) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = null,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
fun AuthPillTextField(
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  leadingIcon: ImageVector,
  errorText: String? = null,
  helperLabel: String? = null,
  isPasswordField: Boolean = false,
  isPasswordVisible: Boolean = false,
  onTogglePasswordVisibility: (() -> Unit)? = null,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  keyboardActions: KeyboardActions = KeyboardActions.Default,
  compact: Boolean = false,
  inputTestTag: String
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 4.dp, vertical = if (compact) 2.dp else 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = label,
        fontFamily = AuthLightBlueTokens.FontFamily,
        fontSize = if (compact) 11.5.sp else 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.15.sp,
        color = AuthLightBlueTokens.LabelSlate
      )
      if (!helperLabel.isNullOrBlank()) {
        Text(
          text = helperLabel,
          fontFamily = AuthLightBlueTokens.FontFamily,
          fontSize = if (compact) 10.5.sp else 11.5.sp,
          fontWeight = FontWeight.Medium,
          color = AuthLightBlueTokens.MutedSlate
        )
      }
    }

    if (compact) {
      val interactionSource = remember { MutableInteractionSource() }
      val isFocused by interactionSource.collectIsFocusedAsState()
      val containerColor = if (errorText != null) AuthLightBlueTokens.ErrorBg else AuthLightBlueTokens.InputFill
      val borderColor = when {
        errorText != null -> ErrorRed
        isFocused -> AuthLightBlueTokens.PrimaryBlue
        else -> Color.Transparent
      }

      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        interactionSource = interactionSource,
        visualTransformation = if (isPasswordField && !isPasswordVisible) {
          PasswordVisualTransformation()
        } else {
          VisualTransformation.None
        },
        textStyle = TextStyle(
          fontFamily = AuthLightBlueTokens.FontFamily,
          fontSize = 13.5.sp,
          color = AuthLightBlueTokens.TitleSlate
        ),
        cursorBrush = SolidColor(AuthLightBlueTokens.PrimaryBlue),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        decorationBox = { innerTextField ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .height(40.dp)
              .clip(RoundedCornerShape(20.dp))
              .background(containerColor)
              .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(20.dp))
              .padding(start = 14.dp, end = if (isPasswordField) 4.dp else 14.dp)
          ) {
            Icon(
              imageVector = leadingIcon,
              contentDescription = null,
              tint = AuthLightBlueTokens.MutedSlate,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
              contentAlignment = Alignment.CenterStart,
              modifier = Modifier.weight(1f)
            ) {
              if (value.isEmpty()) {
                Text(
                  text = placeholder,
                  fontFamily = AuthLightBlueTokens.FontFamily,
                  fontSize = 13.sp,
                  color = AuthLightBlueTokens.MutedSlate
                )
              }
              innerTextField()
            }
            if (isPasswordField && onTogglePasswordVisibility != null) {
              IconButton(
                onClick = onTogglePasswordVisibility,
                modifier = Modifier.size(38.dp)
              ) {
                Icon(
                  imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = if (isPasswordVisible) "Hide password" else "Show password",
                  tint = AuthLightBlueTokens.MutedSlate,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
          }
        },
        modifier = Modifier
          .fillMaxWidth()
          .testTag(inputTestTag)
      )
    } else {
      OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
          Text(
            text = placeholder,
            fontFamily = AuthLightBlueTokens.FontFamily,
            fontSize = 14.sp,
            color = AuthLightBlueTokens.MutedSlate
          )
        },
        leadingIcon = {
          Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = AuthLightBlueTokens.MutedSlate,
            modifier = Modifier.size(20.dp)
          )
        },
        trailingIcon = if (isPasswordField && onTogglePasswordVisibility != null) {
          {
            IconButton(
              onClick = onTogglePasswordVisibility,
              modifier = Modifier.size(48.dp)
            ) {
              Icon(
                imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = if (isPasswordVisible) "Hide password" else "Show password",
                tint = AuthLightBlueTokens.MutedSlate,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        } else {
          null
        },
        visualTransformation = if (isPasswordField && !isPasswordVisible) {
          PasswordVisualTransformation()
        } else {
          VisualTransformation.None
        },
        isError = errorText != null,
        singleLine = true,
        textStyle = TextStyle(
          fontFamily = AuthLightBlueTokens.FontFamily,
          fontSize = 14.5.sp,
          color = AuthLightBlueTokens.TitleSlate
        ),
        shape = RoundedCornerShape(24.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = AuthLightBlueTokens.InputFill,
          unfocusedContainerColor = AuthLightBlueTokens.InputFill,
          errorContainerColor = AuthLightBlueTokens.ErrorBg,
          focusedBorderColor = AuthLightBlueTokens.PrimaryBlue,
          unfocusedBorderColor = Color.Transparent,
          errorBorderColor = ErrorRed,
          focusedTextColor = AuthLightBlueTokens.TitleSlate,
          unfocusedTextColor = AuthLightBlueTokens.TitleSlate,
          cursorColor = AuthLightBlueTokens.PrimaryBlue
        ),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 52.dp)
          .testTag(inputTestTag)
      )
    }

    if (!errorText.isNullOrBlank()) {
      Text(
        text = errorText,
        fontFamily = AuthLightBlueTokens.FontFamily,
        color = ErrorRed,
        fontSize = 11.sp,
        modifier = Modifier.padding(start = 10.dp, top = 2.dp)
      )
    }
  }
}

@Composable
fun AuthDividerLabel(
  text: String,
  modifier: Modifier = Modifier
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
    modifier = modifier.fillMaxWidth()
  ) {
    Box(
      modifier = Modifier
        .weight(1f)
        .height(1.dp)
        .background(AuthLightBlueTokens.DividerSlate)
    )
    Text(
      text = text,
      fontFamily = AuthLightBlueTokens.FontFamily,
      fontSize = 10.5.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = 1.1.sp,
      color = AuthLightBlueTokens.BodySlate,
      modifier = Modifier.padding(horizontal = 10.dp)
    )
    Box(
      modifier = Modifier
        .weight(1f)
        .height(1.dp)
        .background(AuthLightBlueTokens.DividerSlate)
    )
  }
}

@Composable
fun AuthLegalPolicyDialog(
  title: String,
  body: String,
  onDismiss: () -> Unit
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = title,
        fontFamily = AuthLightBlueTokens.FontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        color = AuthLightBlueTokens.TitleSlate
      )
    },
    text = {
      Text(
        text = body,
        fontFamily = AuthLightBlueTokens.FontFamily,
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
        color = AuthLightBlueTokens.BodySlate
      )
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = AuthLightBlueTokens.PrimaryBlue)
      ) {
        Text(
          text = "Close",
          fontFamily = AuthLightBlueTokens.FontFamily,
          fontWeight = FontWeight.SemiBold
        )
      }
    }
  )
}
