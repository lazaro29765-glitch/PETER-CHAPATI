package com.example.ui.orders

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restaurant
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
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
import com.example.util.FormatUtils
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
    upperPayment == "VERIFIED" || upperStatus in listOf("PAYMENT_VERIFIED", "ACCEPTED", "PREPARING") ->
      OrderStatusStyle(
        label = "Cooking",
        containerColor = StatusAmberContainer,
        contentColor = StatusAmberContent,
        borderColor = StatusAmberBorder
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
    else -> SimpleDateFormat("d MMM yyyy", Locale.US).format(Date(createdAtMillis))
  }
  val timeLabel = if (orderedTime.isNotBlank()) {
    cleanTime
  } else {
    SimpleDateFormat("h:mm a", Locale.US).format(Date(createdAtMillis))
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
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }

  val upperStatus = status.trim().uppercase(Locale.US)
  val upperPayment = paymentStatus.trim().uppercase(Locale.US)
  val isStep3Active = upperStatus in listOf("READY", "OUT_FOR_DELIVERY", "COMPLETED")
  val isTerminalNegative = upperStatus in listOf("REJECTED", "CANCELLED") || upperPayment == "REJECTED"
  val isStep2Active = !isTerminalNegative && (
    upperPayment == "VERIFIED" ||
      upperStatus in listOf("PAYMENT_VERIFIED", "ACCEPTED", "PREPARING", "READY", "OUT_FOR_DELIVERY", "COMPLETED")
    )

  if (isStep3Active) {
    Box(
      modifier = modifier
        .fillMaxWidth()
        .padding(top = 2.dp),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        shape = CircleShape,
        color = Color.Black,
        shadowElevation = 2.dp,
        modifier = Modifier
          .size(56.dp)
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
  onShowOrderQr: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val dateTimeLabel = remember(activeOrder.createdAtMillis, activeOrder.orderedTime) {
    formatOrderDateTime(activeOrder.createdAtMillis, activeOrder.orderedTime)
  }
  val totalPieces = remember(activeOrder.items) {
    activeOrder.items.sumOf { it.quantity.coerceAtLeast(1) }.coerceAtLeast(1)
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
          horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                modifier = Modifier.size(44.dp)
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
        modifier = Modifier
          .fillMaxWidth()
          .testTag("active_order_progress_bar_${activeOrder.orderNumber}")
      )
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
  val isTerminalNegative = status in listOf("REJECTED", "CANCELLED") || paymentStatus == "REJECTED"
  val isStep2Active = !isTerminalNegative && (
    paymentStatus == "VERIFIED" ||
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
  onShowOrderQr: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val dateLabel = remember(order.dateCompletedMillis, order.timeText) {
    formatOrderDateTime(order.dateCompletedMillis, order.timeText)
  }
  val summaryLine = remember(order.items, order.itemsSummary) {
    if (order.items.isNotEmpty()) formatItemsHeadline(order.items)
    else order.itemsSummary.ifBlank { "Completed order" }
  }

  Surface(
    onClick = onViewDetails,
    shape = RoundedCornerShape(22.dp),
    color = SurfacePure,
    shadowElevation = 4.dp,
    border = CardBorderStroke,
    modifier = modifier
      .fillMaxWidth()
      .testTag("recent_order_card_${order.id}")
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Order ${order.orderNumber}",
          fontSize = 16.5.sp,
          fontWeight = FontWeight.ExtraBold,
          color = CartInkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .padding(end = 8.dp)
        )
        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = StatusGreenContainer,
          border = BorderStroke(1.dp, StatusGreenBorder)
        ) {
          Text(
            text = order.status,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = StatusGreenContent,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        OrderFoodThumbnail(
          items = order.items,
          contentDescription = order.items.firstOrNull()?.name ?: "Completed order ${order.orderNumber}",
          size = 58.dp
        )

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Text(
            text = summaryLine,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = CartInkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = dateLabel,
            fontSize = 12.sp,
            color = CartMutedLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      HorizontalDivider(color = CartDividerSubtle)

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Total",
          fontSize = 14.5.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary
        )
        Row(verticalAlignment = Alignment.Top) {
          Text(
            text = "Tzs",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = CartCurrencyAccent,
            modifier = Modifier.padding(top = 2.dp, end = 4.dp)
          )
          Text(
            text = FormatUtils.formatNumber(order.resolvedTotalAmountTzs),
            fontSize = 17.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = CartInkPrimary,
            maxLines = 1,
            softWrap = false
          )
        }
      }

      HorizontalDivider(color = CartDividerSubtle)

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        OutlinedButton(
          onClick = onViewDetails,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("completed_view_details_button_${order.id}")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
            contentDescription = null,
            tint = TextOnSurface,
            modifier = Modifier.size(15.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "View Details",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface,
            maxLines = 1,
            softWrap = false
          )
        }

        if (onShowOrderQr != null) {
          Surface(
            onClick = onShowOrderQr,
            shape = RoundedCornerShape(12.dp),
            color = BrandBlue.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, BrandBlue.copy(alpha = 0.28f)),
            modifier = Modifier
              .size(48.dp)
              .testTag("show_past_order_qr_button_${order.orderNumber}")
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Default.QrCode2,
                contentDescription = "Show order QR code",
                tint = BrandBlue,
                modifier = Modifier.size(21.dp)
              )
            }
          }
        }

        Button(
          onClick = onReorder,
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("reorder_button_${order.id}")
        ) {
          Icon(
            imageVector = Icons.Default.Replay,
            contentDescription = null,
            tint = SurfacePure,
            modifier = Modifier.size(15.dp)
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "Order Again",
            fontSize = 12.5.sp,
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

@Composable
internal fun CancelledOrderCardView(
  order: ActiveOrder,
  onViewDetails: () -> Unit,
  modifier: Modifier = Modifier
) {
  val statusStyle = remember(order.status, order.paymentStatus) {
    resolveOrderStatusStyle(order)
  }
  val dateLabel = remember(order.createdAtMillis, order.orderedTime) {
    formatOrderDateTime(order.createdAtMillis, order.orderedTime)
  }
  val summaryLine = remember(order.items) { formatItemsHeadline(order.items) }
  val reasonText = remember(order.rejectionReason, order.status, order.paymentStatus) {
    order.rejectionReason?.takeIf { it.isNotBlank() }
      ?: if (order.paymentStatus.equals("REJECTED", ignoreCase = true) ||
        order.status.equals("REJECTED", ignoreCase = true)
      ) {
        "Payment verification could not be confirmed."
      } else {
        "Order was cancelled."
      }
  }

  Surface(
    onClick = onViewDetails,
    shape = RoundedCornerShape(22.dp),
    color = SurfacePure,
    shadowElevation = 4.dp,
    border = BorderStroke(1.dp, StatusRedBorder.copy(alpha = 0.9f)),
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .testTag("cancelled_order_card_${order.orderNumber}")
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Order ${order.orderNumber}",
          fontSize = 16.5.sp,
          fontWeight = FontWeight.ExtraBold,
          color = CartInkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .padding(end = 8.dp)
        )
        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = statusStyle.containerColor,
          border = BorderStroke(1.dp, statusStyle.borderColor)
        ) {
          Text(
            text = statusStyle.label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = statusStyle.contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
              .padding(horizontal = 10.dp, vertical = 3.dp)
              .testTag("cancelled_order_status_${order.orderNumber}")
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        OrderFoodThumbnail(
          items = order.items,
          contentDescription = order.items.firstOrNull()?.name ?: "Cancelled order ${order.orderNumber}",
          size = 58.dp
        )

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Text(
            text = summaryLine,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = CartInkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = dateLabel,
            fontSize = 12.sp,
            color = CartMutedLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      HorizontalDivider(color = CartDividerSubtle)

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Total",
          fontSize = 14.5.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary
        )
        Row(verticalAlignment = Alignment.Top) {
          Text(
            text = "Tzs",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = CartCurrencyAccent,
            modifier = Modifier.padding(top = 2.dp, end = 4.dp)
          )
          Text(
            text = FormatUtils.formatNumber(order.totalSpent),
            fontSize = 17.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = CartInkPrimary,
            maxLines = 1,
            softWrap = false
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = StatusRedContainer,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Default.Cancel,
            contentDescription = null,
            tint = ErrorRed,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = reasonText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = ErrorRed,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      OutlinedButton(
        onClick = onViewDetails,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp)
          .testTag("cancelled_view_details_button_${order.orderNumber}")
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
          contentDescription = null,
          tint = TextOnSurface,
          modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "View Details",
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextOnSurface
        )
      }
    }
  }
}

@Composable
internal fun OrderPaymentStatusBanner(
  order: ActiveOrder,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = when (order.paymentStatus.uppercase(Locale.US)) {
      "VERIFIED" -> StatusGreenContainer
      "REJECTED" -> StatusRedContainer
      else -> StatusAmberContainer
    },
    modifier = modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Icon(
        imageVector = when (order.paymentStatus.uppercase(Locale.US)) {
          "VERIFIED" -> Icons.Default.CheckCircle
          "REJECTED" -> Icons.Default.Cancel
          else -> Icons.Default.AccessTime
        },
        contentDescription = null,
        tint = when (order.paymentStatus.uppercase(Locale.US)) {
          "VERIFIED" -> StatusGreenContent
          "REJECTED" -> ErrorRed
          else -> Color(0xFFD97706)
        },
        modifier = Modifier.size(17.dp)
      )
      Text(
        text = when (order.paymentStatus.uppercase(Locale.US)) {
          "VERIFIED" -> "Payment verified"
          "REJECTED" -> order.rejectionReason?.takeIf { it.isNotBlank() }?.let { "Rejected: $it" } ?: "Payment rejected"
          else -> "Payment pending verification (${order.paymentProvider ?: "Mobile Money"})"
        },
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = when (order.paymentStatus.uppercase(Locale.US)) {
          "VERIFIED" -> StatusGreenContent
          "REJECTED" -> ErrorRed
          else -> StatusAmberContent
        }
      )
    }
  }
}
