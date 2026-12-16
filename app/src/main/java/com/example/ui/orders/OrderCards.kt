package com.example.ui.orders

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.util.ClipboardUtils
import com.example.util.FormatUtils
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MenuRepository
import com.example.data.firebase.OrderQrEligibility
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.model.PastOrder
import com.example.ui.components.MenuFoodImage
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CartCurrencyAccent
import com.example.ui.theme.CartDividerSubtle
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.CartSoftControlBg
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val CardBorderStroke = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f))
private val StatusGreenContainer = Color(0xFFECFDF5)
private val StatusGreenContent = Color(0xFF047857)
private val StatusGreenBorder = Color(0xFFA7F3D0)
private val StatusAmberContainer = Color(0xFFFFFBEB)
private val StatusAmberContent = Color(0xFF92400E)
private val StatusAmberBorder = Color(0xFFFDE68A)
private val StatusRedContainer = Color(0xFFFEF2F2)
private val StatusRedBorder = Color(0xFFFECACA)

internal data class OrderStatusStyle(
  val label: String,
  val containerColor: Color,
  val contentColor: Color,
  val borderColor: Color
)

internal fun resolveOrderStatusStyle(order: ActiveOrder): OrderStatusStyle {
  val upperStatus = order.status.trim().uppercase(Locale.US)
  val upperPayment = order.paymentStatus.trim().uppercase(Locale.US)
  return when {
    upperStatus == "REJECTED" || upperPayment == "REJECTED" -> OrderStatusStyle(
      label = "Rejected",
      containerColor = StatusRedContainer,
      contentColor = ErrorRed,
      borderColor = StatusRedBorder
    )
    upperPayment in listOf("FAILED", "EXPIRED") -> OrderStatusStyle(
      label = if (upperPayment == "EXPIRED") "Payment Expired" else "Payment Failed",
      containerColor = StatusRedContainer,
      contentColor = ErrorRed,
      borderColor = StatusRedBorder
    )
    upperStatus == "CANCELLED" -> OrderStatusStyle(
      label = "Cancelled",
      containerColor = StatusRedContainer,
      contentColor = ErrorRed,
      borderColor = StatusRedBorder
    )
    upperStatus == "COMPLETED" -> OrderStatusStyle(
      label = if (order.isDineIn) "Seated / Completed" else "Delivered",
      containerColor = StatusGreenContainer,
      contentColor = StatusGreenContent,
      borderColor = StatusGreenBorder
    )
    upperStatus == "OUT_FOR_DELIVERY" -> OrderStatusStyle(
      label = "Out for Delivery",
      containerColor = StatusGreenContainer,
      contentColor = StatusGreenContent,
      borderColor = StatusGreenBorder
    )
    upperStatus == "READY" -> OrderStatusStyle(
      label = "Ready",
      containerColor = StatusGreenContainer,
      contentColor = StatusGreenContent,
      borderColor = StatusGreenBorder
    )
    upperPayment in listOf("PAID", "VERIFIED") || upperStatus in listOf("PAYMENT_VERIFIED", "ACCEPTED", "PREPARING") ->
      OrderStatusStyle(
        label = "Cooking",
        containerColor = StatusAmberContainer,
        contentColor = StatusAmberContent,
        borderColor = StatusAmberBorder
      )
    upperPayment == "PROCESSING" -> OrderStatusStyle(
      label = "Awaiting PIN",
      containerColor = BrandBlue.copy(alpha = 0.10f),
      contentColor = BrandBlue,
      borderColor = BrandBlue.copy(alpha = 0.25f)
    )
    else -> OrderStatusStyle(
      label = "Placed",
      containerColor = BrandBlue.copy(alpha = 0.10f),
      contentColor = BrandBlue,
      borderColor = BrandBlue.copy(alpha = 0.25f)
    )
  }
}

internal fun formatOrderDateTime(createdAtMillis: Long?, orderedTime: String): String {
  val cleanTime = orderedTime.trim().ifBlank { "Just now" }
  if (createdAtMillis == null || createdAtMillis <= 0L) return cleanTime

  val nowCal = Calendar.getInstance()
  val orderCal = Calendar.getInstance().apply { timeInMillis = createdAtMillis }
  val yesterdayCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }

  val dateLabel = when {
    nowCal.get(Calendar.YEAR) == orderCal.get(Calendar.YEAR) &&
      nowCal.get(Calendar.DAY_OF_YEAR) == orderCal.get(Calendar.DAY_OF_YEAR) -> "Today"
    yesterdayCal.get(Calendar.YEAR) == orderCal.get(Calendar.YEAR) &&
      yesterdayCal.get(Calendar.DAY_OF_YEAR) == orderCal.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
    else -> FormatUtils.formatShortDate(createdAtMillis)
  }
  val timeLabel = if (orderedTime.isNotBlank()) {
    cleanTime
  } else {
    FormatUtils.formatTimeShortAmPm(createdAtMillis)
  }
  return "$dateLabel · $timeLabel"
}

internal fun formatItemsHeadline(items: List<CartItem>): String {
  if (items.isEmpty()) return "Order items"
  val preview = items.take(2).joinToString(", ") { "${it.quantity}x ${it.name}" }
  val remaining = items.size - 2
  return if (remaining > 0) "$preview +$remaining more" else preview
}

@Composable
internal fun OrderFoodThumbnail(
  items: List<CartItem>,
  contentDescription: String,
  size: Dp = 60.dp,
  modifier: Modifier = Modifier
) {
  val leadItem = items.firstOrNull()
  val totalPieces = remember(items) { items.sumOf { it.quantity.coerceAtLeast(1) } }
  val fallbackRes = remember(leadItem?.menuItemCode, leadItem?.imageRes) {
    leadItem?.imageRes?.takeIf { it != 0 }
      ?: MenuRepository.getImageResForCode(leadItem?.menuItemCode ?: "chapati")
  }
  val resolvedUrl = remember(leadItem?.imageUrl, leadItem?.menuItemCode) {
    leadItem?.imageUrl ?: MenuRepository.getImageUrlForCode(leadItem?.menuItemCode ?: "chapati")
  }

  Box(modifier = modifier.size(size)) {
    Surface(
      shape = CircleShape,
      color = CartSoftControlBg,
      border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.05f)),
      modifier = Modifier.fillMaxSize()
    ) {
      MenuFoodImage(
        imageRes = fallbackRes,
        imageUrl = resolvedUrl,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxSize()
          .clip(CircleShape)
      )
    }

    if (items.size > 1 || totalPieces > 1) {
      Surface(
        shape = RoundedCornerShape(9999.dp),
        color = CartInkPrimary.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, SurfacePure),
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(1.dp)
      ) {
        Text(
          text = if (items.size > 1) "${items.size} items" else "x$totalPieces",
          fontSize = 9.sp,
          fontWeight = FontWeight.Bold,
          color = SurfacePure,
          modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
      }
    }
  }
}

@Composable
internal fun OverlappingOrderFoodThumbnails(
  items: List<CartItem>,
  orderNumber: String,
  thumbSize: Dp = 46.dp,
  overlapOffset: Dp = 28.dp,
  maxVisible: Int = 5,
  modifier: Modifier = Modifier
) {
  val displayItems = remember(items, maxVisible) {
    if (items.isEmpty()) {
      listOf(
        CartItem(
          id = "fallback",
          menuItemCode = "chapati",
          name = "Order item",
          description = "",
          unitPrice = 0,
          quantity = 1,
          imageRes = R.drawable.food_chapati
        )
      )
    } else {
      items.take(maxVisible)
    }
  }
  val overflowCount = (items.size - maxVisible).coerceAtLeast(0)
  val slotCount = displayItems.size + if (overflowCount > 0) 1 else 0
  val totalWidth = thumbSize + overlapOffset * (slotCount - 1).coerceAtLeast(0)

  Box(
    modifier = modifier
      .width(totalWidth)
      .height(thumbSize)
  ) {
    displayItems.forEachIndexed { idx, item ->
      val fallbackRes = remember(item.menuItemCode, item.imageRes) {
        item.imageRes.takeIf { it != 0 }
          ?: MenuRepository.getImageResForCode(item.menuItemCode)
      }
      val resolvedUrl = remember(item.imageUrl, item.menuItemCode) {
        item.imageUrl ?: MenuRepository.getImageUrlForCode(item.menuItemCode)
      }
      Surface(
        shape = CircleShape,
        color = CartSoftControlBg,
        border = BorderStroke(2.dp, SurfacePure),
        shadowElevation = 1.dp,
        modifier = Modifier
          .offset(x = overlapOffset * idx)
          .size(thumbSize)
          .zIndex(idx.toFloat())
          .testTag("active_order_thumbnail_item_${orderNumber}_$idx")
      ) {
        MenuFoodImage(
          imageRes = fallbackRes,
          imageUrl = resolvedUrl,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
        )
      }
    }

    if (overflowCount > 0) {
      Surface(
        shape = CircleShape,
        color = CartInkPrimary,
        border = BorderStroke(2.dp, SurfacePure),
        shadowElevation = 1.dp,
        modifier = Modifier
          .offset(x = overlapOffset * displayItems.size)
          .size(thumbSize)
          .zIndex(displayItems.size.toFloat())
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Text(
            text = "+$overflowCount",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = SurfacePure,
            maxLines = 1
          )
        }
      }
    }
  }
}

@Composable
internal fun MinimalistOrderProgressBar(
  status: String,
  paymentStatus: String = "PENDING_VERIFICATION",
  onReadyClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }

  val upperStatus = status.trim().uppercase(Locale.US)
  val upperPayment = paymentStatus.trim().uppercase(Locale.US)
  val isStep3Active = upperStatus in listOf("READY", "OUT_FOR_DELIVERY", "COMPLETED")
  val isTerminalNegative = upperStatus in listOf("REJECTED", "CANCELLED") || upperPayment in listOf("REJECTED", "FAILED", "EXPIRED")
  val isStep2Active = !isTerminalNegative && (
    upperPayment in listOf("PAID", "VERIFIED") ||
      upperStatus in listOf("PAYMENT_VERIFIED", "ACCEPTED", "PREPARING", "READY", "OUT_FOR_DELIVERY", "COMPLETED")
    )

  if (isStep3Active) {
    val waveTransition = rememberInfiniteTransition(label = "ready_humming_signal")
    val wave1 by waveTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1900, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "ready_wave_1"
    )
    val wave2 by waveTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1900, easing = LinearEasing),
        repeatMode = RepeatMode.Restart,
        initialStartOffset = StartOffset(950)
      ),
      label = "ready_wave_2"
    )

    Box(
      modifier = modifier
        .fillMaxWidth()
        .padding(top = 2.dp),
      contentAlignment = Alignment.Center
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(84.dp)
      ) {
        Canvas(
          modifier = Modifier
            .fillMaxSize()
            .testTag("active_order_ready_waves")
        ) {
          val baseRadius = 28.dp.toPx()
          val maxRadius = (size.minDimension / 2f) - 2.dp.toPx()
          val strokeWidthPx = 1.6.dp.toPx()

          if (reduceMotion) {
            drawCircle(
              color = Color.Black.copy(alpha = 0.14f),
              radius = baseRadius + (maxRadius - baseRadius) * 0.45f,
              style = Stroke(width = strokeWidthPx)
            )
          } else {
            listOf(wave1, wave2).forEach { progress ->
              val eased = 1f - (1f - progress) * (1f - progress)
              val radius = baseRadius + (maxRadius - baseRadius) * eased
              val alpha = (1f - progress) * 0.28f
              if (alpha > 0.01f) {
                drawCircle(
                  color = Color.Black.copy(alpha = alpha),
                  radius = radius,
                  style = Stroke(width = strokeWidthPx)
                )
              }
            }
          }
        }

        Surface(
          onClick = { onReadyClick?.invoke() },
          shape = CircleShape,
          color = Color.Black,
          shadowElevation = 2.dp,
          modifier = Modifier
            .size(56.dp)
            .semantics {
              contentDescription = "Order ready. Tap to contact kitchen via WhatsApp or call"
              role = Role.Button
            }
            .testTag("active_order_ready_badge")
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
          ) {
            Text(
              text = "Ready",
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
              maxLines = 1,
              softWrap = false,
              textAlign = TextAlign.Center
            )
          }
        }
      }
    }
    return
  }

  val targetFraction = if (isStep2Active) 0.50f else 0.12f
  val animatedFraction by animateFloatAsState(
    targetValue = targetFraction,
    animationSpec = tween(durationMillis = if (reduceMotion) 1 else 420),
    label = "minimalist_order_progress_fraction"
  )

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(7.dp)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(10.dp),
      contentAlignment = Alignment.CenterStart
    ) {
      // Track background
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(4.dp)
          .clip(RoundedCornerShape(9999.dp))
          .background(Color(0xFFE5E7EB))
      )
      // Active fill
      Box(
        modifier = Modifier
          .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
          .height(4.dp)
          .clip(RoundedCornerShape(9999.dp))
          .background(BrandBlue)
      )
      // Minimal step dots
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(BrandBlue)
        )
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (isStep2Active) BrandBlue else Color(0xFFD1D5DB))
        )
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(Color(0xFFD1D5DB))
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = "Placed",
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = BrandBlue,
        textAlign = TextAlign.Start,
        modifier = Modifier
          .weight(1f)
          .testTag("timeline_step_placed_label")
      )
      Text(
        text = "Cooking",
        fontSize = 11.sp,
        fontWeight = if (isStep2Active) FontWeight.Bold else FontWeight.Medium,
        color = if (isStep2Active) BrandBlue else TextSubdued,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .weight(1f)
          .testTag("timeline_step_cooking_label")
      )
      Text(
        text = "Ready",
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = TextSubdued,
        textAlign = TextAlign.End,
        modifier = Modifier
          .weight(1f)
          .testTag("timeline_step_ready_label")
      )
    }
  }
}

@Composable
internal fun ActiveOrderCardView(
  activeOrder: ActiveOrder,
  canDeleteOrder: Boolean = false,
  onDeleteOrder: (() -> Unit)? = null,
  onShowOrderQr: (() -> Unit)? = null,
  onReadyClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val dateTimeLabel = remember(activeOrder.createdAtMillis, activeOrder.orderedTime) {
    formatOrderDateTime(activeOrder.createdAtMillis, activeOrder.orderedTime)
  }
  val totalPieces = remember(activeOrder.items) {
    activeOrder.items.sumOf { it.quantity.coerceAtLeast(1) }.coerceAtLeast(1)
  }
  val isReadyStage = remember(activeOrder.status) {
    activeOrder.status.trim().uppercase(Locale.US) in listOf("READY", "OUT_FOR_DELIVERY", "COMPLETED")
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 3.dp,
    border = CardBorderStroke,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .testTag("active_order_card_${activeOrder.orderNumber}")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // 1. Minimal Header: Order Number (+ optional Dine-In) on left, Date & standalone QR icon on right
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          modifier = Modifier
            .weight(1f)
            .padding(end = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = "Order ${activeOrder.orderNumber}",
            fontSize = 16.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = CartInkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("active_order_number_${activeOrder.orderNumber}")
          )
          if (activeOrder.isDineIn) {
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = BrandBlue.copy(alpha = 0.09f)
            ) {
              Text(
                text = "Dine-In",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = BrandBlue,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
              )
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = dateTimeLabel,
            fontSize = 11.5.sp,
            color = CartMutedLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("active_order_date_${activeOrder.orderNumber}")
          )

          if (OrderQrEligibility.isEligibleForCustomerQr(activeOrder) && onShowOrderQr != null) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onShowOrderQr)
                .testTag("show_order_qr_button_${activeOrder.orderNumber}")
            ) {
              Icon(
                imageVector = Icons.Default.QrCode2,
                contentDescription = "Show order QR code",
                tint = Color.Black,
                modifier = Modifier.size(22.dp)
              )
            }
          }
        }
      }

      // 2. Overlapping Horizontal Food Thumbnails + Compact Total
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        OverlappingOrderFoodThumbnails(
          items = activeOrder.items,
          orderNumber = activeOrder.orderNumber,
          modifier = Modifier.testTag("active_order_thumbnail_${activeOrder.orderNumber}")
        )

        Column(
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.testTag("active_order_total_${activeOrder.orderNumber}")
          ) {
            Text(
              text = "Tzs",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = CartCurrencyAccent,
              modifier = Modifier.padding(top = 2.dp, end = 3.dp)
            )
            Text(
              text = FormatUtils.formatNumber(activeOrder.totalSpent),
              fontSize = 16.5.sp,
              fontWeight = FontWeight.ExtraBold,
              color = CartInkPrimary,
              maxLines = 1,
              softWrap = false
            )
          }
          Text(
            text = if (totalPieces == 1) "1 item" else "$totalPieces items",
            fontSize = 11.5.sp,
            color = CartMutedLabel,
            maxLines = 1
          )
        }
      }

      // 3. Minimalistic Progress Bar (Placed -> Cooking -> Ready)
      MinimalistOrderProgressBar(
        status = activeOrder.status,
        paymentStatus = activeOrder.paymentStatus,
        onReadyClick = onReadyClick,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("active_order_progress_bar_${activeOrder.orderNumber}")
      )

      val showDeleteLockedNote = !isReadyStage && !canDeleteOrder
      val showDeleteAction = canDeleteOrder && onDeleteOrder != null
      if (showDeleteLockedNote || showDeleteAction) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (showDeleteLockedNote) {
            Text(
              text = "Deletion closes 1 hr before 6:00 PM cooking",
              fontSize = 11.sp,
              color = CartMutedLabel,
              modifier = Modifier
                .weight(1f)
                .testTag("order_delete_locked_${activeOrder.orderNumber}")
            )
          } else {
            Spacer(modifier = Modifier.weight(1f))
          }

          if (showDeleteAction) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(48.dp)
                .clickable(
                  role = Role.Button,
                  onClickLabel = "Delete order",
                  onClick = onDeleteOrder!!
                )
                .testTag("delete_order_button_${activeOrder.orderNumber}")
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete order ${activeOrder.orderNumber}",
                tint = ErrorRed,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun TimelineTracker(
  status: String,
  paymentStatus: String = "PENDING_VERIFICATION",
  isDineIn: Boolean = false,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }

  val isStep3Active = status in listOf("READY", "OUT_FOR_DELIVERY", "COMPLETED")
  val isTerminalNegative = status in listOf("REJECTED", "CANCELLED") || paymentStatus in listOf("REJECTED", "FAILED", "EXPIRED")
  val isStep2Active = !isTerminalNegative && (
    paymentStatus in listOf("PAID", "VERIFIED") ||
      status in listOf("PAYMENT_VERIFIED", "ACCEPTED", "PREPARING", "READY", "OUT_FOR_DELIVERY", "COMPLETED")
    )
  val isCookingStage = isStep2Active && !isStep3Active

  val targetFraction = when {
    isStep3Active -> 1.0f
    isStep2Active -> 0.52f
    else -> 0.08f
  }
  val animatedFraction by animateFloatAsState(
    targetValue = targetFraction,
    animationSpec = tween(durationMillis = if (reduceMotion) 1 else 450),
    label = "order_progress_fraction"
  )

  Column(modifier = modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp),
      contentAlignment = Alignment.Center
    ) {
      // Background Track
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Color(0xFFE5E7EB))
      )

      // Smooth Animated Active Progress Bar
      Row(modifier = Modifier.fillMaxWidth()) {
        Box(
          modifier = Modifier
            .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(BrandBlue)
        )
      }

      // 3 Step Circles (Placed -> Cooking -> Ready)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(BrandBlue)
        ) {
          Icon(
            imageVector = Icons.Default.Check,
            contentDescription = "Order Placed",
            tint = SurfacePure,
            modifier = Modifier.size(14.dp)
          )
        }

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (isStep2Active) BrandBlue else Color(0xFFE5E7EB))
        ) {
          when {
            isStep3Active -> {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Cooking Completed",
                tint = SurfacePure,
                modifier = Modifier.size(14.dp)
              )
            }
            isCookingStage -> {
              Icon(
                imageVector = Icons.Default.Restaurant,
                contentDescription = "Order Cooking",
                tint = SurfacePure,
                modifier = Modifier.size(14.dp)
              )
            }
            else -> {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(TextSubdued)
              )
            }
          }
        }

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (isStep3Active) BrandBlue else Color(0xFFE5E7EB))
        ) {
          if (isStep3Active) {
            Icon(
              imageVector = Icons.Default.CheckCircle,
              contentDescription = if (isDineIn) "Table Ready" else "Order Ready",
              tint = SurfacePure,
              modifier = Modifier.size(14.dp)
            )
          } else {
            Box(
              modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(TextSubdued)
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(7.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = "Placed",
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        color = BrandBlue,
        textAlign = TextAlign.Start,
        modifier = Modifier
          .weight(1f)
          .testTag("timeline_step_placed_label")
      )
      Text(
        text = "Cooking",
        fontSize = 11.5.sp,
        fontWeight = if (isStep2Active) FontWeight.Bold else FontWeight.Medium,
        color = if (isStep2Active) BrandBlue else TextSubdued,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .weight(1f)
          .testTag("timeline_step_cooking_label")
      )
      Text(
        text = "Ready",
        fontSize = 11.5.sp,
        fontWeight = if (isStep3Active) FontWeight.Bold else FontWeight.Medium,
        color = if (isStep3Active) BrandBlue else TextSubdued,
        textAlign = TextAlign.End,
        modifier = Modifier
          .weight(1f)
          .testTag("timeline_step_ready_label")
      )
    }
  }
}

@Composable
internal fun CompletedOrderCardView(
  order: PastOrder,
  onViewDetails: () -> Unit,
  onReorder: () -> Unit,
  modifier: Modifier = Modifier
) {
  val dateLabel = remember(order.dateCompletedMillis, order.timeText) {
    formatOrderDateTime(order.dateCompletedMillis, order.timeText)
  }
  val totalPieces = remember(order.items) {
    val count = order.items.sumOf { it.quantity.coerceAtLeast(1) }
    if (count > 0) count else 1
  }

  Surface(
    onClick = onViewDetails,
    shape = RoundedCornerShape(16.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = CardBorderStroke,
    modifier = modifier
      .fillMaxWidth()
      .testTag("recent_order_card_${order.id}")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      // 1. Slim Header: Order Number on left, Date on right
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Order ${order.orderNumber}",
          fontSize = 14.5.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .padding(end = 8.dp)
            .testTag("completed_order_number_${order.orderNumber}")
        )
        Text(
          text = dateLabel,
          fontSize = 11.sp,
          color = CartMutedLabel,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      // 2. Single Compact Action Row: Mini Overlapping Thumbnails + Price/Count + Inline Order Again Pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        OverlappingOrderFoodThumbnails(
          items = order.items,
          orderNumber = order.orderNumber,
          thumbSize = 36.dp,
          overlapOffset = 22.dp,
          maxVisible = 3,
          modifier = Modifier.testTag("completed_order_thumbnail_${order.orderNumber}")
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(
          modifier = Modifier
            .weight(1f)
            .padding(end = 8.dp),
          verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
          Row(verticalAlignment = Alignment.Top) {
            Text(
              text = "Tzs",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = CartCurrencyAccent,
              modifier = Modifier.padding(top = 2.dp, end = 2.dp)
            )
            Text(
              text = FormatUtils.formatNumber(order.resolvedTotalAmountTzs),
              fontSize = 14.5.sp,
              fontWeight = FontWeight.ExtraBold,
              color = CartInkPrimary,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis
            )
          }
          Text(
            text = if (totalPieces == 1) "1 item" else "$totalPieces items",
            fontSize = 11.sp,
            color = CartMutedLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(
              role = Role.Button,
              onClickLabel = "Order Again",
              onClick = onReorder
            )
            .testTag("reorder_button_${order.id}")
        ) {
          Surface(
            shape = CircleShape,
            color = BrandBlue
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(
                imageVector = Icons.Default.Replay,
                contentDescription = null,
                tint = SurfacePure,
                modifier = Modifier.size(13.dp)
              )
              Text(
                text = "Order Again",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = SurfacePure,
                maxLines = 1,
                softWrap = false
              )
            }
          }
        }
      }
    }
  }
}

internal fun launchKitchenCall(context: Context) {
  runCatching {
    val contact = com.example.data.StorefrontConfigRepository.getContactInfo(context)
    ClipboardUtils.copyText(context, "Kitchen Phone", contact.supportPhone)
    context.startActivity(
      Intent(Intent.ACTION_DIAL, Uri.parse(contact.normalizedDialUri())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
  }
}

internal fun launchKitchenMessage(context: Context, orderNumber: String) {
  runCatching {
    val contact = com.example.data.StorefrontConfigRepository.getContactInfo(context)
    val dialNumber = contact.normalizedDialUri().removePrefix("tel:")
    ClipboardUtils.copyText(context, "Kitchen Phone", contact.supportPhone)
    val body = "Hello Peter Chapati, I am checking on my order $orderNumber."
    val smsUri = Uri.parse("smsto:$dialNumber")
    context.startActivity(
      Intent(Intent.ACTION_SENDTO, smsUri)
        .putExtra("sms_body", body)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
  }
}

internal fun launchKitchenWhatsApp(context: Context, orderNumber: String) {
  runCatching {
    val contact = com.example.data.StorefrontConfigRepository.getContactInfo(context)
    ClipboardUtils.copyText(context, "Kitchen Phone", contact.supportPhone)
    val message = "Hello Peter Chapati, I am checking on my order $orderNumber."
    val whatsappUri = Uri.parse("https://wa.me/${contact.normalizedWhatsAppDigits()}?text=${Uri.encode(message)}")
    context.startActivity(
      Intent(Intent.ACTION_VIEW, whatsappUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
  }
}

@Composable
internal fun DeclinedOrderContactIcons(
  orderNumber: String,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(48.dp)
        .clip(CircleShape)
        .clickable(
          role = Role.Button,
          onClickLabel = "Call kitchen"
        ) { launchKitchenCall(context) }
        .testTag("cancelled_order_call_$orderNumber")
    ) {
      Surface(
        shape = CircleShape,
        color = CartSoftControlBg,
        modifier = Modifier.size(32.dp)
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Icon(
            imageVector = Icons.Outlined.Call,
            contentDescription = "Call kitchen about order $orderNumber",
            tint = CartInkPrimary,
            modifier = Modifier.size(16.dp)
          )
        }
      }
    }

    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(48.dp)
        .clip(CircleShape)
        .clickable(
          role = Role.Button,
          onClickLabel = "Message kitchen"
        ) { launchKitchenMessage(context, orderNumber) }
        .testTag("cancelled_order_message_$orderNumber")
    ) {
      Surface(
        shape = CircleShape,
        color = CartSoftControlBg,
        modifier = Modifier.size(32.dp)
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Icon(
            imageVector = Icons.Outlined.Sms,
            contentDescription = "Message kitchen about order $orderNumber",
            tint = CartInkPrimary,
            modifier = Modifier.size(16.dp)
          )
        }
      }
    }

    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(48.dp)
        .clip(CircleShape)
        .clickable(
          role = Role.Button,
          onClickLabel = "WhatsApp kitchen"
        ) { launchKitchenWhatsApp(context, orderNumber) }
        .testTag("cancelled_order_whatsapp_$orderNumber")
    ) {
      Surface(
        shape = CircleShape,
        color = CartSoftControlBg,
        modifier = Modifier.size(32.dp)
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Icon(
            painter = painterResource(id = R.drawable.ic_whatsapp),
            contentDescription = "WhatsApp kitchen about order $orderNumber",
            tint = CartInkPrimary,
            modifier = Modifier.size(16.dp)
          )
        }
      }
    }
  }
}

@Composable
internal fun CancelledOrderCardView(
  order: ActiveOrder,
  onViewDetails: () -> Unit,
  modifier: Modifier = Modifier
) {
  val dateLabel = remember(order.createdAtMillis, order.orderedTime) {
    formatOrderDateTime(order.createdAtMillis, order.orderedTime)
  }
  val totalPieces = remember(order.items) {
    val count = order.items.sumOf { it.quantity.coerceAtLeast(1) }
    if (count > 0) count else 1
  }

  Surface(
    onClick = onViewDetails,
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = CardBorderStroke,
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .testTag("cancelled_order_card_${order.orderNumber}")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 6.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      // 1. Minimal Header: Order Number on left, Date on right
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Order ${order.orderNumber}",
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .padding(end = 8.dp)
        )
        Text(
          text = dateLabel,
          fontSize = 11.sp,
          color = CartMutedLabel,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      // 2. Overlapping Food Thumbnails + Compact Total
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        OverlappingOrderFoodThumbnails(
          items = order.items,
          orderNumber = order.orderNumber,
          thumbSize = 38.dp,
          overlapOffset = 22.dp,
          maxVisible = 3,
          modifier = Modifier.testTag("cancelled_order_thumbnail_${order.orderNumber}")
        )

        Column(
          horizontalAlignment = Alignment.End,
          verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
          Row(verticalAlignment = Alignment.Top) {
            Text(
              text = "Tzs",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = CartCurrencyAccent,
              modifier = Modifier.padding(top = 2.dp, end = 2.dp)
            )
            Text(
              text = FormatUtils.formatNumber(order.totalSpent),
              fontSize = 15.sp,
              fontWeight = FontWeight.ExtraBold,
              color = CartInkPrimary,
              maxLines = 1,
              softWrap = false
            )
          }
          Text(
            text = if (totalPieces == 1) "1 item" else "$totalPieces items",
            fontSize = 11.sp,
            color = CartMutedLabel,
            maxLines = 1
          )
        }
      }

      HorizontalDivider(
        color = CartDividerSubtle,
        modifier = Modifier.padding(end = 4.dp)
      )

      // 3. Minimal status words ("Order declined") followed by Call, Message, and WhatsApp icons
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "Order declined",
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = CartInkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f, fill = false)
            .testTag("cancelled_order_status_${order.orderNumber}")
        )

        DeclinedOrderContactIcons(orderNumber = order.orderNumber)
      }
    }
  }
}

@Composable
internal fun OrderPaymentStatusBanner(
  order: ActiveOrder,
  modifier: Modifier = Modifier
) {
  val upperPayment = order.paymentStatus.uppercase(Locale.US)
  val isRejected = upperPayment == "REJECTED" ||
    order.status.uppercase(Locale.US) in listOf("REJECTED", "CANCELLED")
  val isVerified = upperPayment == "VERIFIED"

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = when {
      isVerified -> StatusGreenContainer
      isRejected -> CartSoftControlBg
      else -> CartSoftControlBg
    },
    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.05f)),
    modifier = modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Icon(
        imageVector = when {
          isVerified -> Icons.Default.CheckCircle
          isRejected -> Icons.Default.Info
          else -> Icons.Default.AccessTime
        },
        contentDescription = null,
        tint = when {
          isVerified -> StatusGreenContent
          isRejected -> CartInkPrimary
          else -> TextSubdued
        },
        modifier = Modifier.size(16.dp)
      )
      Text(
        text = when {
          isVerified -> "Payment verified"
          isRejected -> "Order declined"
          else -> "Payment pending verification (${order.paymentProvider ?: "Mobile Money"})"
        },
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (isVerified) StatusGreenContent else CartInkPrimary
      )
    }
  }
}
