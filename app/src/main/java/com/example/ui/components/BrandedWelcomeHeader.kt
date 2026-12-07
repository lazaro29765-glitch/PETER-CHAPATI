package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

@androidx.annotation.DrawableRes
fun verifiedBadgeForRole(role: String?): Int {
  return when (com.example.data.UserSessionManager.normalizeRole(role)) {
    com.example.data.UserSessionManager.ROLE_DEVELOPER -> R.drawable.ic_verified_badge_gold
    com.example.data.UserSessionManager.ROLE_STAFF -> R.drawable.ic_verified_badge_green
    else -> R.drawable.ic_verified_badge_blue
  }
}

fun verifiedBadgeContentDescription(badgeDrawableRes: Int): String {
  return when (badgeDrawableRes) {
    R.drawable.ic_verified_badge_gold -> "Gold verified badge"
    R.drawable.ic_verified_badge_green -> "Green verified badge"
    else -> "Blue verified badge"
  }
}

/**
 * Shared top identity header displaying the user's avatar icon on the left,
 * "Welcome" above the username paired with a role-colored verified badge beside it,
 * and optional trailing actions.
 */
@Composable
fun BrandedWelcomeHeader(
  userName: String,
  modifier: Modifier = Modifier,
  userPhotoUrl: String? = null,
  onAvatarClick: (() -> Unit)? = null,
  onIdentityClick: (() -> Unit)? = null,
  cardTestTag: String = "branded_welcome_header",
  avatarTestTag: String = "branded_welcome_user_avatar",
  usernameTestTag: String = "branded_welcome_username",
  badgeTestTag: String = "branded_welcome_verified_badge",
  badgeDrawableRes: Int = R.drawable.ic_verified_badge_blue,
  trailingActions: (@Composable RowScope.() -> Unit)? = null
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier
        .weight(1f)
        .padding(vertical = 2.dp)
        .testTag(cardTestTag)
    ) {
      if (onAvatarClick != null) {
        IconButton(
          onClick = onAvatarClick,
          modifier = Modifier
            .size(48.dp)
            .testTag(avatarTestTag)
        ) {
          UserAvatar(
            name = userName,
            photoUrl = userPhotoUrl,
            size = 44.dp,
            contentDescription = "$userName profile"
          )
        }
      } else {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(48.dp)
            .testTag(avatarTestTag)
        ) {
          UserAvatar(
            name = userName,
            photoUrl = userPhotoUrl,
            size = 44.dp,
            contentDescription = "$userName profile"
          )
        }
      }

      val textColumnModifier = Modifier
        .weight(1f)
        .clip(RoundedCornerShape(10.dp))
        .let { base ->
          if (onIdentityClick != null) base.clickable(onClick = onIdentityClick) else base
        }
        .padding(horizontal = 4.dp, vertical = 2.dp)

      Column(
        verticalArrangement = Arrangement.Center,
        modifier = textColumnModifier
      ) {
        Text(
          text = "Welcome",
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          color = TextSubdued,
          lineHeight = 14.sp
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          Text(
            text = userName,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
              .weight(1f, fill = false)
              .testTag(usernameTestTag)
          )
          Image(
            painter = painterResource(id = badgeDrawableRes),
            contentDescription = verifiedBadgeContentDescription(badgeDrawableRes),
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .size(18.dp)
              .testTag(badgeTestTag)
          )
        }
      }
    }

    if (trailingActions != null) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        content = trailingActions
      )
    }
  }
}
