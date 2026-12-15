package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.data.StorefrontConfigRepository
import com.example.data.firebase.AppError
import com.example.data.firebase.ErrorCategory
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.CartSoftControlBg
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

@Composable
fun NoConnectionLottie(
  modifier: Modifier = Modifier,
  contentDescriptionText: String = "No internet connection",
  testTag: String = "no_connection_lottie"
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
  val compositionResult = rememberLottieComposition(
    LottieCompositionSpec.RawRes(R.raw.no_connection)
  )
  val composition = compositionResult.value
  val animatedProgress by animateLottieCompositionAsState(
    composition = composition,
    iterations = LottieConstants.IterateForever,
    isPlaying = !reduceMotion
  )
  val displayProgress = if (reduceMotion) 0.45f else animatedProgress

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .semantics { contentDescription = contentDescriptionText }
      .testTag(testTag)
  ) {
    if (composition != null) {
      LottieAnimation(
        composition = composition,
        progress = { displayProgress },
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
      )
    } else {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(44.dp)
          .clip(CircleShape)
          .background(CartSoftControlBg)
      ) {
        Icon(
          imageVector = Icons.Default.CloudOff,
          contentDescription = null,
          tint = CartInkPrimary,
          modifier = Modifier.size(22.dp)
        )
      }
    }
  }
}

@Composable
fun AppErrorCard(
  error: AppError,
  onPrimaryAction: (() -> Unit)? = null,
  secondaryActionLabel: String? = null,
  onSecondaryAction: (() -> Unit)? = null,
  showSupportOption: Boolean = false,
  showOfflineAnimation: Boolean = true,
  lottieTestTag: String = "no_connection_lottie",
  cardTestTag: String = "app_error_card",
  primaryActionTestTag: String = "app_error_retry_button",
  modifier: Modifier = Modifier
) {
  var showSupportDialog by remember { mutableStateOf(false) }
  val context = LocalContext.current
  val contactInfo by StorefrontConfigRepository.contactInfoFlow.collectAsState()
  LaunchedEffect(context) {
    StorefrontConfigRepository.initLocalCacheIfNeeded(context)
  }

  val (icon, iconTint, iconBg) = remember(error.category) {
    when (error.category) {
      ErrorCategory.NETWORK -> Triple(Icons.Default.CloudOff, CartInkPrimary, CartSoftControlBg)
      ErrorCategory.PERMISSION, ErrorCategory.AUTHENTICATION ->
        Triple(Icons.Default.Lock, CartInkPrimary, CartSoftControlBg)
      ErrorCategory.CAMERA -> Triple(Icons.Default.CameraAlt, CartInkPrimary, CartSoftControlBg)
      ErrorCategory.QR_VERIFICATION -> Triple(Icons.Default.QrCode2, CartInkPrimary, CartSoftControlBg)
      ErrorCategory.NOT_FOUND -> Triple(Icons.Default.SearchOff, CartInkPrimary, CartSoftControlBg)
      else -> Triple(Icons.Default.ErrorOutline, CartInkPrimary, CartSoftControlBg)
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
      if (error.category == ErrorCategory.NETWORK && showOfflineAnimation) {
        NoConnectionLottie(
          contentDescriptionText = error.title.ifBlank { "No internet connection" },
          testTag = lottieTestTag,
          modifier = Modifier.size(136.dp)
        )
      } else {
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
          Text(
            text = "Phone: ${contactInfo.supportPhone}",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.testTag("support_dialog_phone")
          )
          Text(
            text = "Email: ${contactInfo.supportEmail}",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.testTag("support_dialog_email")
          )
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
  isNetworkError: Boolean = false,
  showOfflineAnimation: Boolean = true,
  lottieTestTag: String = "no_connection_lottie",
  onRetry: (() -> Unit)? = null,
  onDismiss: (() -> Unit)? = null,
  testTag: String = "app_inline_error_banner",
  modifier: Modifier = Modifier
) {
  val showLottie = isNetworkError && showOfflineAnimation

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.06f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag(testTag)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        if (showLottie) {
          NoConnectionLottie(
            contentDescriptionText = title ?: "No internet connection",
            testTag = lottieTestTag,
            modifier = Modifier.size(56.dp)
          )
        } else {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(CartSoftControlBg)
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = CartInkPrimary,
              modifier = Modifier.size(20.dp)
            )
          }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          if (!title.isNullOrBlank()) {
            Text(
              text = title,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = CartInkPrimary
            )
          }
          Text(
            text = message,
            fontSize = 12.5.sp,
            color = CartMutedLabel,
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
            TextButton(
              onClick = onDismiss,
              modifier = Modifier.heightIn(min = 44.dp)
            ) {
              Text("Dismiss", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CartMutedLabel)
            }
          }
          if (onRetry != null) {
            TextButton(
              onClick = onRetry,
              modifier = Modifier.heightIn(min = 44.dp)
            ) {
              Text("Try Again", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CartInkPrimary)
            }
          }
        }
      }
    }
  }
}
