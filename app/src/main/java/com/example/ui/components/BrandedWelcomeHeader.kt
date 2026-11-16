package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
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
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

/**
 * Shared branded top identity header displaying the Peter Chapati company logo on the left,
 * "Welcome" above the username paired with the blue verified badge on the right, and optional trailing actions.
 */
@Composable
fun BrandedWelcomeHeader(
  userName: String,
  modifier: Modifier = Modifier,
  onIdentityClick: (() -> Unit)? = null,
  cardTestTag: String = "branded_welcome_header",
  logoTestTag: String = "branded_welcome_logo",
  usernameTestTag: String = "branded_welcome_username",
  badgeTestTag: String = "branded_welcome_verified_badge",
  trailingActions: (@Composable RowScope.() -> Unit)? = null
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    val identityModifier = Modifier
      .weight(1f)
      .clip(RoundedCornerShape(12.dp))
      .let { base ->
        if (onIdentityClick != null) base.clickable(onClick = onIdentityClick) else base
      }
      .padding(vertical = 2.dp, horizontal = 2.dp)
      .testTag(cardTestTag)

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      modifier = identityModifier
    ) {
      Surface(
        shape = CircleShape,
        color = SurfacePure,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.65f)),
        modifier = Modifier
          .size(46.dp)
          .testTag(logoTestTag)
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxSize()
            .padding(5.dp)
        ) {
          Image(
            painter = painterResource(id = R.drawable.peter_chapati_splash_logo),
            contentDescription = "Peter Chapati Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
          )
        }
      }

      Column(verticalArrangement = Arrangement.Center) {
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
            painter = painterResource(id = R.drawable.ic_verified_badge_blue),
            contentDescription = "Verified badge",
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
