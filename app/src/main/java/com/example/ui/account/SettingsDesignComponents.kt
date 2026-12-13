package com.example.ui.account

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.RevolvingModeChangeButton
import com.example.ui.components.UserAvatar
import com.example.ui.components.verifiedBadgeContentDescription
import com.example.ui.theme.CartCanvasLight
import com.example.ui.theme.CartDividerSubtle
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.SurfacePure

internal val SettingsHeaderLavenderBg = Color(0xFFF6F2FC)
internal val SettingsHeaderRibbon = Color(0xFFECE4FA)
internal val SettingsAvatarBackdrop = Color(0xFFBA9FFB)
internal val SettingsArrowCircleBg = Color(0xFFF3F4F6)
internal val SettingsInputFill = Color(0xFFF5F5F7)
internal val SettingsRewardCoral = Color(0xFFE05246)

@Composable
internal fun SettingsHeroHeader(
  displayName: String,
  subtitleText: String,
  photoUrl: String?,
  verifiedBadgeRes: Int?,
  showVerifiedBadge: Boolean,
  showBackButton: Boolean = true,
  onBack: () -> Unit = {},
  onOpenModePicker: (() -> Unit)? = null,
  trailingRolePill: (@Composable () -> Unit)? = null,
  heroCardTestTag: String? = null,
  backButtonTestTag: String = "settings_back_button",
  avatarTestTag: String = "settings_user_icon",
  nameTestTag: String = "settings_user_name",
  subtitleTestTag: String = "settings_user_phone",
  badgeTestTag: String = "settings_verified_badge",
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .then(if (heroCardTestTag != null) Modifier.testTag(heroCardTestTag) else Modifier)
  ) {
    // Soft lavender geometric header backdrop matching the reference design
    Canvas(
      modifier = Modifier
        .matchParentSize()
    ) {
      drawRect(color = SettingsHeaderLavenderBg)

      val w = size.width
      val h = size.height
      val ribbonPath1 = Path().apply {
        moveTo(-w * 0.1f, h * 0.25f)
        lineTo(w * 0.45f, -h * 0.15f)
        lineTo(w * 0.62f, -h * 0.15f)
        lineTo(-w * 0.02f, h * 0.55f)
        close()
      }
      drawPath(ribbonPath1, color = SettingsHeaderRibbon.copy(alpha = 0.65f))

      val ribbonPath2 = Path().apply {
        moveTo(w * 0.42f, h * 0.92f)
        lineTo(w * 1.05f, h * 0.15f)
        lineTo(w * 1.15f, h * 0.42f)
        lineTo(w * 0.58f, h * 1.02f)
        close()
      }
      drawPath(ribbonPath2, color = SettingsHeaderRibbon.copy(alpha = 0.55f))
    }

    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      // Top Bar: Back button left + centered "Settings" title
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 8.dp)
      ) {
        if (showBackButton) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .align(Alignment.CenterStart)
              .size(48.dp)
              .clip(CircleShape)
              .clickable(onClick = onBack)
              .testTag(backButtonTestTag)
          ) {
            Surface(
              shape = CircleShape,
              color = SurfacePure,
              shadowElevation = 2.dp,
              border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.05f)),
              modifier = Modifier.size(38.dp)
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                  contentDescription = "Back",
                  tint = CartInkPrimary,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
          }
        }

        Text(
          text = "Settings",
          fontSize = 17.5.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary,
          letterSpacing = (-0.2).sp,
          modifier = Modifier.align(Alignment.Center)
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Centered User Avatar inside soft lavender backdrop ring
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(72.dp)
          .clip(CircleShape)
          .background(SettingsAvatarBackdrop)
      ) {
        UserAvatar(
          name = displayName,
          photoUrl = photoUrl,
          size = 66.dp,
          contentDescription = "$displayName profile picture",
          modifier = Modifier.testTag(avatarTestTag)
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Centered User Name + optional verified badge + mode switch button
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 24.dp)
      ) {
        Text(
          text = displayName,
          fontSize = 21.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag(nameTestTag)
        )
        if (showVerifiedBadge && verifiedBadgeRes != null) {
          Image(
            painter = painterResource(id = verifiedBadgeRes),
            contentDescription = verifiedBadgeContentDescription(verifiedBadgeRes),
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .size(17.dp)
              .testTag(badgeTestTag)
          )
        }
        if (onOpenModePicker != null) {
          RevolvingModeChangeButton(onClick = onOpenModePicker)
        }
      }

      Spacer(modifier = Modifier.height(2.dp))

      // Email / Phone subtitle + optional Admin pill
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 24.dp)
      ) {
        Text(
          text = subtitleText,
          fontSize = 12.5.sp,
          color = CartMutedLabel,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag(subtitleTestTag)
        )
        if (trailingRolePill != null) {
          trailingRolePill()
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // Smooth rounded transition into the CartCanvasLight card sheet
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(16.dp)
          .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
          .background(CartCanvasLight)
      )
    }
  }
}

@Composable
internal fun InviteChatBubblesArtwork(
  showSparkles: Boolean = false,
  modifier: Modifier = Modifier
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    if (showSparkles) {
      // Soft faint lavender background sparkles around the chat bubbles
      fun drawSparkle(cx: Float, cy: Float, radius: Float, alpha: Float) {
        val starPath = Path().apply {
          moveTo(cx, cy - radius)
          quadraticTo(cx, cy, cx + radius, cy)
          quadraticTo(cx, cy, cx, cy + radius)
          quadraticTo(cx, cy, cx - radius, cy)
          quadraticTo(cx, cy, cx, cy - radius)
          close()
        }
        drawPath(starPath, color = SettingsHeaderRibbon.copy(alpha = alpha))
      }

      drawSparkle(w * 0.20f, h * 0.34f, w * 0.11f, 0.72f)
      drawSparkle(w * 0.78f, h * 0.62f, w * 0.10f, 0.72f)
      drawCircle(color = SettingsHeaderRibbon.copy(alpha = 0.8f), radius = w * 0.022f, center = Offset(w * 0.30f, h * 0.14f))
      drawCircle(color = SettingsHeaderRibbon.copy(alpha = 0.8f), radius = w * 0.028f, center = Offset(w * 0.74f, h * 0.24f))
      drawCircle(color = SettingsHeaderRibbon.copy(alpha = 0.7f), radius = w * 0.020f, center = Offset(w * 0.15f, h * 0.68f))
      drawCircle(color = SettingsHeaderRibbon.copy(alpha = 0.7f), radius = w * 0.022f, center = Offset(w * 0.84f, h * 0.42f))
    }

    // Back larger 3D purple speech bubble
    val bw = w * 0.48f
    val bh = h * 0.56f
    val bx = w * 0.38f
    val by = h * 0.14f
    val br = bw * 0.22f

    // Drop shadow behind back bubble
    drawRoundRect(
      color = Color(0xFF5B3CE8).copy(alpha = 0.18f),
      topLeft = Offset(bx + bw * 0.04f, by + bh * 0.08f),
      size = Size(bw, bh),
      cornerRadius = CornerRadius(br, br)
    )

    val backBubbleTail = Path().apply {
      moveTo(bx + bw * 0.68f, by + bh - br * 0.15f)
      lineTo(bx + bw * 0.88f, by + bh + h * 0.12f)
      lineTo(bx + bw * 0.88f, by + bh - br * 0.45f)
      close()
    }
    drawPath(backBubbleTail, color = Color(0xFF6B46EE))

    drawRoundRect(
      brush = Brush.verticalGradient(
        colors = listOf(Color(0xFF9C7EFF), Color(0xFF6C47EE))
      ),
      topLeft = Offset(bx, by),
      size = Size(bw, bh),
      cornerRadius = CornerRadius(br, br)
    )

    // 3 white horizontal lines inside purple bubble
    val lineLeft = bx + bw * 0.22f
    val lineHeight = bh * 0.105f
    drawRoundRect(
      color = Color.White.copy(alpha = 0.96f),
      topLeft = Offset(lineLeft, by + bh * 0.26f),
      size = Size(bw * 0.56f, lineHeight),
      cornerRadius = CornerRadius(lineHeight / 2f, lineHeight / 2f)
    )
    drawRoundRect(
      color = Color.White.copy(alpha = 0.96f),
      topLeft = Offset(lineLeft, by + bh * 0.46f),
      size = Size(bw * 0.56f, lineHeight),
      cornerRadius = CornerRadius(lineHeight / 2f, lineHeight / 2f)
    )
    drawRoundRect(
      color = Color.White.copy(alpha = 0.96f),
      topLeft = Offset(lineLeft, by + bh * 0.66f),
      size = Size(bw * 0.38f, lineHeight),
      cornerRadius = CornerRadius(lineHeight / 2f, lineHeight / 2f)
    )

    // Front-left smaller dark plum 3D speech bubble
    val sw = w * 0.27f
    val sh = h * 0.36f
    val sx = w * 0.23f
    val sy = h * 0.44f
    val sr = sw * 0.24f

    drawRoundRect(
      color = Color.Black.copy(alpha = 0.16f),
      topLeft = Offset(sx + sw * 0.06f, sy + sh * 0.09f),
      size = Size(sw, sh),
      cornerRadius = CornerRadius(sr, sr)
    )

    val frontBubbleTail = Path().apply {
      moveTo(sx + sw * 0.18f, sy + sh - sr * 0.2f)
      lineTo(sx + sw * 0.12f, sy + sh + h * 0.09f)
      lineTo(sx + sw * 0.36f, sy + sh - sr * 0.1f)
      close()
    }
    drawPath(frontBubbleTail, color = Color(0xFF3A2B41))

    drawRoundRect(
      brush = Brush.verticalGradient(
        colors = listOf(Color(0xFF594462), Color(0xFF392A40))
      ),
      topLeft = Offset(sx, sy),
      size = Size(sw, sh),
      cornerRadius = CornerRadius(sr, sr)
    )

    // Coral heart centered inside dark bubble
    val hcx = sx + sw * 0.5f
    val hcy = sy + sh * 0.53f
    val hr = sw * 0.24f
    val heartPath = Path().apply {
      moveTo(hcx, hcy + hr * 0.85f)
      cubicTo(
        hcx - hr * 1.45f, hcy + hr * 0.05f,
        hcx - hr * 1.05f, hcy - hr * 1.05f,
        hcx, hcy - hr * 0.32f
      )
      cubicTo(
        hcx + hr * 1.05f, hcy - hr * 1.05f,
        hcx + hr * 1.45f, hcy + hr * 0.05f,
        hcx, hcy + hr * 0.85f
      )
      close()
    }
    drawPath(
      path = heartPath,
      brush = Brush.verticalGradient(
        colors = listOf(Color(0xFFFF6B6B), Color(0xFFD93F48))
      )
    )
  }
}

@Composable
internal fun InviteFriendsBannerCard(
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
    modifier = modifier
      .fillMaxWidth()
      .height(62.dp)
      .testTag(testTag)
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // Soft purple gradient wash on right + 3D chat bubbles peeking in
      Box(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .fillMaxHeight()
          .width(156.dp)
          .background(
            brush = Brush.horizontalGradient(
              colors = listOf(
                Color.Transparent,
                Color(0xFFEBDFFF),
                Color(0xFFC3A5FC)
              )
            )
          )
      ) {
        InviteChatBubblesArtwork(
          showSparkles = false,
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .size(width = 104.dp, height = 66.dp)
            .offset(x = (-6).dp, y = 4.dp)
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .align(Alignment.CenterStart)
          .padding(horizontal = 16.dp)
      ) {
        Icon(
          imageVector = Icons.Outlined.GroupAdd,
          contentDescription = null,
          tint = CartInkPrimary,
          modifier = Modifier.size(20.dp)
        )
        Text(
          text = "Invite friends",
          fontSize = 15.sp,
          fontWeight = FontWeight.Medium,
          color = CartInkPrimary
        )
      }
    }
  }
}

@Composable
internal fun SettingsGroupedCard(
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
    modifier = modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      content = content
    )
  }
}

@Composable
internal fun SettingsNavRow(
  icon: ImageVector,
  title: String,
  subtitle: String? = null,
  badgeText: String? = null,
  badgeHighlight: Boolean = false,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 50.dp)
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 10.dp)
      .testTag(testTag),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier
        .weight(1f)
        .padding(end = 8.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = CartInkPrimary.copy(alpha = 0.78f),
        modifier = Modifier.size(20.dp)
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          fontSize = 14.5.sp,
          fontWeight = FontWeight.Medium,
          color = CartInkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            fontSize = 11.5.sp,
            color = CartMutedLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp)
          )
        }
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      if (!badgeText.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = if (badgeHighlight) Color(0xFFDCFCE7) else SettingsArrowCircleBg
        ) {
          Text(
            text = badgeText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (badgeHighlight) Color(0xFF047857) else CartMutedLabel,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
          )
        }
      }

      Surface(
        shape = CircleShape,
        color = SettingsArrowCircleBg,
        modifier = Modifier.size(28.dp)
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = "Open $title",
            tint = CartInkPrimary,
            modifier = Modifier.size(14.dp)
          )
        }
      }
    }
  }
}

@Composable
internal fun SettingsSwitchRow(
  icon: ImageVector,
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  switchTestTag: String,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 50.dp)
      .padding(horizontal = 16.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.weight(1f)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = CartInkPrimary.copy(alpha = 0.78f),
        modifier = Modifier.size(20.dp)
      )
      Text(
        text = title,
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Medium,
        color = CartInkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = SurfacePure,
        checkedTrackColor = CartInkPrimary,
        uncheckedThumbColor = SurfacePure,
        uncheckedTrackColor = Color(0xFFE5E7EB)
      ),
      modifier = Modifier.testTag(switchTestTag)
    )
  }
}

@Composable
internal fun InviteFriendsFullPage(
  senderName: String,
  onBack: () -> Unit,
  applySystemBarsPadding: Boolean = true,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val cleanSender = senderName.trim().takeIf {
    it.isNotBlank() && !it.equals("Valued Customer", ignoreCase = true)
  } ?: "a friend"

  val presets = remember(cleanSender) {
    listOf(
      "Customize my invite" to
        "I found Peter Chapati for fresh golden chapati and warm meals without any hassle. Great vibes, fast pickup and delivery. Join me in the Peter Chapati app!",
      "Weekend chapati treat" to
        "Hey! Come order fresh handmade chapati and hot stews with me on Peter Chapati. Tap to join from $cleanSender!",
      "Quick referral link" to
        "Order fresh chapati anytime on Peter Chapati — https://peterchapati.app/invite"
    )
  }

  var presetIndex by remember { mutableIntStateOf(0) }
  var inviteMessage by remember(presets) { mutableStateOf(presets[0].second) }
  var feedbackLabel by remember { mutableStateOf<String?>(null) }

  fun copyInviteText(label: String) {
    runCatching {
      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
      clipboard?.setPrimaryClip(ClipData.newPlainText("Peter Chapati Invite", inviteMessage))
    }
    feedbackLabel = label
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(SurfacePure)
      .then(if (applySystemBarsPadding) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
      .testTag("invite_friends_page_root")
  ) {
    // Top Header: Circular Back button left + centered "Invite friends"
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .align(Alignment.CenterStart)
          .size(48.dp)
          .clip(CircleShape)
          .clickable(onClick = onBack)
          .testTag("invite_friends_back_button")
      ) {
        Surface(
          shape = CircleShape,
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.05f)),
          modifier = Modifier.size(38.dp)
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Settings",
              tint = CartInkPrimary,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }

      Text(
        text = "Invite friends",
        fontSize = 17.5.sp,
        fontWeight = FontWeight.Bold,
        color = CartInkPrimary,
        letterSpacing = (-0.2).sp,
        modifier = Modifier.align(Alignment.Center)
      )
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp)
    ) {
      Spacer(modifier = Modifier.height(10.dp))

      InviteChatBubblesArtwork(
        showSparkles = true,
        modifier = Modifier
          .size(width = 186.dp, height = 140.dp)
          .testTag("invite_friends_illustration")
      )

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "Let's share together!",
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = CartInkPrimary,
        textAlign = TextAlign.Center,
        letterSpacing = (-0.4).sp
      )

      Spacer(modifier = Modifier.height(8.dp))

      Text(
        text = "Share the fresh flavor, and get",
        fontSize = 13.5.sp,
        color = CartMutedLabel,
        textAlign = TextAlign.Center
      )
      Text(
        text = "rewards on your next order!",
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
        color = SettingsRewardCoral,
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(24.dp))

      // Box 1: Customize / Copy row matching screenshot
      Surface(
        onClick = {
          val nextIdx = (presetIndex + 1) % presets.size
          presetIndex = nextIdx
          inviteMessage = presets[nextIdx].second
          copyInviteText("Invite template updated & copied")
        },
        shape = RoundedCornerShape(16.dp),
        color = SettingsInputFill,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 52.dp)
          .testTag("invite_customize_row")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = presets[presetIndex].first,
            fontSize = 13.5.sp,
            color = CartMutedLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .clickable { copyInviteText("Invite copied to clipboard") }
              .testTag("invite_copy_button")
          ) {
            Icon(
              imageVector = Icons.Outlined.ContentCopy,
              contentDescription = "Copy invite message",
              tint = CartMutedLabel,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Box 2: Editable soft-grey message box matching screenshot
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SettingsInputFill,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 132.dp)
      ) {
        BasicTextField(
          value = inviteMessage,
          onValueChange = {
            inviteMessage = it
            feedbackLabel = null
          },
          textStyle = TextStyle(
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = CartMutedLabel
          ),
          cursorBrush = SolidColor(CartInkPrimary),
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp)
            .testTag("invite_message_input")
        )
      }

      if (!feedbackLabel.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = feedbackLabel!!,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Medium,
          color = CartInkPrimary,
          modifier = Modifier.testTag("invite_feedback_label")
        )
      }

      Spacer(modifier = Modifier.height(20.dp))
    }

    // Bottom primary dark pill CTA
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .clip(RoundedCornerShape(9999.dp))
          .background(
            brush = Brush.verticalGradient(
              colors = listOf(Color(0xFF343438), Color(0xFF141414))
            )
          )
          .clickable {
            copyInviteText("Invite copied & ready to share")
            runCatching {
              val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Join me on Peter Chapati")
                putExtra(Intent.EXTRA_TEXT, inviteMessage)
              }
              context.startActivity(
                Intent.createChooser(shareIntent, "Invite friends to Peter Chapati")
                  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              )
            }
          }
          .testTag("invite_send_button")
      ) {
        Text(
          text = "Send invite",
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold,
          color = SurfacePure
        )
      }
    }
  }
}

@Composable
internal fun ReportBugFullPage(
  onBack: () -> Unit,
  applySystemBarsPadding: Boolean = true,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  var issueSummary by remember { mutableStateOf("") }
  var statusText by remember { mutableStateOf<String?>(null) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(CartCanvasLight)
      .then(if (applySystemBarsPadding) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
      .testTag("report_bug_page_root")
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .align(Alignment.CenterStart)
          .size(48.dp)
          .clip(CircleShape)
          .clickable(onClick = onBack)
          .testTag("settings_subpage_back_button")
      ) {
        Surface(
          shape = CircleShape,
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.05f)),
          modifier = Modifier.size(38.dp)
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Settings",
              tint = CartInkPrimary,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }

      Text(
        text = "Report a bug",
        fontSize = 17.5.sp,
        fontWeight = FontWeight.Bold,
        color = CartInkPrimary,
        modifier = Modifier.align(Alignment.Center)
      )
    }

    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      SettingsGroupedCard {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(42.dp)
              .clip(CircleShape)
              .background(SettingsArrowCircleBg)
          ) {
            Icon(
              imageVector = Icons.Outlined.BugReport,
              contentDescription = null,
              tint = CartInkPrimary,
              modifier = Modifier.size(20.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Tell us what went wrong",
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              color = CartInkPrimary
            )
            Text(
              text = "Send details directly to our support team.",
              fontSize = 12.5.sp,
              color = CartMutedLabel
            )
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        border = BorderStroke(1.dp, CartDividerSubtle),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 140.dp)
      ) {
        Box(modifier = Modifier.padding(16.dp)) {
          if (issueSummary.isEmpty()) {
            Text(
              text = "Describe what happened and which screen you were on...",
              fontSize = 13.5.sp,
              color = CartMutedLabel
            )
          }
          BasicTextField(
            value = issueSummary,
            onValueChange = {
              issueSummary = it
              statusText = null
            },
            textStyle = TextStyle(
              fontSize = 14.sp,
              lineHeight = 20.sp,
              color = CartInkPrimary
            ),
            cursorBrush = SolidColor(CartInkPrimary),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 108.dp)
              .testTag("report_bug_input")
          )
        }
      }

      if (!statusText.isNullOrBlank()) {
        Text(
          text = statusText!!,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Medium,
          color = CartInkPrimary
        )
      }
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .clip(RoundedCornerShape(9999.dp))
          .background(CartInkPrimary)
          .clickable {
            val trimmed = issueSummary.trim()
            if (trimmed.isEmpty()) {
              statusText = "Please enter a brief description first."
              return@clickable
            }
            runCatching {
              val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              clipboard?.setPrimaryClip(ClipData.newPlainText("Bug Report", trimmed))
              val emailIntent = Intent(Intent.ACTION_SEND).apply {
                type = "message/rfc822"
                putExtra(Intent.EXTRA_EMAIL, arrayOf("support@peterchapati.co.tz"))
                putExtra(Intent.EXTRA_SUBJECT, "Peter Chapati App Bug Report")
                putExtra(Intent.EXTRA_TEXT, trimmed)
              }
              context.startActivity(
                Intent.createChooser(emailIntent, "Send bug report")
                  .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              )
            }
            statusText = "Bug report copied and ready to send."
          }
          .testTag("report_bug_send_button")
      ) {
        Text(
          text = "Send report",
          fontSize = 14.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = SurfacePure
        )
      }
    }
  }
}
