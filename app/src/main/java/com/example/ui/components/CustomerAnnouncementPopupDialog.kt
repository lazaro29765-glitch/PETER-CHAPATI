package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.firebase.CustomerAnnouncement
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.RoyalBlueDark
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

@Composable
fun CustomerAnnouncementPopupDialog(
  announcement: CustomerAnnouncement,
  onDismiss: () -> Unit,
  onActionClick: ((String) -> Unit)? = null
) {
  BackHandler(onBack = onDismiss)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .zIndex(50f)
      .background(Color.Black.copy(alpha = 0.54f))
      .systemBarsPadding()
      .imePadding()
      .testTag("customer_announcement_popup_backdrop"),
    contentAlignment = Alignment.Center
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss
        )
    )

    Surface(
      shape = RoundedCornerShape(28.dp),
      color = SurfacePure,
      shadowElevation = 14.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .widthIn(max = 420.dp)
        .pointerInput(Unit) {
          detectTapGestures { /* Absorb taps inside popup card */ }
        }
        .staggeredEntrance(
          index = 0,
          offsetY = 16.dp,
          triggerKey = announcement.id
        )
        .testTag("customer_announcement_popup_dialog")
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Branded Blue Header Banner with Badge and Cancel Icon
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.linearGradient(
                colors = listOf(BrandBlue, RoyalBlueDark)
              )
            )
            .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .offset(x = 24.dp, y = 26.dp)
              .size(86.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.08f))
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.18f),
                modifier = Modifier.size(42.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                  )
                }
              }

              Surface(
                shape = RoundedCornerShape(9999.dp),
                color = Color.White.copy(alpha = 0.22f)
              ) {
                Text(
                  text = announcement.badgeText.ifBlank { "Announcement" },
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
              }
            }

            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .size(48.dp)
                .testTag("customer_popup_close_icon")
            ) {
              Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.size(32.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancel notification",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }
          }
        }

        // Message Body
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 20.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(
            text = announcement.title,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            lineHeight = 24.sp,
            modifier = Modifier
              .staggeredEntrance(index = 1, triggerKey = announcement.id)
              .testTag("customer_popup_title")
          )

          Text(
            text = announcement.message,
            fontSize = 14.sp,
            color = TextSubdued,
            lineHeight = 20.sp,
            modifier = Modifier
              .staggeredEntrance(index = 2, triggerKey = announcement.id)
              .testTag("customer_popup_message")
          )

          Spacer(modifier = Modifier.height(6.dp))

          val linkedId = announcement.targetItemId?.takeIf { it.isNotBlank() }
          if (linkedId != null && onActionClick != null) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(index = 3, triggerKey = announcement.id),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, BorderMuted),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("customer_popup_cancel_button")
              ) {
                Text(
                  text = "Cancel",
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = TextSubdued
                )
              }

              Button(
                onClick = { onActionClick(linkedId) },
                colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                  .weight(1.3f)
                  .heightIn(min = 48.dp)
                  .testTag("customer_popup_action_button")
              ) {
                Text(
                  text = announcement.actionLabel.ifBlank { "Order Now" },
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White
                )
              }
            }
          } else {
            Button(
              onClick = onDismiss,
              colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(index = 3, triggerKey = announcement.id)
                .heightIn(min = 48.dp)
                .testTag("customer_popup_cancel_button")
            ) {
              Text(
                text = "Cancel",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
            }
          }
        }
      }
    }
  }
}
