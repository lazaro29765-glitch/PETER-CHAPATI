package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StorefrontConfigRepository
import com.example.data.firebase.PromoBannerConfig

val BannerBrandFullBlue = Color(0xFF141414)

data class BannerColorPreset(
  val label: String,
  val hex: String
)

val BANNER_COLOR_PRESETS = listOf(
  BannerColorPreset("Full Black", "#141414"),
  BannerColorPreset("Emerald", "#0F5338"),
  BannerColorPreset("Charcoal", "#1F2937"),
  BannerColorPreset("Sunset", "#D95B16"),
  BannerColorPreset("Plum", "#7C2D6D"),
  BannerColorPreset("Cream", "#F7EFE5")
)

fun resolveBannerBackgroundColor(isFullBlue: Boolean, backgroundColorHex: String): Color {
  if (isFullBlue) return BannerBrandFullBlue
  return try {
    val normalized = StorefrontConfigRepository.normalizeColorHex(backgroundColorHex)
    val parsed = android.graphics.Color.parseColor(normalized)
    val red = android.graphics.Color.red(parsed)
    val green = android.graphics.Color.green(parsed)
    val blue = android.graphics.Color.blue(parsed)
    if (blue > red + 14 && blue > green) BannerBrandFullBlue else Color(parsed)
  } catch (_: Exception) {
    BannerBrandFullBlue
  }
}

fun resolveBannerForegroundColors(bgColor: Color): Pair<Color, Color> {
  return if (bgColor.luminance() > 0.56f) {
    Color(0xFF0F172A) to Color(0xFF475569)
  } else {
    Color.White to Color.White.copy(alpha = 0.92f)
  }
}

fun PromoBannerConfig.toRenderSpec(): BannerRenderSpec {
  return BannerRenderSpec(
    id = id,
    title = title,
    subtitle = subtitle,
    imageRes = StorefrontConfigRepository.resolveBannerDrawable(fallbackImageCode),
    imageUrl = imageUrl,
    targetItemId = targetItemId,
    fallbackImageCode = fallbackImageCode,
    durationSeconds = durationSeconds,
    mediaType = mediaType,
    lottieJson = lottieJson,
    lottieFileName = lottieFileName,
    mediaPosition = mediaPosition,
    mediaShape = mediaShape,
    mediaSizeDp = mediaSizeDp,
    isFullBlue = isFullBlue,
    isFullScreenWidth = isFullScreenWidth,
    backgroundColorHex = backgroundColorHex,
    badgeText = badgeText,
    ctaText = ctaText,
    showCtaButton = showCtaButton,
    bannerHeightDp = bannerHeightDp
  )
}

data class BannerRenderSpec(
  val id: String,
  val title: String,
  val subtitle: String,
  @param:DrawableRes val imageRes: Int,
  val imageUrl: String? = null,
  val targetItemId: String = "chapati",
  val fallbackImageCode: String = "",
  val durationSeconds: Int = 3,
  val mediaType: String = "AUTO",
  val lottieJson: String? = null,
  val lottieFileName: String? = null,
  val mediaPosition: String = "RIGHT",
  val mediaShape: String = "CIRCLE",
  val mediaSizeDp: Int = 150,
  val isFullBlue: Boolean = true,
  val isFullScreenWidth: Boolean = false,
  val backgroundColorHex: String = "#141414",
  val badgeText: String = "",
  val ctaText: String = "Order now",
  val showCtaButton: Boolean = true,
  val bannerHeightDp: Int = 160
)

@Composable
fun PromoBannerSlideContent(
  banner: BannerRenderSpec,
  isCurrentPage: Boolean,
  onOrderNowClick: () -> Unit,
  modifier: Modifier = Modifier,
  deliveryLottieTestTag: String? = "promo_banner_delivery_lottie",
  ctaTestTag: String? = "order_now_button_${banner.id}"
) {
  val bgColor = remember(banner.isFullBlue, banner.backgroundColorHex) {
    resolveBannerBackgroundColor(banner.isFullBlue, banner.backgroundColorHex)
  }
  val (primaryTextColor, secondaryTextColor) = remember(bgColor) {
    resolveBannerForegroundColors(bgColor)
  }
  val isLightBg = bgColor.luminance() > 0.56f
  val ctaBgColor = if (isLightBg) BannerBrandFullBlue else Color.White
  val ctaTextColor = if (isLightBg) Color.White else if (banner.isFullBlue) BannerBrandFullBlue else bgColor

  val normalizedMediaType = StorefrontConfigRepository.normalizeMediaType(banner.mediaType)
  val normalizedPosition = StorefrontConfigRepository.normalizeMediaPosition(banner.mediaPosition)
  val normalizedShape = StorefrontConfigRepository.normalizeMediaShape(banner.mediaShape)
  val hasCustomLottie = normalizedMediaType == "LOTTIE_CUSTOM" && !banner.lottieJson.isNullOrBlank()
  val isDeliveryLottie = isDeliveryBannerLottie(
    bannerId = banner.id,
    fallbackImageCode = banner.fallbackImageCode,
    imageUrl = banner.imageUrl,
    imageRes = banner.imageRes,
    mediaType = normalizedMediaType
  )
  val hasMedia = normalizedMediaType != "NONE"
  val isLottie = hasCustomLottie || isDeliveryLottie
  val visualSize: Dp = banner.mediaSizeDp.coerceIn(92, 180).dp

  Box(modifier = modifier.fillMaxSize()) {
    if (hasMedia && normalizedPosition == "BACKGROUND") {
      Box(modifier = Modifier.fillMaxSize()) {
        BannerMediaVisual(
          banner = banner,
          isLottie = isLottie,
          isDeliveryLottie = isDeliveryLottie,
          hasCustomLottie = hasCustomLottie,
          isCurrentPage = isCurrentPage,
          contentScale = if (isLottie) ContentScale.Fit else ContentScale.Crop,
          deliveryLottieTestTag = deliveryLottieTestTag,
          modifier = Modifier.fillMaxSize()
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(bgColor.copy(alpha = if (isLottie) 0.45f else 0.54f))
        )
      }
      BannerCopyColumn(
        banner = banner,
        primaryTextColor = primaryTextColor,
        secondaryTextColor = secondaryTextColor,
        ctaBgColor = ctaBgColor,
        ctaTextColor = ctaTextColor,
        ctaTestTag = ctaTestTag,
        onOrderNowClick = onOrderNowClick,
        centered = false,
        modifier = Modifier
          .align(Alignment.CenterStart)
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 14.dp)
      )
    } else if (hasMedia && normalizedPosition == "TOP_CENTER") {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        val topSize = visualSize.coerceAtMost(72.dp)
        FramedBannerMedia(
          banner = banner,
          shapeMode = normalizedShape,
          isLottie = isLottie,
          isDeliveryLottie = isDeliveryLottie,
          hasCustomLottie = hasCustomLottie,
          isCurrentPage = isCurrentPage,
          deliveryLottieTestTag = deliveryLottieTestTag,
          modifier = Modifier.size(topSize)
        )
        Spacer(modifier = Modifier.height(6.dp))
        BannerCopyColumn(
          banner = banner,
          primaryTextColor = primaryTextColor,
          secondaryTextColor = secondaryTextColor,
          ctaBgColor = ctaBgColor,
          ctaTextColor = ctaTextColor,
          ctaTestTag = ctaTestTag,
          onOrderNowClick = onOrderNowClick,
          centered = true,
          compact = true,
          modifier = Modifier.fillMaxWidth()
        )
      }
    } else {
      val mediaOnLeft = hasMedia && normalizedPosition == "LEFT"
      val textFraction = if (hasMedia) 0.62f else 1f
      val textAlignment = if (mediaOnLeft) Alignment.CenterEnd else Alignment.CenterStart
      val textPadding = when {
        !hasMedia -> Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
        mediaOnLeft -> Modifier.padding(start = 6.dp, end = 20.dp, top = 14.dp, bottom = 14.dp)
        else -> Modifier.padding(start = 20.dp, end = 4.dp, top = 14.dp, bottom = 14.dp)
      }

      BannerCopyColumn(
        banner = banner,
        primaryTextColor = primaryTextColor,
        secondaryTextColor = secondaryTextColor,
        ctaBgColor = ctaBgColor,
        ctaTextColor = ctaTextColor,
        ctaTestTag = ctaTestTag,
        onOrderNowClick = onOrderNowClick,
        centered = false,
        modifier = Modifier
          .align(textAlignment)
          .fillMaxWidth(textFraction)
          .then(textPadding)
      )

      if (hasMedia) {
        val mediaAlignment = if (mediaOnLeft) Alignment.CenterStart else Alignment.CenterEnd
        val edgeOffsetX = when {
          normalizedShape == "CIRCLE" && mediaOnLeft -> (-16).dp
          normalizedShape == "CIRCLE" && !mediaOnLeft -> 18.dp
          mediaOnLeft -> 12.dp
          else -> (-12).dp
        }
        FramedBannerMedia(
          banner = banner,
          shapeMode = normalizedShape,
          isLottie = isLottie,
          isDeliveryLottie = isDeliveryLottie,
          hasCustomLottie = hasCustomLottie,
          isCurrentPage = isCurrentPage,
          deliveryLottieTestTag = deliveryLottieTestTag,
          modifier = Modifier
            .align(mediaAlignment)
            .offset(x = edgeOffsetX)
            .size(visualSize)
        )
      }
    }
  }
}

@Composable
private fun BannerCopyColumn(
  banner: BannerRenderSpec,
  primaryTextColor: Color,
  secondaryTextColor: Color,
  ctaBgColor: Color,
  ctaTextColor: Color,
  ctaTestTag: String?,
  onOrderNowClick: () -> Unit,
  centered: Boolean,
  compact: Boolean = false,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
  ) {
    if (banner.badgeText.isNotBlank()) {
      Surface(
        shape = RoundedCornerShape(9999.dp),
        color = primaryTextColor.copy(alpha = 0.16f),
        modifier = Modifier.padding(bottom = if (compact) 3.dp else 5.dp)
      ) {
        Text(
          text = banner.badgeText,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = primaryTextColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
      }
    }

    Text(
      text = banner.title,
      fontSize = if (compact) 15.5.sp else 18.sp,
      fontWeight = FontWeight.Bold,
      color = primaryTextColor,
      lineHeight = if (compact) 19.sp else 22.sp,
      maxLines = if (compact) 1 else 2,
      overflow = TextOverflow.Ellipsis,
      textAlign = if (centered) TextAlign.Center else TextAlign.Start
    )

    if (banner.subtitle.isNotBlank()) {
      Text(
        text = banner.subtitle,
        fontSize = 11.sp,
        fontWeight = FontWeight.Normal,
        color = secondaryTextColor,
        lineHeight = 14.5.sp,
        maxLines = if (compact) 1 else 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.padding(top = if (compact) 2.dp else 4.dp)
      )
    }

    if (banner.showCtaButton) {
      Spacer(modifier = Modifier.height(if (compact) 6.dp else 10.dp))
      Button(
        onClick = onOrderNowClick,
        shape = RoundedCornerShape(9999.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = ctaBgColor,
          contentColor = ctaTextColor
        ),
        elevation = ButtonDefaults.buttonElevation(
          defaultElevation = 3.dp,
          pressedElevation = 6.dp
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
        modifier = Modifier
          .height(if (compact) 32.dp else 36.dp)
          .let { base -> if (ctaTestTag != null) base.testTag(ctaTestTag) else base }
      ) {
        Text(
          text = banner.ctaText.ifBlank { "Order now" },
          fontSize = if (compact) 12.sp else 13.sp,
          fontWeight = FontWeight.Bold,
          color = ctaTextColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun FramedBannerMedia(
  banner: BannerRenderSpec,
  shapeMode: String,
  isLottie: Boolean,
  isDeliveryLottie: Boolean,
  hasCustomLottie: Boolean,
  isCurrentPage: Boolean,
  deliveryLottieTestTag: String?,
  modifier: Modifier = Modifier
) {
  val frameModifier = when (shapeMode) {
    "FRAMELESS" -> modifier
    "ROUNDED_CARD" -> modifier
      .clip(RoundedCornerShape(18.dp))
      .background(
        if (isLottie) Color.White.copy(alpha = 0.94f)
        else Color.White.copy(alpha = 0.14f)
      )
    else -> modifier
      .clip(CircleShape)
      .background(
        if (isLottie) Color.White.copy(alpha = 0.94f)
        else Color.White.copy(alpha = 0.12f)
      )
  }

  val innerPadding = if (isLottie && shapeMode != "FRAMELESS") 8.dp else 0.dp
  val scale = if (isLottie) ContentScale.Fit else ContentScale.Crop

  Box(
    contentAlignment = Alignment.Center,
    modifier = frameModifier
  ) {
    BannerMediaVisual(
      banner = banner,
      isLottie = isLottie,
      isDeliveryLottie = isDeliveryLottie,
      hasCustomLottie = hasCustomLottie,
      isCurrentPage = isCurrentPage,
      contentScale = scale,
      deliveryLottieTestTag = deliveryLottieTestTag,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
    )
  }
}

@Composable
private fun BannerMediaVisual(
  banner: BannerRenderSpec,
  isLottie: Boolean,
  isDeliveryLottie: Boolean,
  hasCustomLottie: Boolean,
  isCurrentPage: Boolean,
  contentScale: ContentScale,
  deliveryLottieTestTag: String?,
  modifier: Modifier = Modifier
) {
  when {
    hasCustomLottie -> {
      BannerLottieAnimation(
        lottieJson = banner.lottieJson,
        useDeliveryBuiltIn = false,
        contentDescriptionText = banner.title,
        isPlaying = isCurrentPage,
        contentScale = contentScale,
        testTag = "promo_banner_custom_lottie_${banner.id}",
        modifier = modifier
      )
    }
    isDeliveryLottie || isLottie -> {
      DeliveryBannerLottie(
        contentDescriptionText = banner.title,
        isPlaying = isCurrentPage,
        contentScale = contentScale,
        testTag = deliveryLottieTestTag,
        modifier = modifier
      )
    }
    else -> {
      MenuFoodImage(
        imageRes = banner.imageRes,
        imageUrl = banner.imageUrl,
        contentDescription = banner.title,
        contentScale = contentScale,
        modifier = modifier
      )
    }
  }
}
