package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MenuRepository
import com.example.data.StorefrontConfigRepository
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.PromoBannerConfig
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.BannerLottieAnimation
import com.example.ui.components.DeliveryBannerLottie
import com.example.ui.components.MenuFoodImage
import com.example.ui.components.isDeliveryBannerLottie
import com.example.ui.components.resolveBannerBackgroundColor
import com.example.ui.components.resolveBannerForegroundColors
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.launch

@Composable
fun AdminBannerSettingsSection(
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val banners by StorefrontConfigRepository.promoBannersFlow.collectAsState()
  val menuItems by MenuRepository.menuItemsFlow.collectAsState()

  var isEditorOpen by remember { mutableStateOf(false) }
  var editingBanner by remember { mutableStateOf<PromoBannerConfig?>(null) }
  var listError by remember { mutableStateOf<AppError?>(null) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
    modifier = modifier
      .fillMaxWidth()
      .staggeredEntrance(index = 1, triggerKey = "admin_banners")
      .testTag("admin_banner_settings_card")
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.ViewCarousel,
            contentDescription = null,
            tint = BrandBlue,
            modifier = Modifier.size(22.dp)
          )
          Text(
            text = "Banner Studio",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = SecondaryContainer
        ) {
          Text(
            text = "${banners.size} banners",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSubdued,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          )
        }
      }

      Text(
        text = "Control stay duration in seconds, upload Lottie JSON animations, pick placement, toggle Full Black / Full-Width screen mode, and reorder slides.",
        fontSize = 12.sp,
        color = TextSubdued,
        lineHeight = 16.sp
      )

      listError?.let { err ->
        AppInlineErrorBanner(
          title = err.title,
          message = err.message,
          isNetworkError = err.category == ErrorCategory.NETWORK
        )
      }

      banners.forEachIndexed { idx, banner ->
        val linkedProductName = menuItems.find { it.id.equals(banner.targetItemId, ignoreCase = true) }?.name
          ?: banner.targetItemId.replaceFirstChar { it.uppercase() }
        val cardBg = resolveBannerBackgroundColor(banner.isFullBlue, banner.backgroundColorHex)
        val (primaryText, secondaryText) = resolveBannerForegroundColors(cardBg)
        val normalizedMediaType = StorefrontConfigRepository.normalizeMediaType(banner.mediaType)
        val hasCustomLottie = normalizedMediaType == "LOTTIE_CUSTOM" && !banner.lottieJson.isNullOrBlank()
        val isDeliveryLottie = isDeliveryBannerLottie(
          bannerId = banner.id,
          fallbackImageCode = banner.fallbackImageCode,
          imageUrl = banner.imageUrl,
          mediaType = normalizedMediaType
        )
        val placementLabel = when (StorefrontConfigRepository.normalizeMediaPosition(banner.mediaPosition)) {
          "LEFT" -> "Left"
          "BACKGROUND" -> "Bg"
          "TOP_CENTER" -> "Top"
          else -> "Right"
        }

        Surface(
          onClick = {
            editingBanner = banner
            isEditorOpen = true
          },
          shape = RoundedCornerShape(16.dp),
          color = cardBg,
          border = BorderStroke(1.dp, primaryText.copy(alpha = 0.14f)),
          modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index = (1 + idx).coerceAtMost(5), triggerKey = banner.id)
            .testTag("admin_banner_card_${banner.id}")
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Surface(
                    shape = RoundedCornerShape(9999.dp),
                    color = primaryText.copy(alpha = 0.18f)
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(3.dp),
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                      Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = primaryText,
                        modifier = Modifier.size(11.dp)
                      )
                      Text(
                        text = "${banner.durationSeconds}s",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText
                      )
                    }
                  }

                  Surface(
                    shape = RoundedCornerShape(9999.dp),
                    color = primaryText.copy(alpha = 0.18f)
                  ) {
                    val mediaBadge = when {
                      hasCustomLottie -> "Lottie · $placementLabel"
                      isDeliveryLottie -> "Delivery Lottie · $placementLabel"
                      normalizedMediaType == "NONE" -> "Text Only"
                      else -> "Photo · $placementLabel"
                    }
                    Text(
                      text = mediaBadge,
                      fontSize = 10.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = primaryText,
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                  }

                  if (banner.isFullScreenWidth) {
                    Surface(
                      shape = RoundedCornerShape(9999.dp),
                      color = primaryText.copy(alpha = 0.18f)
                    ) {
                      Text(
                        text = "Full Width",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                      )
                    }
                  }
                }

                Text(
                  text = banner.title,
                  fontSize = 14.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = primaryText,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )

                Text(
                  text = banner.subtitle,
                  fontSize = 11.5.sp,
                  color = secondaryText,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  lineHeight = 15.sp
                )
              }

              Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center
              ) {
                if (hasCustomLottie) {
                  Box(
                    modifier = Modifier
                      .fillMaxSize()
                      .clip(CircleShape)
                      .background(Color.White.copy(alpha = 0.94f))
                      .padding(4.dp)
                  ) {
                    BannerLottieAnimation(
                      lottieJson = banner.lottieJson,
                      useDeliveryBuiltIn = false,
                      contentDescriptionText = banner.title,
                      modifier = Modifier.fillMaxSize()
                    )
                  }
                } else if (isDeliveryLottie) {
                  Box(
                    modifier = Modifier
                      .fillMaxSize()
                      .clip(CircleShape)
                      .background(Color.White.copy(alpha = 0.94f))
                      .padding(4.dp)
                  ) {
                    DeliveryBannerLottie(
                      contentDescriptionText = banner.title,
                      testTag = "admin_banner_delivery_lottie",
                      modifier = Modifier.fillMaxSize()
                    )
                  }
                } else if (normalizedMediaType != "NONE") {
                  MenuFoodImage(
                    imageRes = StorefrontConfigRepository.resolveBannerDrawable(banner.fallbackImageCode),
                    imageUrl = banner.imageUrl,
                    contentDescription = banner.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                      .fillMaxSize()
                      .clip(CircleShape)
                      .background(Color.White.copy(alpha = 0.16f))
                  )
                } else {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .fillMaxSize()
                      .clip(CircleShape)
                      .background(primaryText.copy(alpha = 0.12f))
                  ) {
                    Text(
                      text = "Aa",
                      fontSize = 18.sp,
                      fontWeight = FontWeight.Bold,
                      color = primaryText
                    )
                  }
                }

                Surface(
                  shape = CircleShape,
                  color = SurfacePure,
                  shadowElevation = 2.dp,
                  modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(24.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.Edit,
                      contentDescription = "Edit banner ${banner.title}",
                      tint = BrandBlue,
                      modifier = Modifier.size(13.dp)
                    )
                  }
                }
              }
            }

            // Quick Action Row: Linked product + Reorder Up/Down + Duplicate
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Promotes: $linkedProductName · ${banner.bannerHeightDp}dp",
                fontSize = 11.sp,
                color = secondaryText,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
              )

              Row(
                horizontalArrangement = Arrangement.spacedBy(0.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                IconButton(
                  enabled = idx > 0,
                  onClick = {
                    listError = null
                    coroutineScope.launch {
                      val res = StorefrontConfigRepository.movePromoBanner(context, banner.id, moveUp = true)
                      if (res.isFailure) {
                        listError = AppErrorMapper.fromThrowable(res.exceptionOrNull(), ErrorContext.ADMIN_SETTINGS)
                      }
                    }
                  },
                  modifier = Modifier.testTag("admin_banner_move_up_${banner.id}")
                ) {
                  Icon(
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = "Move banner up",
                    tint = if (idx > 0) primaryText else primaryText.copy(alpha = 0.3f),
                    modifier = Modifier.size(17.dp)
                  )
                }

                IconButton(
                  enabled = idx < banners.lastIndex,
                  onClick = {
                    listError = null
                    coroutineScope.launch {
                      val res = StorefrontConfigRepository.movePromoBanner(context, banner.id, moveUp = false)
                      if (res.isFailure) {
                        listError = AppErrorMapper.fromThrowable(res.exceptionOrNull(), ErrorContext.ADMIN_SETTINGS)
                      }
                    }
                  },
                  modifier = Modifier.testTag("admin_banner_move_down_${banner.id}")
                ) {
                  Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = "Move banner down",
                    tint = if (idx < banners.lastIndex) primaryText else primaryText.copy(alpha = 0.3f),
                    modifier = Modifier.size(17.dp)
                  )
                }

                IconButton(
                  onClick = {
                    listError = null
                    coroutineScope.launch {
                      val res = StorefrontConfigRepository.duplicatePromoBanner(context, banner.id)
                      if (res.isFailure) {
                        listError = AppErrorMapper.fromThrowable(res.exceptionOrNull(), ErrorContext.ADMIN_SETTINGS)
                      }
                    }
                  },
                  modifier = Modifier.testTag("admin_banner_duplicate_${banner.id}")
                ) {
                  Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Duplicate banner",
                    tint = primaryText,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }
            }
          }
        }
      }

      val dashColor = BrandBlue.copy(alpha = 0.55f)
      Surface(
        onClick = {
          editingBanner = null
          isEditorOpen = true
        },
        shape = RoundedCornerShape(16.dp),
        color = BrandBlue.copy(alpha = 0.05f),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = (1 + banners.size).coerceAtMost(5), triggerKey = "add_banner_frame")
          .heightIn(min = 64.dp)
          .drawBehind {
            drawRoundRect(
              color = dashColor,
              cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
              style = Stroke(
                width = 1.6.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
              )
            )
          }
          .testTag("admin_add_banner_frame")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Add new banner",
            tint = BrandBlue,
            modifier = Modifier.size(20.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Add New Banner",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = BrandBlue
          )
        }
      }
    }
  }

  if (isEditorOpen) {
    AdminBannerEditorDialog(
      existingBanner = editingBanner,
      canDelete = editingBanner != null && banners.size > 1,
      onDismiss = { isEditorOpen = false },
      onSaved = { isEditorOpen = false }
    )
  }
}
