package com.example.ui.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.MenuRepository
import com.example.data.StorefrontConfigRepository
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.PromoBannerConfig
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.DeliveryBannerLottie
import com.example.ui.components.MenuFoodImage
import com.example.ui.components.isDeliveryBannerLottie
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.launch

@Composable
fun AdminBannerSettingsSection(
  modifier: Modifier = Modifier
) {
  val banners by StorefrontConfigRepository.promoBannersFlow.collectAsState()
  val menuItems by MenuRepository.menuItemsFlow.collectAsState()

  var isEditorOpen by remember { mutableStateOf(false) }
  var editingBanner by remember { mutableStateOf<PromoBannerConfig?>(null) }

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
            text = "Customer App Banners",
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
        text = "Customize featured banners, images, and the item promoted on the customer home screen.",
        fontSize = 12.sp,
        color = TextSubdued,
        lineHeight = 16.sp
      )

      banners.forEachIndexed { idx, banner ->
        val linkedProductName = menuItems.find { it.id.equals(banner.targetItemId, ignoreCase = true) }?.name
          ?: banner.targetItemId.replaceFirstChar { it.uppercase() }

        Surface(
          onClick = {
            editingBanner = banner
            isEditorOpen = true
          },
          shape = RoundedCornerShape(16.dp),
          color = BrandBlue,
          modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index = (1 + idx).coerceAtMost(5), triggerKey = banner.id)
            .testTag("admin_banner_card_${banner.id}")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Surface(
                shape = RoundedCornerShape(9999.dp),
                color = Color.White.copy(alpha = 0.2f)
              ) {
                Text(
                  text = "Promotes: $linkedProductName",
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
              }

              Text(
                text = banner.title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )

              Text(
                text = banner.subtitle,
                fontSize = 11.5.sp,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 15.sp
              )
            }

            Box(
              modifier = Modifier.size(64.dp),
              contentAlignment = Alignment.Center
            ) {
              if (isDeliveryBannerLottie(banner.id, banner.fallbackImageCode, banner.imageUrl)) {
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
              } else {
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

@Composable
private fun AdminBannerEditorDialog(
  existingBanner: PromoBannerConfig?,
  canDelete: Boolean,
  onDismiss: () -> Unit,
  onSaved: () -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val menuItems by MenuRepository.menuItemsFlow.collectAsState()

  var title by remember(existingBanner?.id) { mutableStateOf(existingBanner?.title ?: "") }
  var subtitle by remember(existingBanner?.id) { mutableStateOf(existingBanner?.subtitle ?: "") }
  var targetItemId by remember(existingBanner?.id) {
    mutableStateOf(
      existingBanner?.targetItemId
        ?: menuItems.firstOrNull()?.id
        ?: "chapati"
    )
  }
  var pickedImageUri by remember(existingBanner?.id) { mutableStateOf<Uri?>(null) }
  var isSaving by remember { mutableStateOf(false) }
  var editorError by remember { mutableStateOf<AppError?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      pickedImageUri = uri
      editorError = null
    }
  }

  Dialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = SurfacePure,
      shadowElevation = 8.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 460.dp)
        .testTag("admin_banner_editor_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = if (existingBanner == null) "Add Home Banner" else "Edit Banner",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          IconButton(
            onClick = { if (!isSaving) onDismiss() },
            modifier = Modifier.size(48.dp)
          ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSubdued)
          }
        }

        val dashColor = BrandBlue.copy(alpha = 0.55f)
        val previewImageUrl = pickedImageUri?.toString() ?: existingBanner?.imageUrl
        val hasVisualPreview = pickedImageUri != null || existingBanner != null

        Surface(
          onClick = {
            if (!isSaving) {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            }
          },
          shape = RoundedCornerShape(16.dp),
          color = SecondaryContainer.copy(alpha = 0.5f),
          modifier = Modifier
            .fillMaxWidth()
            .height(136.dp)
            .drawBehind {
              if (!hasVisualPreview) {
                drawRoundRect(
                  color = dashColor,
                  cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                  style = Stroke(
                    width = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                  )
                )
              }
            }
            .testTag("admin_banner_image_picker_frame")
        ) {
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
          ) {
            if (hasVisualPreview) {
              val fallbackCode = existingBanner?.fallbackImageCode ?: targetItemId
              if (pickedImageUri == null && isDeliveryBannerLottie(existingBanner?.id.orEmpty(), fallbackCode, previewImageUrl)) {
                Box(
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.94f))
                    .padding(10.dp)
                ) {
                  DeliveryBannerLottie(
                    contentDescriptionText = title.ifBlank { "Delivery banner animation" },
                    modifier = Modifier.fillMaxSize()
                  )
                }
              } else {
                MenuFoodImage(
                  imageRes = StorefrontConfigRepository.resolveBannerDrawable(fallbackCode),
                  imageUrl = previewImageUrl,
                  contentDescription = title.ifBlank { "Selected banner photo" },
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                )
              }
              Surface(
                shape = RoundedCornerShape(9999.dp),
                color = SurfacePure.copy(alpha = 0.92f),
                shadowElevation = 2.dp,
                modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .padding(10.dp)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                  Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(16.dp))
                  Text("Change Photo", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = BrandBlue)
                }
              }
            } else {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Surface(
                  shape = CircleShape,
                  color = BrandBlue.copy(alpha = 0.14f),
                  modifier = Modifier.size(48.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.Add,
                      contentDescription = "Add banner image",
                      tint = BrandBlue,
                      modifier = Modifier.size(26.dp)
                    )
                  }
                }
                Text(
                  text = "Tap + to Choose Banner Photo",
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  color = BrandBlue
                )
                Text(
                  text = "Shown inside the customer home banner",
                  fontSize = 11.sp,
                  color = TextSubdued
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = {
            title = it
            editorError = null
          },
          label = { Text("Banner Headline") },
          placeholder = { Text("e.g. Weekend Chapati Bundle") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_banner_title_input")
        )

        OutlinedTextField(
          value = subtitle,
          onValueChange = {
            subtitle = it
            editorError = null
          },
          label = { Text("Banner Description") },
          placeholder = { Text("e.g. Freshly prepared hot chapati & beans combo") },
          maxLines = 3,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_banner_subtitle_input")
        )

        Text(
          text = "Product Linked to \"Order now\" Button",
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextOnSurface
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          menuItems.forEach { product ->
            val selected = targetItemId.equals(product.id, ignoreCase = true)
            Surface(
              onClick = { targetItemId = product.id },
              shape = RoundedCornerShape(9999.dp),
              color = if (selected) BrandBlue else SecondaryContainer,
              modifier = Modifier
                .heightIn(min = 38.dp)
                .testTag("admin_banner_target_${product.id}")
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
              ) {
                Text(
                  text = product.name,
                  fontSize = 12.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  color = if (selected) SurfacePure else TextOnSurface
                )
              }
            }
          }
        }

        editorError?.let { err ->
          AppInlineErrorBanner(
            title = err.title,
            message = err.message,
            testTag = "admin_banner_editor_error"
          )
        }

        Button(
          enabled = !isSaving,
          onClick = {
            val cleanTitle = title.trim()
            val cleanSubtitle = subtitle.trim()
            if (cleanTitle.isBlank()) {
              editorError = AppError(
                title = "Headline Required",
                message = "Please enter a banner headline before saving.",
                category = ErrorCategory.VALIDATION,
                canRetry = false
              )
              return@Button
            }
            if (cleanSubtitle.isBlank()) {
              editorError = AppError(
                title = "Description Required",
                message = "Please enter a short description for this banner.",
                category = ErrorCategory.VALIDATION,
                canRetry = false
              )
              return@Button
            }

            isSaving = true
            editorError = null
            coroutineScope.launch {
              val result = StorefrontConfigRepository.savePromoBanner(
                context = context,
                existingId = existingBanner?.id,
                title = cleanTitle,
                subtitle = cleanSubtitle,
                targetItemId = targetItemId,
                pickedImageUri = pickedImageUri,
                existingImageUrl = existingBanner?.imageUrl,
                fallbackImageCode = existingBanner?.fallbackImageCode ?: targetItemId
              )
              isSaving = false
              if (result.isSuccess) {
                onSaved()
              } else {
                editorError = AppErrorMapper.fromThrowable(
                  result.exceptionOrNull(),
                  ErrorContext.ADMIN_SETTINGS
                )
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(vertical = 12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("admin_save_banner_button")
        ) {
          if (isSaving) {
            com.example.ui.components.PancakeFlipLoader(
              loaderSize = 28.dp,
              handleAccentColor = Color(0xFFDBEAFE),
              eyeletColor = BrandBlue,
              contentDescriptionText = "Publishing banner"
            )
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(
            text = if (existingBanner == null) "Publish Banner" else "Save Banner Changes",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }

        if (canDelete && existingBanner != null) {
          OutlinedButton(
            enabled = !isSaving,
            onClick = {
              isSaving = true
              editorError = null
              coroutineScope.launch {
                val result = StorefrontConfigRepository.removePromoBanner(context, existingBanner.id)
                isSaving = false
                if (result.isSuccess) {
                  onSaved()
                } else {
                  editorError = AppErrorMapper.fromThrowable(
                    result.exceptionOrNull(),
                    ErrorContext.ADMIN_SETTINGS
                  )
                }
              }
            },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("admin_remove_banner_button")
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Remove Banner", fontSize = 13.sp, fontWeight = FontWeight.Bold)
          }
        } else {
          TextButton(
            enabled = !isSaving,
            onClick = onDismiss,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
          ) {
            Text("Cancel", color = TextSubdued, fontWeight = FontWeight.Medium)
          }
        }
      }
    }
  }
}
