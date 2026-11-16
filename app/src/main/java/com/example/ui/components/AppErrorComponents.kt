package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.firebase.AppError
import com.example.data.firebase.ErrorCategory
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

@Composable
fun AppErrorCard(
  error: AppError,
  onPrimaryAction: (() -> Unit)? = null,
  secondaryActionLabel: String? = null,
  onSecondaryAction: (() -> Unit)? = null,
  showSupportOption: Boolean = false,
  cardTestTag: String = "app_error_card",
  primaryActionTestTag: String = "app_error_retry_button",
  modifier: Modifier = Modifier
) {
  var showSupportDialog by remember { mutableStateOf(false) }

  val (icon, iconTint, iconBg) = remember(error.category) {
    when (error.category) {
      ErrorCategory.NETWORK -> Triple(Icons.Default.CloudOff, Color(0xFFD97706), Color(0xFFFEF3C7))
      ErrorCategory.PERMISSION, ErrorCategory.AUTHENTICATION ->
        Triple(Icons.Default.Lock, ErrorRed, Color(0xFFFEE2E2))
      ErrorCategory.CAMERA -> Triple(Icons.Default.CameraAlt, BrandBlue, Color(0xFFEFF6FF))
      ErrorCategory.QR_VERIFICATION -> Triple(Icons.Default.QrCode2, ErrorRed, Color(0xFFFEE2E2))
      ErrorCategory.NOT_FOUND -> Triple(Icons.Default.SearchOff, Color(0xFFD97706), Color(0xFFFEF3C7))
      else -> Triple(Icons.Default.ErrorOutline, ErrorRed, Color(0xFFFEE2E2))
    }
  }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag(cardTestTag)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(64.dp)
          .clip(CircleShape)
          .background(iconBg)
      ) {
        Icon(
          imageVector = icon,
          contentDescription = error.title,
          tint = iconTint,
          modifier = Modifier.size(30.dp)
        )
      }

      Text(
        text = error.title,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface,
        textAlign = TextAlign.Center
      )

      Text(
        text = error.message,
        fontSize = 13.5.sp,
        color = TextSubdued,
        textAlign = TextAlign.Center,
        lineHeight = 20.sp
      )

      if (onPrimaryAction != null || (secondaryActionLabel != null && onSecondaryAction != null)) {
        Spacer(modifier = Modifier.height(4.dp))
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          if (onPrimaryAction != null) {
            Button(
              onClick = onPrimaryAction,
              shape = RoundedCornerShape(9999.dp),
              colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(primaryActionTestTag)
            ) {
              if (error.canRetry) {
                Icon(
                  imageVector = Icons.Default.Refresh,
                  contentDescription = null,
                  tint = SurfacePure,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
              }
              Text(
                text = error.actionLabel,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = SurfacePure
              )
            }
          }

          if (secondaryActionLabel != null && onSecondaryAction != null) {
            OutlinedButton(
              onClick = onSecondaryAction,
              shape = RoundedCornerShape(9999.dp),
              border = BorderStroke(1.dp, BorderMuted),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
            ) {
              Text(
                text = secondaryActionLabel,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextOnSurface
              )
            }
          }
        }
      }

      if (showSupportOption) {
        TextButton(
          onClick = { showSupportDialog = true },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text(
            text = "Contact Support",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = BrandBlue
          )
        }
      }
    }
  }

  if (showSupportDialog) {
    AlertDialog(
      onDismissRequest = { showSupportDialog = false },
      title = {
        Text("Peter Chapati Support", fontWeight = FontWeight.Bold)
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Need help with your order or account? Reach our team directly:",
            fontSize = 13.sp,
            color = TextSubdued
          )
          Text("Phone: +255 754 000 111", fontSize = 14.sp, fontWeight = FontWeight.Medium)
          Text("Email: support@peterchapati.co.tz", fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
      },
      confirmButton = {
        Button(
          onClick = { showSupportDialog = false },
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue)
        ) {
          Text("Close")
        }
      }
    )
  }
}

@Composable
fun AppInlineErrorBanner(
  message: String,
  title: String? = null,
  icon: ImageVector = Icons.Default.ErrorOutline,
  onRetry: (() -> Unit)? = null,
  onDismiss: (() -> Unit)? = null,
  testTag: String = "app_inline_error_banner",
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color(0xFFFEF2F2),
    border = BorderStroke(1.dp, Color(0xFFFECACA)),
    modifier = modifier
      .fillMaxWidth()
      .testTag(testTag)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = ErrorRed,
          modifier = Modifier
            .padding(top = 2.dp)
            .size(18.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          if (!title.isNullOrBlank()) {
            Text(
              text = title,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF991B1B)
            )
          }
          Text(
            text = message,
            fontSize = 12.5.sp,
            color = Color(0xFFB91C1C),
            lineHeight = 18.sp
          )
        }
      }

      if (onRetry != null || onDismiss != null) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (onDismiss != null) {
            TextButton(onClick = onDismiss) {
              Text("Dismiss", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSubdued)
            }
          }
          if (onRetry != null) {
            TextButton(onClick = onRetry) {
              Text("Try Again", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandBlue)
            }
          }
        }
      }
    }
  }
}
