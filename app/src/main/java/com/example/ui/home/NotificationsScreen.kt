package com.example.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TakeoutDining
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.data.firebase.CustomerAnnouncement
import com.example.model.ActiveOrder
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

private val NotifEmerald = Color(0xFF059669)
private val NotifAmber = Color(0xFFD97706)

/**
 * Full-screen customer Notifications view fitting the entire viewport.
 * Displays live kitchen announcements and per-order status updates cleanly without dialogs or sheets.
 */
@Composable
fun NotificationsScreen(
  activeOrders: List<ActiveOrder> = emptyList(),
  activeOrder: ActiveOrder? = null,
  activeAnnouncement: CustomerAnnouncement? = null,
  onDismiss: () -> Unit,
  onViewOrders: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onDismiss)

  val ordersList = remember(activeOrders, activeOrder) {
    if (activeOrders.isNotEmpty()) activeOrders
    else if (activeOrder != null) listOf(activeOrder)
    else emptyList()
  }
  val announcement = activeAnnouncement?.takeIf { it.isActive && it.title.isNotBlank() }
  val totalAlertCount = ordersList.size + if (announcement != null) 1 else 0

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .pointerInput(Unit) {}
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("notifications_full_screen")
  ) {
    // Full-screen Top App Bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .size(48.dp)
            .testTag("notifications_back_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            tint = TextOnSurface
          )
        }
        Text(
          text = "Notifications",
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )
      }

      if (totalAlertCount > 0) {
        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = BrandBlue.copy(alpha = 0.12f),
          modifier = Modifier.padding(end = 8.dp)
        ) {
          Text(
            text = "$totalAlertCount new",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = BrandBlue,
            modifier = Modifier
              .padding(horizontal = 12.dp, vertical = 5.dp)
              .testTag("notifications_count_badge")
          )
        }
      }
    }

    HorizontalDivider(color = BorderMuted.copy(alpha = 0.35f))

    if (totalAlertCount == 0) {
      val notifContext = LocalContext.current
      val reduceMotion = remember(notifContext) { isReducedMotionEnabled(notifContext) }
      val emptyNotifComposition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.empty_state_orders)
      )
      val emptyNotifProgress by animateLottieCompositionAsState(
        composition = emptyNotifComposition,
        iterations = LottieConstants.IterateForever,
        isPlaying = !reduceMotion
      )
      val displayProgress = if (reduceMotion) 0.35f else emptyNotifProgress

      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(horizontal = 32.dp)
          .testTag("notifications_empty_state")
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "notifications_empty")
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(136.dp)
              .semantics { contentDescription = "No notifications animation" }
              .testTag("notifications_empty_lottie")
          ) {
            LottieAnimation(
              composition = emptyNotifComposition,
              progress = { displayProgress },
              modifier = Modifier.fillMaxSize()
            )
          }
          Text(
            text = "No new notifications",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            textAlign = TextAlign.Center
          )
          Text(
            text = "Place an order from the menu to receive live kitchen progress updates and announcements here.",
            fontSize = 13.5.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
          )
        }
      }
    } else {
      val notifListState = rememberLazyListState()
      ScrollRevealContainer(listState = notifListState) { viewportModifier ->
      LazyColumn(
        state = notifListState,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .then(viewportModifier)
          .testTag("notifications_list")
      ) {
        if (announcement != null) {
          item(key = "active_announcement") {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = Color(0xFFF3F4F6),
              border = BorderStroke(1.dp, BrandBlue.copy(alpha = 0.22f)),
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(index = 0)
                .testTag("notification_announcement_card")
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(BrandBlue.copy(alpha = 0.14f))
                ) {
                  Icon(
                    imageVector = Icons.Default.Campaign,
                    contentDescription = null,
                    tint = BrandBlue,
                    modifier = Modifier.size(20.dp)
                  )
                }
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Text(
                    text = announcement.title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandBlue
                  )
                  if (announcement.message.isNotBlank()) {
                    Text(
                      text = announcement.message,
                      fontSize = 13.sp,
                      color = TextOnSurface,
                      lineHeight = 19.sp
                    )
                  }
                }
              }
            }
          }
        }

        itemsIndexed(
          items = ordersList,
          key = { index, order -> "${order.orderNumber}_${index}" }
        ) { idx, order ->
          val style = resolveOrderNotificationStyle(order)
          Surface(
            onClick = onViewOrders,
            shape = RoundedCornerShape(18.dp),
            color = SurfacePure,
            shadowElevation = 1.dp,
            border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = idx + 1)
              .testTag("notification_order_card_${order.orderNumber}")
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.Top
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(style.accentColor.copy(alpha = 0.12f))
              ) {
                Icon(
                  imageVector = style.icon,
                  contentDescription = null,
                  tint = style.accentColor,
                  modifier = Modifier.size(20.dp)
                )
              }

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = style.title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = style.accentColor
                  )
                  Text(
                    text = order.orderNumber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSubdued,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Text(
                  text = style.body,
                  fontSize = 13.sp,
                  color = TextOnSurface,
                  lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = "Status: ${order.status} · ${order.orderedTime}",
                  fontSize = 11.5.sp,
                  color = TextSubdued
                )
              }
            }
          }
        }
      }
      }

      if (ordersList.isNotEmpty()) {
        Surface(
          color = SurfacePure,
          shadowElevation = 6.dp,
          modifier = Modifier.fillMaxWidth()
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 14.dp)
          ) {
            Button(
              onClick = onViewOrders,
              colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("view_orders_notification_button")
            ) {
              Text(
                text = if (ordersList.size > 1) "View All Orders (${ordersList.size})" else "View Order",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }
      }
    }
  }
}

private data class OrderNotificationStyle(
  val title: String,
  val body: String,
  val accentColor: Color,
  val icon: ImageVector
)

private fun resolveOrderNotificationStyle(order: ActiveOrder): OrderNotificationStyle {
  return when {
    order.status in listOf("READY", "OUT_FOR_DELIVERY") -> OrderNotificationStyle(
      title = "Order Ready",
      body = "Order ${order.orderNumber} is ready for collection.",
      accentColor = NotifEmerald,
      icon = Icons.Default.TakeoutDining
    )
    order.status == "PREPARING" -> OrderNotificationStyle(
      title = "Order in Kitchen",
      body = "Order ${order.orderNumber} is being prepared.",
      accentColor = BrandBlue,
      icon = Icons.Default.Restaurant
    )
    order.paymentStatus in listOf("PAID", "VERIFIED") || order.status in listOf("ACCEPTED", "PAYMENT_VERIFIED") -> OrderNotificationStyle(
      title = "Order Accepted",
      body = "Order ${order.orderNumber} has been accepted.",
      accentColor = BrandBlue,
      icon = Icons.Default.CheckCircle
    )
    else -> OrderNotificationStyle(
      title = "Order Received",
      body = "Order ${order.orderNumber} has been placed and is awaiting review.",
      accentColor = NotifAmber,
      icon = Icons.Default.Schedule
    )
  }
}
