package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GoogleLogoIcon(modifier: Modifier = Modifier.size(20.dp)) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    val sx = w / 24f
    val sy = h / 24f

    // 1. Blue quadrant (#4285F4)
    val bluePath = Path().apply {
      moveTo(23.745f * sx, 12.27f * sy)
      cubicTo(23.745f * sx, 11.57f * sy, 23.685f * sx, 10.87f * sy, 23.555f * sx, 10.2f * sy)
      lineTo(12f * sx, 10.2f * sy)
      lineTo(12f * sx, 14.71f * sy)
      lineTo(18.6f * sx, 14.71f * sy)
      cubicTo(18.31f * sx, 16.23f * sy, 17.46f * sx, 17.53f * sy, 16.2f * sx, 18.39f * sy)
      lineTo(16.2f * sx, 21.44f * sy)
      lineTo(20.08f * sx, 21.44f * sy)
      cubicTo(22.35f * sx, 19.35f * sy, 23.745f * sx, 16.27f * sy, 23.745f * sx, 12.27f * sy)
      close()
    }
    drawPath(bluePath, color = Color(0xFF4285F4), style = Fill)

    // 2. Green quadrant (#34A853)
    val greenPath = Path().apply {
      moveTo(12f * sx, 24f * sy)
      cubicTo(15.24f * sx, 24f * sy, 17.95f * sx, 22.92f * sy, 19.93f * sx, 21.09f * sy)
      lineTo(16.05f * sx, 18.04f * sy)
      cubicTo(14.97f * sx, 18.76f * sy, 13.6f * sx, 19.2f * sy, 12f * sx, 19.2f * sy)
      cubicTo(8.88f * sx, 19.2f * sy, 6.23f * sx, 17.1f * sy, 5.28f * sx, 14.27f * sy)
      lineTo(1.25f * sx, 14.27f * sy)
      lineTo(1.25f * sx, 17.42f * sy)
      cubicTo(3.26f * sx, 21.36f * sy, 7.34f * sx, 24f * sy, 12f * sx, 24f * sy)
      close()
    }
    drawPath(greenPath, color = Color(0xFF34A853), style = Fill)

    // 3. Yellow quadrant (#FBBC05)
    val yellowPath = Path().apply {
      moveTo(5.28f * sx, 14.27f * sy)
      cubicTo(5.03f * sx, 13.55f * sy, 4.9f * sx, 12.78f * sy, 4.9f * sx, 12f * sy)
      cubicTo(4.9f * sx, 11.22f * sy, 5.03f * sx, 10.45f * sy, 5.28f * sx, 9.73f * sy)
      lineTo(5.28f * sx, 6.58f * sy)
      lineTo(1.25f * sx, 6.58f * sy)
      cubicTo(0.45f * sx, 8.18f * sy, 0f, 9.98f * sy, 0f, 12f * sy)
      cubicTo(0f, 14.02f * sy, 0.45f * sx, 15.82f * sy, 1.25f * sx, 17.42f * sy)
      lineTo(5.28f * sx, 14.27f * sy)
      close()
    }
    drawPath(yellowPath, color = Color(0xFFFBBC05), style = Fill)

    // 4. Red quadrant (#EA4335)
    val redPath = Path().apply {
      moveTo(12f * sx, 4.75f * sy)
      cubicTo(13.77f * sx, 4.75f * sy, 15.35f * sx, 5.36f * sy, 16.6f * sx, 6.55f * sy)
      lineTo(20.02f * sx, 3.13f * sy)
      cubicTo(17.95f * sx, 1.19f * sy, 15.24f * sx, 0f, 12f * sx, 0f)
      cubicTo(7.34f * sx, 0f, 3.26f * sx, 2.64f * sy, 1.25f * sx, 6.58f * sy)
      lineTo(5.28f * sx, 9.73f * sy)
      cubicTo(6.23f * sx, 6.9f * sy, 8.88f * sx, 4.75f * sy, 12f * sx, 4.75f * sy)
      close()
    }
    drawPath(redPath, color = Color(0xFFEA4335), style = Fill)
  }
}

@Composable
fun GoogleSignInButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  text: String = "Google",
  enabled: Boolean = true,
  isLoading: Boolean = false,
  buttonHeight: androidx.compose.ui.unit.Dp = 50.dp
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    shape = CircleShape,
    colors = ButtonDefaults.buttonColors(
      containerColor = Color.White,
      contentColor = AuthLightBlueTokens.TitleSlate,
      disabledContainerColor = Color.White.copy(alpha = 0.7f),
      disabledContentColor = AuthLightBlueTokens.MutedSlate
    ),
    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
    elevation = ButtonDefaults.buttonElevation(
      defaultElevation = 3.dp,
      pressedElevation = 1.dp
    ),
    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
    modifier = modifier
      .height(buttonHeight)
      .testTag("google_auth_button")
  ) {
    Row(
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          color = AuthLightBlueTokens.PrimaryBlue,
          strokeWidth = 2.2.dp,
          modifier = Modifier
            .size(18.dp)
            .semantics { contentDescription = "Connecting to Google" }
            .testTag("google_button_loading_indicator")
        )
      } else {
        GoogleLogoIcon(modifier = Modifier.size(18.dp))
      }
      Spacer(modifier = Modifier.width(10.dp))
      Text(
        text = text,
        fontFamily = AuthLightBlueTokens.FontFamily,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        color = AuthLightBlueTokens.LabelSlate
      )
    }
  }
}
