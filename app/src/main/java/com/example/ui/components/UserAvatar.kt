package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.ui.theme.BrandBlue

object UserAvatarUtils {
  private val SPLIT_REGEX = Regex("[\\s_.-]+")

  /**
   * Builds 1-2 uppercase initials from a display name.
   * Examples:
   * - "lazaro benitho" -> "LB"
   * - "Peter John Chapati" -> "PC"
   * - "Lazaro" -> "L"
   */
  fun extractInitials(name: String?): String {
    val trimmed = name?.trim().orEmpty()
    if (trimmed.isEmpty()) return "U"

    val tokens = trimmed.split(SPLIT_REGEX).mapNotNull { token ->
      token.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()
    }

    return when {
      tokens.isEmpty() -> "U"
      tokens.size == 1 -> tokens.first().toString()
      else -> "${tokens.first()}${tokens.last()}"
    }
  }
}

/**
 * Circular user profile avatar.
 * Renders the user's Google Account profile photo when available, or clean uppercase
 * name initials (e.g., "lazaro benitho" -> "LB") while loading, offline, or for email accounts.
 */
@Composable
fun UserAvatar(
  name: String,
  photoUrl: String?,
  modifier: Modifier = Modifier,
  size: Dp = 52.dp,
  fontSize: TextUnit = TextUnit.Unspecified,
  showBorder: Boolean = true,
  contentDescription: String? = null
) {
  val context = LocalContext.current
  val cleanPhotoUrl = remember(photoUrl) { photoUrl?.trim()?.takeIf { it.isNotBlank() } }
  val initials = remember(name) { UserAvatarUtils.extractInitials(name) }
  val resolvedFontSize = remember(fontSize, size, initials) {
    if (fontSize != TextUnit.Unspecified) {
      fontSize
    } else {
      val factor = if (initials.length == 1) 0.42f else 0.36f
      (size.value * factor).sp
    }
  }

  var loadFailed by remember(cleanPhotoUrl) { mutableStateOf(false) }
  var isLoaded by remember(cleanPhotoUrl) { mutableStateOf(false) }

  val imageRequest = remember(cleanPhotoUrl, context) {
    cleanPhotoUrl?.let { url ->
      ImageRequest.Builder(context)
        .data(url)
        .crossfade(150)
        .precision(Precision.INEXACT)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .build()
    }
  }

  val hasRenderablePhoto = imageRequest != null && !loadFailed

  Surface(
    shape = CircleShape,
    color = BrandBlue.copy(alpha = 0.12f),
    border = if (showBorder) BorderStroke(1.dp, BrandBlue.copy(alpha = 0.25f)) else null,
    modifier = modifier
      .size(size)
      .clip(CircleShape)
      .semantics(mergeDescendants = true) {}
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .fillMaxSize()
        .background(BrandBlue.copy(alpha = 0.08f))
    ) {
      if (!hasRenderablePhoto || !isLoaded) {
        Text(
          text = initials,
          fontSize = resolvedFontSize,
          fontWeight = FontWeight.Bold,
          color = BrandBlue,
          letterSpacing = 0.4.sp,
          maxLines = 1
        )
      }

      if (hasRenderablePhoto) {
        AsyncImage(
          model = imageRequest,
          contentDescription = contentDescription ?: "$name profile picture",
          contentScale = ContentScale.Crop,
          onSuccess = { isLoaded = true },
          onError = { loadFailed = true },
          modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
        )
      }
    }
  }
}
