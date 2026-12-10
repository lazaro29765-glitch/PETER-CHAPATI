package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MenuRepository
import com.example.data.StorefrontConfigRepository
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AdminNotificationSettingsSection(
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val activeAnnouncement by StorefrontConfigRepository.activeAnnouncementFlow.collectAsState()
  val menuItems by MenuRepository.menuItemsFlow.collectAsState()

  var selectedBadge by remember { mutableStateOf("Announcement") }
  var title by remember { mutableStateOf("") }
  var message by remember { mutableStateOf("") }
  var selectedTargetItemId by remember { mutableStateOf<String?>(null) }
  var isPosting by remember { mutableStateOf(false) }
  var postError by remember { mutableStateOf<AppError?>(null) }
  var postedConfirmation by remember { mutableStateOf(false) }

  LaunchedEffect(postedConfirmation) {
    if (postedConfirmation) {
      delay(3000L)
      postedConfirmation = false
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    if (activeAnnouncement != null && activeAnnouncement!!.isActive) {
      val live = activeAnnouncement!!
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFF3F4F6),
        border = BorderStroke(1.dp, BrandBlue.copy(alpha = 0.25f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1, triggerKey = "active_announcement")
          .testTag("admin_active_announcement_card")
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = BrandBlue,
                modifier = Modifier.size(18.dp)
              )
              Text(
                text = "Live Pop-Up Notification",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = BrandBlue
              )
            }

            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = Color(0xFFDCFCE7)
            ) {
              Text(
                text = live.badgeText,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF047857),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
              )
            }
          }

          Text(
            text = live.title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = live.message,
            fontSize = 12.5.sp,
            color = TextSubdued,
            lineHeight = 17.sp
          )

          OutlinedButton(
            enabled = !isPosting,
            onClick = {
              isPosting = true
              postError = null
              coroutineScope.launch {
                val res = StorefrontConfigRepository.clearCustomerAnnouncement(context)
                isPosting = false
                if (res.isFailure) {
                  postError = AppErrorMapper.fromThrowable(res.exceptionOrNull(), ErrorContext.ADMIN_SETTINGS)
                }
              }
            },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("admin_clear_notification_button")
          ) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Stop Showing Pop-Up", fontSize = 13.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(
          index = if (activeAnnouncement?.isActive == true) 2 else 1,
          triggerKey = "notification_composer"
        )
        .testTag("admin_notification_settings_card")
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.Campaign,
            contentDescription = null,
            tint = BrandBlue,
            modifier = Modifier.size(22.dp)
          )
          Text(
            text = "Post Customer Pop-Up",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        Text(
          text = "Send an announcement that appears right in front of the customer app until dismissed.",
          fontSize = 12.sp,
          color = TextSubdued,
          lineHeight = 16.sp
        )

        Text(
          text = "Pop-Up Tag",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextOnSurface
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          listOf("Announcement", "Special Offer", "Fresh Batch", "Notice").forEach { badge ->
            val selected = selectedBadge == badge
            Surface(
              onClick = { selectedBadge = badge },
              shape = RoundedCornerShape(9999.dp),
              color = if (selected) BrandBlue else SecondaryContainer,
              modifier = Modifier.heightIn(min = 36.dp)
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
              ) {
                Text(
                  text = badge,
                  fontSize = 12.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  color = if (selected) SurfacePure else TextOnSurface
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = {
            title = it
            postError = null
          },
          label = { Text("Notification Title") },
          placeholder = { Text("e.g. Fresh Chapati Batch Ready!") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_notification_title_input")
        )

        OutlinedTextField(
          value = message,
          onValueChange = {
            message = it
            postError = null
          },
          label = { Text("Notification Message") },
          placeholder = { Text("Write a clear message customers will see in the pop-up...") },
          minLines = 3,
          maxLines = 5,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_notification_message_input")
        )

        Text(
          text = "Optional Action Button (Link a Dish)",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextOnSurface
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          val noneSelected = selectedTargetItemId == null
          Surface(
            onClick = { selectedTargetItemId = null },
            shape = RoundedCornerShape(9999.dp),
            color = if (noneSelected) BrandBlue else SecondaryContainer,
            modifier = Modifier.heightIn(min = 36.dp)
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
              Text(
                text = "Dismiss Only",
                fontSize = 12.sp,
                fontWeight = if (noneSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (noneSelected) SurfacePure else TextOnSurface
              )
            }
          }

          menuItems.forEach { product ->
            val selected = selectedTargetItemId == product.id
            Surface(
              onClick = { selectedTargetItemId = product.id },
              shape = RoundedCornerShape(9999.dp),
              color = if (selected) BrandBlue else SecondaryContainer,
              modifier = Modifier.heightIn(min = 36.dp)
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
              ) {
                Text(
                  text = "Order ${product.name}",
                  fontSize = 12.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  color = if (selected) SurfacePure else TextOnSurface
                )
              }
            }
          }
        }

        postError?.let { err ->
          AppInlineErrorBanner(
            title = err.title,
            message = err.message,
            isNetworkError = err.category == ErrorCategory.NETWORK,
            testTag = "admin_notification_error"
          )
        }

        if (postedConfirmation) {
          Text(
            text = "Pop-up notification posted to customers",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF047857),
            modifier = Modifier.testTag("admin_notification_posted_confirmation")
          )
        }

        Button(
          enabled = !isPosting,
          onClick = {
            val cleanTitle = title.trim()
            val cleanMsg = message.trim()
            if (cleanTitle.isBlank()) {
              postError = AppError(
                title = "Title Required",
                message = "Please enter a title for your pop-up notification.",
                category = ErrorCategory.VALIDATION,
                canRetry = false
              )
              return@Button
            }
            if (cleanMsg.isBlank()) {
              postError = AppError(
                title = "Message Required",
                message = "Please enter the message customers should see.",
                category = ErrorCategory.VALIDATION,
                canRetry = false
              )
              return@Button
            }

            isPosting = true
            postError = null
            coroutineScope.launch {
              val res = StorefrontConfigRepository.publishCustomerAnnouncement(
                context = context,
                title = cleanTitle,
                message = cleanMsg,
                badgeText = selectedBadge,
                actionLabel = if (selectedTargetItemId != null) "Order Now" else "",
                targetItemId = selectedTargetItemId
              )
              isPosting = false
              if (res.isSuccess) {
                title = ""
                message = ""
                postedConfirmation = true
              } else {
                postError = AppErrorMapper.fromThrowable(res.exceptionOrNull(), ErrorContext.ADMIN_SETTINGS)
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(vertical = 12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("admin_post_notification_button")
        ) {
          if (isPosting) {
            CircularProgressIndicator(
              color = Color.White,
              strokeWidth = 2.dp,
              modifier = Modifier
                .size(18.dp)
                .semantics { contentDescription = "Posting announcement" }
            )
            Spacer(modifier = Modifier.width(8.dp))
          }
          Text(
            text = "Post Pop-Up Notification",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }
    }
  }
}
