package com.example.ui.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import com.example.ui.components.BANNER_COLOR_PRESETS
import com.example.ui.components.BannerBrandFullBlue
import com.example.ui.components.BannerRenderSpec
import com.example.ui.components.PromoBannerSlideContent
import com.example.ui.components.resolveBannerBackgroundColor
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminBannerEditorDialog(
  existingBanner: PromoBannerConfig?,
  canDelete: Boolean,
  onDismiss: () -> Unit,
  onSaved: () -> Unit
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val menuItems by MenuRepository.menuItemsFlow.collectAsState()

  val keyId = existingBanner?.id ?: "new_banner"
  var title by remember(keyId) { mutableStateOf(existingBanner?.title ?: "") }
  var subtitle by remember(keyId) { mutableStateOf(existingBanner?.subtitle ?: "") }
  var badgeText by remember(keyId) { mutableStateOf(existingBanner?.badgeText ?: "") }
  var targetItemId by remember(keyId) {
    mutableStateOf(
      existingBanner?.targetItemId
        ?: menuItems.firstOrNull()?.id
        ?: "chapati"
    )
  }
  var durationSeconds by remember(keyId) {
    mutableIntStateOf((existingBanner?.durationSeconds ?: 3).coerceIn(1, 60))
  }
  var durationInputText by remember(keyId) {
    mutableStateOf(((existingBanner?.durationSeconds ?: 3).coerceIn(1, 60)).toString())
  }
  var mediaType by remember(keyId) {
    mutableStateOf(
      StorefrontConfigRepository.normalizeMediaType(existingBanner?.mediaType ?: "AUTO")
    )
  }
  var lottieJson by remember(keyId) { mutableStateOf(existingBanner?.lottieJson) }
  var lottieFileName by remember(keyId) { mutableStateOf(existingBanner?.lottieFileName) }
  var mediaPosition by remember(keyId) {
    mutableStateOf(StorefrontConfigRepository.normalizeMediaPosition(existingBanner?.mediaPosition))
  }
  var mediaShape by remember(keyId) {
    mutableStateOf(StorefrontConfigRepository.normalizeMediaShape(existingBanner?.mediaShape))
  }
  var mediaSizeDp by remember(keyId) {
    mutableIntStateOf((existingBanner?.mediaSizeDp ?: 150).coerceIn(92, 180))
  }
  var isFullBlue by remember(keyId) { mutableStateOf(existingBanner?.isFullBlue ?: true) }
  var isFullScreenWidth by remember(keyId) { mutableStateOf(existingBanner?.isFullScreenWidth ?: false) }
  var backgroundColorHex by remember(keyId) {
    mutableStateOf(
      StorefrontConfigRepository.normalizeColorHex(
        existingBanner?.backgroundColorHex,
        StorefrontConfigRepository.BRAND_FULL_BLUE_HEX
      )
    )
  }
  var showCtaButton by remember(keyId) { mutableStateOf(existingBanner?.showCtaButton ?: true) }
  var ctaText by remember(keyId) { mutableStateOf(existingBanner?.ctaText ?: "Order now") }
  var bannerHeightDp by remember(keyId) {
    mutableIntStateOf((existingBanner?.bannerHeightDp ?: 160).coerceIn(136, 240))
  }
  var pickedImageUri by remember(keyId) { mutableStateOf<Uri?>(null) }
  var isReadingLottie by remember { mutableStateOf(false) }
  var isSaving by remember { mutableStateOf(false) }
  var editorError by remember { mutableStateOf<AppError?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      pickedImageUri = uri
      mediaType = "IMAGE"
      editorError = null
    }
  }

  val lottieFilePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      isReadingLottie = true
      editorError = null
      coroutineScope.launch {
        val result = StorefrontConfigRepository.readLottieJsonFromUri(context, uri)
        isReadingLottie = false
        result.onSuccess { (fileName, minifiedJson) ->
          lottieFileName = fileName
          lottieJson = minifiedJson
          mediaType = "LOTTIE_CUSTOM"
        }.onFailure { err ->
          editorError = AppError(
            title = "Invalid Lottie File",
            message = err.message ?: "Please select a valid Lottie .json animation file.",
            category = ErrorCategory.VALIDATION,
            canRetry = false
          )
        }
      }
    }
  }

  val fallbackCode = existingBanner?.fallbackImageCode ?: targetItemId
  val previewBg = resolveBannerBackgroundColor(isFullBlue, backgroundColorHex)
  val previewSpec = BannerRenderSpec(
    id = existingBanner?.id ?: "preview",
    title = title.ifBlank { "Your Banner Headline" },
    subtitle = subtitle.ifBlank { "Short description appears here on the customer home screen." },
    imageRes = StorefrontConfigRepository.resolveBannerDrawable(fallbackCode),
    imageUrl = pickedImageUri?.toString() ?: existingBanner?.imageUrl,
    targetItemId = targetItemId,
    fallbackImageCode = fallbackCode,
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
    ctaText = ctaText.ifBlank { "Order now" },
    showCtaButton = showCtaButton,
    bannerHeightDp = bannerHeightDp
  )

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
        .padding(horizontal = 16.dp, vertical = 24.dp)
        .widthIn(max = 520.dp)
        .testTag("admin_banner_editor_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text(
              text = if (existingBanner == null) "Banner Studio — New" else "Banner Studio — Edit",
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            Text(
              text = "Live preview updates as you customize",
              fontSize = 11.5.sp,
              color = TextSubdued
            )
          }
          IconButton(
            onClick = { if (!isSaving) onDismiss() },
            modifier = Modifier.size(48.dp)
          ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSubdued)
          }
        }

        // Live Interactive Banner Preview
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Live Customer Preview",
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextSubdued
            )
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = BrandBlue.copy(alpha = 0.1f)
            ) {
              Text(
                text = "${durationSeconds}s · ${if (isFullBlue) "Full Blue" else backgroundColorHex} · ${if (isFullScreenWidth) "Full Width" else "Card"}",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = BrandBlue,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
              )
            }
          }

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = if (isFullScreenWidth) 0.dp else 4.dp)
              .height(bannerHeightDp.coerceIn(136, 220).dp)
              .clip(RoundedCornerShape(if (isFullScreenWidth) 0.dp else 22.dp))
              .background(previewBg)
              .clipToBounds()
              .testTag("admin_banner_live_preview")
          ) {
            PromoBannerSlideContent(
              banner = previewSpec,
              isCurrentPage = true,
              onOrderNowClick = {},
              deliveryLottieTestTag = null,
              ctaTestTag = null,
              modifier = Modifier.fillMaxSize()
            )
          }
        }

        // 1. Copy & Badge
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

        OutlinedTextField(
          value = badgeText,
          onValueChange = { badgeText = it.take(28) },
          label = { Text("Optional Eyebrow Badge (e.g. HOT DEAL)") },
          placeholder = { Text("Leave blank for no badge") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_banner_badge_input")
        )

        HorizontalDivider(color = BorderMuted.copy(alpha = 0.5f))

        // 2. Display Timing (Seconds before showing next banner)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(Icons.Default.Schedule, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(18.dp))
          Text(
            text = "Banner Stay Duration (Seconds)",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }
        Text(
          text = "How many seconds this banner stays visible before sliding to the next banner.",
          fontSize = 11.5.sp,
          color = TextSubdued
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(
            onClick = {
              val next = (durationSeconds - 1).coerceAtLeast(1)
              durationSeconds = next
              durationInputText = next.toString()
            },
            shape = RoundedCornerShape(10.dp),
            color = SecondaryContainer,
            modifier = Modifier
              .size(48.dp)
              .testTag("admin_banner_duration_minus")
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.Remove, contentDescription = "Decrease seconds", tint = TextOnSurface)
            }
          }

          OutlinedTextField(
            value = durationInputText,
            onValueChange = { raw ->
              val digits = raw.filter { it.isDigit() }.take(2)
              durationInputText = digits
              digits.toIntOrNull()?.let { parsed ->
                durationSeconds = parsed.coerceIn(1, 60)
              }
            },
            label = { Text("Seconds") },
            suffix = { Text("sec") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = BrandBlue,
              unfocusedBorderColor = BorderMuted
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("admin_banner_duration_input")
          )

          Surface(
            onClick = {
              val next = (durationSeconds + 1).coerceAtMost(60)
              durationSeconds = next
              durationInputText = next.toString()
            },
            shape = RoundedCornerShape(10.dp),
            color = SecondaryContainer,
            modifier = Modifier
              .size(48.dp)
              .testTag("admin_banner_duration_plus")
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.Add, contentDescription = "Increase seconds", tint = TextOnSurface)
            }
          }
        }

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          listOf(2, 3, 5, 8, 10, 15).forEach { sec ->
            StudioChoiceChip(
              label = "${sec}s",
              selected = durationSeconds == sec,
              onClick = {
                durationSeconds = sec
                durationInputText = sec.toString()
              },
              testTag = "admin_banner_duration_chip_$sec"
            )
          }
        }

        HorizontalDivider(color = BorderMuted.copy(alpha = 0.5f))

        // 3. Media & Lottie Animation Source
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(Icons.Default.Animation, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(18.dp))
          Text(
            text = "Media & Lottie Animation",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          StudioChoiceChip(
            label = "Auto / Food",
            selected = mediaType == "AUTO",
            onClick = { mediaType = "AUTO" },
            testTag = "admin_banner_media_auto"
          )
          StudioChoiceChip(
            label = "Delivery Lottie",
            selected = mediaType == "LOTTIE_DELIVERY",
            onClick = { mediaType = "LOTTIE_DELIVERY" },
            testTag = "admin_banner_media_delivery_lottie"
          )
          StudioChoiceChip(
            label = "Upload Lottie JSON",
            selected = mediaType == "LOTTIE_CUSTOM",
            onClick = { mediaType = "LOTTIE_CUSTOM" },
            testTag = "admin_banner_media_custom_lottie"
          )
          StudioChoiceChip(
            label = "Upload Photo",
            selected = mediaType == "IMAGE",
            onClick = { mediaType = "IMAGE" },
            testTag = "admin_banner_media_image"
          )
          StudioChoiceChip(
            label = "Text Only",
            selected = mediaType == "NONE",
            onClick = { mediaType = "NONE" },
            testTag = "admin_banner_media_none"
          )
        }

        if (mediaType == "LOTTIE_CUSTOM") {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = BrandBlue.copy(alpha = 0.06f),
            border = BorderStroke(1.dp, BrandBlue.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  val sizeKb = ((lottieJson?.toByteArray(Charsets.UTF_8)?.size ?: 0) / 1024).coerceAtLeast(1)
                  Text(
                    text = if (!lottieJson.isNullOrBlank()) {
                      lottieFileName ?: "custom_animation.json"
                    } else {
                      "No Lottie .json uploaded yet"
                    },
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = if (!lottieJson.isNullOrBlank()) {
                      "Ready (${sizeKb} KB) · Animates live in preview & customer home"
                    } else {
                      "Pick any Lottie JSON file under 250 KB"
                    },
                    fontSize = 11.sp,
                    color = TextSubdued
                  )
                }

                if (!lottieJson.isNullOrBlank()) {
                  TextButton(
                    onClick = {
                      lottieJson = null
                      lottieFileName = null
                    }
                  ) {
                    Text("Clear", color = ErrorRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                  }
                }
              }

              Button(
                enabled = !isReadingLottie && !isSaving,
                onClick = {
                  lottieFilePickerLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("admin_banner_upload_lottie_button")
              ) {
                Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (isReadingLottie) "Validating JSON..." else if (lottieJson != null) "Replace Lottie .json File" else "Choose Lottie .json File",
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }
          }
        }

        if (mediaType == "IMAGE" || mediaType == "AUTO") {
          val dashColor = BrandBlue.copy(alpha = 0.55f)
          Surface(
            onClick = {
              if (!isSaving) {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              }
            },
            shape = RoundedCornerShape(14.dp),
            color = SecondaryContainer.copy(alpha = 0.5f),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 54.dp)
              .drawBehind {
                drawRoundRect(
                  color = dashColor,
                  cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                  style = Stroke(
                    width = 1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                  )
                )
              }
              .testTag("admin_banner_image_picker_frame")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center
            ) {
              Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(20.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = if (pickedImageUri != null || !existingBanner?.imageUrl.isNullOrBlank()) {
                  "Change Banner Photo"
                } else {
                  "Tap to Upload Banner Photo"
                },
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = BrandBlue
              )
            }
          }
        }

        // 4. Animation / Media Placement, Shape & Size
        if (mediaType != "NONE") {
          Text(
            text = "Animation / Media Placement",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface
          )
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf(
              "RIGHT" to "Right Side",
              "LEFT" to "Left Side",
              "BACKGROUND" to "Full Background",
              "TOP_CENTER" to "Top Center"
            ).forEach { (code, label) ->
              StudioChoiceChip(
                label = label,
                selected = mediaPosition == code,
                onClick = { mediaPosition = code },
                testTag = "admin_banner_pos_$code"
              )
            }
          }

          if (mediaPosition != "BACKGROUND") {
            Text(
              text = "Visual Frame & Size",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface
            )
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              listOf(
                "CIRCLE" to "Circle",
                "FRAMELESS" to "Frameless",
                "ROUNDED_CARD" to "Rounded Box"
              ).forEach { (code, label) ->
                StudioChoiceChip(
                  label = label,
                  selected = mediaShape == code,
                  onClick = { mediaShape = code },
                  testTag = "admin_banner_shape_$code"
                )
              }
            }

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              listOf(
                110 to "Small Visual",
                150 to "Standard Visual",
                172 to "Large Visual"
              ).forEach { (dpVal, label) ->
                StudioChoiceChip(
                  label = label,
                  selected = mediaSizeDp == dpVal,
                  onClick = { mediaSizeDp = dpVal },
                  testTag = "admin_banner_size_$dpVal"
                )
              }
            }
          }
        }

        HorizontalDivider(color = BorderMuted.copy(alpha = 0.5f))

        // 5. Screen & Color Style ("Full Blue" + Full-Width Screen + Height)
        Text(
          text = "Banner Screen & Appearance",
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (isFullBlue) BannerBrandFullBlue.copy(alpha = 0.08f) else SecondaryContainer.copy(alpha = 0.5f),
          border = BorderStroke(
            1.dp,
            if (isFullBlue) BannerBrandFullBlue.copy(alpha = 0.35f) else BorderMuted.copy(alpha = 0.5f)
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text(
                text = "Full Blue Banner Screen",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Text(
                text = "ON = Solid brand Full Blue (#1A66FF). Turn OFF to choose custom colors.",
                fontSize = 11.sp,
                color = TextSubdued
              )
            }
            Switch(
              checked = isFullBlue,
              onCheckedChange = { checked ->
                isFullBlue = checked
                if (checked) {
                  backgroundColorHex = StorefrontConfigRepository.BRAND_FULL_BLUE_HEX
                }
              },
              colors = SwitchDefaults.colors(checkedTrackColor = BannerBrandFullBlue),
              modifier = Modifier.testTag("admin_banner_full_blue_switch")
            )
          }
        }

        if (!isFullBlue) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            BANNER_COLOR_PRESETS.filterNot { it.hex == StorefrontConfigRepository.BRAND_FULL_BLUE_HEX }
              .forEach { preset ->
                val swatchColor = resolveBannerBackgroundColor(false, preset.hex)
                val selected = backgroundColorHex.equals(preset.hex, ignoreCase = true)
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                  modifier = Modifier
                    .clickable { backgroundColorHex = preset.hex }
                    .testTag("admin_banner_color_${preset.hex}")
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .size(38.dp)
                      .clip(CircleShape)
                      .background(swatchColor)
                      .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) BrandBlue else BorderMuted,
                        shape = CircleShape
                      )
                  ) {
                    if (selected) {
                      Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = preset.label,
                        tint = if (swatchColor.luminance() > 0.56f) Color.Black else Color.White,
                        modifier = Modifier.size(18.dp)
                      )
                    }
                  }
                  Text(preset.label, fontSize = 10.5.sp, color = TextSubdued)
                }
              }
          }

          OutlinedTextField(
            value = backgroundColorHex,
            onValueChange = { raw ->
              backgroundColorHex = raw.take(7).uppercase()
            },
            label = { Text("Custom Background Hex (#RRGGBB)") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = BrandBlue,
              unfocusedBorderColor = BorderMuted
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("admin_banner_custom_hex_input")
          )
        }

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = SecondaryContainer.copy(alpha = 0.45f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Text(
                text = "Full-Screen Width Banner",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Text(
                text = "Stretch edge-to-edge across the customer home screen instead of inset card.",
                fontSize = 11.sp,
                color = TextSubdued
              )
            }
            Switch(
              checked = isFullScreenWidth,
              onCheckedChange = { isFullScreenWidth = it },
              colors = SwitchDefaults.colors(checkedTrackColor = BannerBrandFullBlue),
              modifier = Modifier.testTag("admin_banner_full_width_switch")
            )
          }
        }

        Text(
          text = "Banner Height",
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextOnSurface
        )
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          listOf(
            140 to "Compact (140dp)",
            160 to "Standard (160dp)",
            190 to "Tall (190dp)",
            220 to "Hero (220dp)"
          ).forEach { (h, label) ->
            StudioChoiceChip(
              label = label,
              selected = bannerHeightDp == h,
              onClick = { bannerHeightDp = h },
              testTag = "admin_banner_height_$h"
            )
          }
        }

        HorizontalDivider(color = BorderMuted.copy(alpha = 0.5f))

        // 6. Action Button & Product Link
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = "Show Action Button on Banner",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface
          )
          Switch(
            checked = showCtaButton,
            onCheckedChange = { showCtaButton = it },
            colors = SwitchDefaults.colors(checkedTrackColor = BannerBrandFullBlue),
            modifier = Modifier.testTag("admin_banner_show_cta_switch")
          )
        }

        if (showCtaButton) {
          OutlinedTextField(
            value = ctaText,
            onValueChange = { ctaText = it.take(24) },
            label = { Text("Button Label") },
            placeholder = { Text("Order now") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = BrandBlue,
              unfocusedBorderColor = BorderMuted
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("admin_banner_cta_input")
          )
        }

        Text(
          text = "Product Linked to \"${ctaText.ifBlank { "Order now" }}\" Button",
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextOnSurface
        )

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          menuItems.forEach { product ->
            val selected = targetItemId.equals(product.id, ignoreCase = true)
            StudioChoiceChip(
              label = product.name,
              selected = selected,
              onClick = { targetItemId = product.id },
              testTag = "admin_banner_target_${product.id}"
            )
          }
        }

        editorError?.let { err ->
          AppInlineErrorBanner(
            title = err.title,
            message = err.message,
            isNetworkError = err.category == ErrorCategory.NETWORK,
            testTag = "admin_banner_editor_error"
          )
        }

        Button(
          enabled = !isSaving && !isReadingLottie,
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
            if (mediaType == "LOTTIE_CUSTOM" && lottieJson.isNullOrBlank()) {
              editorError = AppError(
                title = "Lottie File Required",
                message = "Please choose a valid Lottie .json file or switch media source.",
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
                fallbackImageCode = existingBanner?.fallbackImageCode ?: targetItemId,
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
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier
                .size(18.dp)
                .semantics { contentDescription = "Publishing banner" }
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

@Composable
private fun StudioChoiceChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String? = null
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(9999.dp),
    color = if (selected) BrandBlue else SecondaryContainer,
    modifier = Modifier
      .heightIn(min = 38.dp)
      .let { base -> if (testTag != null) base.testTag(testTag) else base }
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
    ) {
      Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) SurfacePure else TextOnSurface
      )
    }
  }
}
