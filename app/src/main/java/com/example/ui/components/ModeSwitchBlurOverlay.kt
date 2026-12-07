package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.UserSessionManager
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

/**
 * Static circular revolving-arrows icon button placed directly after the username in Settings
 * for Staff and Developer accounts to change active view mode. Never shown to default Customers.
 */
@Composable
fun RevolvingModeChangeButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String = "settings_mode_switch_icon"
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = BrandBlue.copy(alpha = 0.12f),
    border = BorderStroke(1.dp, BrandBlue.copy(alpha = 0.28f)),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .size(28.dp)
      .testTag(testTag)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.fillMaxSize()
    ) {
      Icon(
        imageVector = Icons.Default.Autorenew,
        contentDescription = "Change mode",
        tint = BrandBlue,
        modifier = Modifier.size(16.dp)
      )
    }
  }
}

private data class SwitchableModeOption(
  val roleKey: String,
  val title: String,
  val subtitle: String,
  @param:DrawableRes val badgeRes: Int,
  val testTag: String
)

/**
 * Frosted-glass overlay shown over the blurred screen when changing modes.
 * Displays only the modes the signed-in user is authorized to enter:
 * - Developer: Developer Mode, Staff Mode, Customer Mode
 * - Staff: Staff Mode, Customer Mode
 */
@Composable
fun ModeSwitchBlurOverlay(
  authorizedRole: String,
  currentActiveMode: String,
  onSelectMode: (String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier
) {
  val normalizedAuth = UserSessionManager.normalizeRole(authorizedRole)
  val normalizedCurrent = UserSessionManager.normalizeRole(currentActiveMode)
  if (normalizedAuth != UserSessionManager.ROLE_DEVELOPER &&
    normalizedAuth != UserSessionManager.ROLE_STAFF
  ) {
    return
  }

  BackHandler(onBack = onDismiss)

  val options = remember(normalizedAuth) {
    buildList {
      if (normalizedAuth == UserSessionManager.ROLE_DEVELOPER) {
        add(
          SwitchableModeOption(
            roleKey = UserSessionManager.ROLE_DEVELOPER,
            title = "Developer Mode",
            subtitle = "Menus, banners, analytics & team tools",
            badgeRes = R.drawable.ic_verified_badge_gold,
            testTag = "mode_option_developer"
          )
        )
      }
      add(
        SwitchableModeOption(
          roleKey = UserSessionManager.ROLE_STAFF,
          title = "Staff Mode",
          subtitle = "Confirm orders, scan QR codes & customers",
          badgeRes = R.drawable.ic_verified_badge_green,
          testTag = "mode_option_staff"
        )
      )
      add(
        SwitchableModeOption(
          roleKey = UserSessionManager.ROLE_CUSTOMER,
          title = "Customer Mode",
          subtitle = "Order food and track your deliveries",
          badgeRes = R.drawable.ic_verified_badge_blue,
          testTag = "mode_option_customer"
        )
      )
    }
  }

  val scrimBrush = remember {
    Brush.verticalGradient(
      colors = listOf(
        Color(0xFFFAF8F1).copy(alpha = 0.54f),
        Color(0xFFE0F2FE).copy(alpha = 0.42f),
        Color(0xFFFAF8F1).copy(alpha = 0.58f)
      )
    )
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .background(scrimBrush)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onDismiss
      )
      .statusBarsPadding()
      .padding(horizontal = 24.dp)
      .testTag("mode_switcher_overlay")
  ) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = SurfacePure,
      shadowElevation = 14.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 420.dp)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {}
        )
        .testTag("mode_switcher_card")
    ) {
      Column(
        modifier = Modifier.padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Switch Mode",
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            Text(
              text = "Select the view mode you want to open",
              fontSize = 12.sp,
              color = TextSubdued
            )
          }
          Surface(
            shape = CircleShape,
            color = BackgroundCream,
            modifier = Modifier.size(40.dp)
          ) {
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .fillMaxSize()
                .testTag("mode_switcher_close_button")
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close mode switcher",
                tint = TextOnSurface,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(2.dp))

        options.forEach { option ->
          val isCurrent = option.roleKey == normalizedCurrent
          Surface(
            onClick = {
              if (isCurrent) {
                onDismiss()
              } else {
                onSelectMode(option.roleKey)
              }
            },
            shape = RoundedCornerShape(16.dp),
            color = if (isCurrent) BrandBlue.copy(alpha = 0.08f) else BackgroundCream.copy(alpha = 0.6f),
            border = BorderStroke(
              width = if (isCurrent) 1.5.dp else 1.dp,
              color = if (isCurrent) BrandBlue else BorderMuted.copy(alpha = 0.75f)
            ),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 64.dp)
              .testTag(option.testTag)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(38.dp)
                  .clip(CircleShape)
                  .background(SurfacePure)
              ) {
                Image(
                  painter = painterResource(id = option.badgeRes),
                  contentDescription = option.title,
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.size(22.dp)
                )
              }

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                Text(
                  text = option.title,
                  fontSize = 14.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextOnSurface
                )
                Text(
                  text = option.subtitle,
                  fontSize = 11.5.sp,
                  color = TextSubdued,
                  lineHeight = 15.sp
                )
              }

              if (isCurrent) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Surface(
                    shape = RoundedCornerShape(9999.dp),
                    color = BrandBlue.copy(alpha = 0.14f)
                  ) {
                    Text(
                      text = "Current",
                      fontSize = 10.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = BrandBlue,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                  }
                  Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Active mode",
                    tint = BrandBlue,
                    modifier = Modifier.size(18.dp)
                  )
                }
              } else {
                Icon(
                  imageVector = Icons.Default.ChevronRight,
                  contentDescription = "Switch to ${option.title}",
                  tint = TextSubdued,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
          }
        }
      }
    }
  }
}
