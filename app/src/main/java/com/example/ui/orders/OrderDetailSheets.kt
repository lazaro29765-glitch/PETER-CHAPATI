package com.example.ui.orders

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.firebase.OrderQrEligibility
import com.example.data.firebase.OrderQrTokenDoc
import com.example.model.ActiveOrder
import com.example.model.PastOrder
import com.example.ui.components.MenuFoodImage
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun ActiveOrderDetailPullUpSheet(
  order: ActiveOrder,
  onShowOrderQr: (() -> Unit)? = null,
  onDismiss: () -> Unit
) {
  BackHandler(onBack = onDismiss)

  val statusStyle = remember(order.status, order.paymentStatus) {
    resolveOrderStatusStyle(order)
  }
  val dateTimeLabel = remember(order.createdAtMillis, order.orderedTime) {
    formatOrderDateTime(order.createdAtMillis, order.orderedTime)
  }
  val isNegativeOrder = remember(order.status, order.paymentStatus) {
    order.status.uppercase(Locale.US) in listOf("CANCELLED", "REJECTED") ||
      order.paymentStatus.equals("REJECTED", ignoreCase = true)
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.46f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss
        )
        .testTag("active_order_detail_backdrop")
    )

    Surface(
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
      color = BackgroundCream,
      shadowElevation = 18.dp,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .heightIn(max = 700.dp)
        .pointerInput(Unit) { detectTapGestures { } }
        .pointerInput(Unit) {
          var dragAccum = 0f
          detectVerticalDragGestures(
            onDragEnd = { dragAccum = 0f },
            onDragCancel = { dragAccum = 0f },
            onVerticalDrag = { _, dragAmount ->
              if (dragAmount > 0f) {
                dragAccum += dragAmount
                if (dragAccum > 140f) {
                  dragAccum = 0f
                  onDismiss()
                }
              }
            }
          )
        }
        .staggeredEntrance(index = 0, offsetY = 48.dp, triggerKey = order.orderNumber)
        .testTag("active_order_detail_sheet")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(top = 12.dp, bottom = 20.dp)
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(42.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(BorderMuted)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = "PETER CHAPATI",
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 1.sp,
              color = BrandBlue
            )
            Text(
              text = order.orderNumber,
              fontSize = 20.sp,
              fontWeight = FontWeight.ExtraBold,
              color = TextOnSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("active_order_detail_order_number")
            )
            Text(
              text = dateTimeLabel,
              fontSize = 12.sp,
              color = TextSubdued
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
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
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
              )
            }

            Surface(
              shape = CircleShape,
              color = SurfacePure,
              border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
              modifier = Modifier.size(48.dp)
            ) {
              IconButton(
                onClick = onDismiss,
                modifier = Modifier
                  .fillMaxSize()
                  .testTag("close_active_order_sheet_button")
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = "Close order details",
                  tint = TextOnSurface,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          if (!isNegativeOrder) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = SurfacePure,
              border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Text(
                  text = "ORDER PROGRESS",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.9.sp,
                  color = TextSubdued
                )
                TimelineTracker(
                  status = order.status,
                  paymentStatus = order.paymentStatus,
                  isDineIn = order.isDineIn
                )
              }
            }
          }

          OrderPaymentStatusBanner(order = order)

          if (order.isDineIn) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = SurfacePure,
              border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Text(
                  text = "DINE-IN RESERVATION",
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.8.sp,
                  color = BrandBlue
                )
                val partyLabel = order.partySize?.let { " · $it guests" }.orEmpty()
                Text(
                  text = "${order.reservationDate ?: "Today"} at ${order.reservationTime ?: "Scheduled"}$partyLabel",
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = TextOnSurface
                )
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfacePure,
            border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("active_order_detail_items")
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "ITEMS (${order.items.size})",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.9.sp,
                  color = TextSubdued
                )
                Text(
                  text = "${order.items.sumOf { it.quantity }} total",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = BrandBlue
                )
              }

              HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

              order.items.forEachIndexed { idx, item ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BackgroundCream,
                    modifier = Modifier.size(42.dp)
                  ) {
                    MenuFoodImage(
                      imageRes = item.imageRes,
                      imageUrl = item.imageUrl ?: com.example.data.MenuRepository.getImageUrlForCode(item.menuItemCode),
                      contentDescription = item.name,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize()
                    )
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "${item.quantity}x ${item.name}",
                      fontSize = 13.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = TextOnSurface
                    )
                    if (!item.selectedOption.isNullOrBlank()) {
                      Text(
                        text = "Option: ${item.selectedOption}",
                        fontSize = 11.5.sp,
                        color = BrandBlue
                      )
                    }
                  }
                  Text(
                    text = "TZS ${FormatUtils.formatNumber(item.totalPrice)}",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextOnSurface
                  )
                }
                if (idx < order.items.lastIndex) {
                  HorizontalDivider(color = Color.Black.copy(alpha = 0.04f))
                }
              }

              HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

              val resolvedSubtotal = if (order.itemsSubtotal > 0) {
                order.itemsSubtotal
              } else {
                order.items.sumOf { it.totalPrice }
              }
              if (resolvedSubtotal > 0) {
                FeeSummaryRow(label = "Subtotal", amountTzs = resolvedSubtotal)
              }
              if (order.deliveryFee > 0) {
                FeeSummaryRow(label = "Delivery Fee", amountTzs = order.deliveryFee)
              }
              if (order.serviceFee > 0) {
                FeeSummaryRow(label = "Service Fee", amountTzs = order.serviceFee)
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = BrandBlue.copy(alpha = 0.09f),
            border = BorderStroke(1.dp, BrandBlue.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Total Amount",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Text(
                text = "TZS ${FormatUtils.formatNumber(order.totalSpent)}",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = BrandBlue,
                modifier = Modifier.testTag("active_order_detail_total")
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(9999.dp),
            border = BorderStroke(1.dp, BorderMuted),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("active_order_detail_close_button")
          ) {
            Text(
              text = "Close",
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface
            )
          }

          if (OrderQrEligibility.isEligibleForCustomerQr(order) && onShowOrderQr != null) {
            Surface(
              onClick = onShowOrderQr,
              shape = CircleShape,
              color = SurfacePure,
              border = BorderStroke(1.dp, BorderMuted),
              modifier = Modifier
                .size(48.dp)
                .testTag("active_order_detail_qr_button")
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.QrCode2,
                  contentDescription = "Order QR code",
                  tint = Color.Black,
                  modifier = Modifier.size(22.dp)
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FeeSummaryRow(label: String, amountTzs: Int) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(text = label, fontSize = 12.5.sp, color = TextSubdued)
    Text(
      text = "TZS ${FormatUtils.formatNumber(amountTzs)}",
      fontSize = 12.5.sp,
      fontWeight = FontWeight.SemiBold,
      color = TextOnSurface
    )
  }
}

@Composable
internal fun RecentOrderDetailPullUpSheet(
  order: PastOrder,
  tokenFlowProvider: ((String) -> Flow<Result<OrderQrTokenDoc?>>)? = null,
  onReorder: () -> Unit,
  onDismiss: () -> Unit
) {
  BackHandler(onBack = onDismiss)

  val context = LocalContext.current
  val resolvedOrderId = remember(order) { order.id.ifBlank { order.orderNumber } }
  var activeToken by remember(resolvedOrderId) { mutableStateOf<String?>(null) }

  LaunchedEffect(resolvedOrderId) {
    try {
      val flow = tokenFlowProvider?.invoke(resolvedOrderId)
        ?: com.example.data.firebase.QrVerificationRepository(context)
          .observeCustomerOrderQrToken(resolvedOrderId)
      flow.collect { result ->
        result.onSuccess { doc ->
          if (!doc?.token.isNullOrBlank()) {
            activeToken = doc?.token
          }
        }
      }
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (_: Exception) {
    }
  }

  val resolvedOwnerName = remember(order) {
    val fromOrder = order.customerName.trim()
    val fromPaymentInfo = Regex("\\(([^)]+)\\)").find(order.paymentInfo)
      ?.groupValues?.getOrNull(1)?.trim()
      ?.takeIf { it.isNotBlank() && !it.equals("Manual", ignoreCase = true) }
    val fromProfile = com.example.data.UserSessionManager.getCustomerName(context, "").trim()
      .takeIf { it.isNotBlank() && !it.equals("Valued Customer", ignoreCase = true) }
    fromOrder.ifBlank { fromPaymentInfo ?: fromProfile ?: "Peter Chapati Customer" }
  }

  val formattedOrderDate = remember(order.dateCompletedMillis, order.timeText) {
    if (order.dateCompletedMillis > 0L) {
      val fmt = SimpleDateFormat("EEE, d MMM yyyy • hh:mm a", Locale.US)
      fmt.format(Date(order.dateCompletedMillis))
    } else {
      order.timeText.ifBlank { "Completed" }
    }
  }

  val qrBitmap = remember(order.id, order.orderNumber, activeToken) {
    val qrContent = activeToken?.takeIf { it.isNotBlank() }
      ?: "PETER-CHAPATI|${order.orderNumber}|${order.resolvedTotalAmountTzs}|${order.dateCompletedMillis}"
    com.example.util.QrCodeGenerator.generateQrImageBitmap(qrContent, sizePx = 512)
  }

  val orderedItemsList = remember(order.items, order.itemsSummary) {
    if (order.items.isNotEmpty()) {
      order.items.map { item ->
        Triple(
          "${item.quantity}x ${item.name}",
          item.selectedOption?.takeIf { it.isNotBlank() }?.let { "Option: $it" },
          "TZS ${FormatUtils.formatNumber(item.totalPrice)}"
        )
      }
    } else if (order.itemsSummary.isNotBlank()) {
      order.itemsSummary.split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { Triple(it, null, "") }
    } else {
      emptyList()
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.46f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss
        )
        .testTag("recent_order_detail_backdrop")
    )

    Surface(
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
      color = BackgroundCream,
      shadowElevation = 18.dp,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .heightIn(max = 700.dp)
        .pointerInput(Unit) { detectTapGestures { } }
        .pointerInput(Unit) {
          var dragAccum = 0f
          detectVerticalDragGestures(
            onDragEnd = { dragAccum = 0f },
            onDragCancel = { dragAccum = 0f },
            onVerticalDrag = { _, dragAmount ->
              if (dragAmount > 0f) {
                dragAccum += dragAmount
                if (dragAccum > 140f) {
                  dragAccum = 0f
                  onDismiss()
                }
              }
            }
          )
        }
        .staggeredEntrance(index = 0, offsetY = 48.dp, triggerKey = order.id)
        .testTag("recent_order_detail_sheet")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(top = 12.dp, bottom = 20.dp)
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(42.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(BorderMuted)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = "PETER CHAPATI",
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 1.sp,
              color = BrandBlue
            )
            Text(
              text = order.orderNumber,
              fontSize = 19.sp,
              fontWeight = FontWeight.ExtraBold,
              color = TextOnSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("recent_order_detail_order_number")
            )
          }

          Surface(
            shape = CircleShape,
            color = SurfacePure,
            border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
            modifier = Modifier.size(48.dp)
          ) {
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .fillMaxSize()
                .testTag("close_recent_order_sheet_button")
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close order details",
                tint = TextOnSurface,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfacePure,
            border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Surface(
                  shape = CircleShape,
                  color = BrandBlue.copy(alpha = 0.10f),
                  modifier = Modifier.size(36.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.Person,
                      contentDescription = null,
                      tint = BrandBlue,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Owner",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSubdued
                  )
                  Text(
                    text = resolvedOwnerName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("recent_order_detail_owner")
                  )
                }
              }

              HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Surface(
                  shape = CircleShape,
                  color = BrandBlue.copy(alpha = 0.10f),
                  modifier = Modifier.size(36.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.CalendarToday,
                      contentDescription = null,
                      tint = BrandBlue,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Date of Order",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSubdued
                  )
                  Text(
                    text = formattedOrderDate,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextOnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("recent_order_detail_date")
                  )
                }
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfacePure,
            border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("recent_order_detail_items")
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "WHAT WAS ORDERED",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.9.sp,
                  color = TextSubdued
                )
                Text(
                  text = "${orderedItemsList.size} items",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = BrandBlue
                )
              }

              HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

              if (orderedItemsList.isEmpty()) {
                Text(
                  text = "Order items recorded under ${order.orderNumber}",
                  fontSize = 13.sp,
                  color = TextSubdued
                )
              } else {
                orderedItemsList.forEachIndexed { itemIdx, (title, subtitle, priceLabel) ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                  ) {
                    Column(
                      modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                      verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                      Text(
                        text = title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextOnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                      )
                      if (!subtitle.isNullOrBlank()) {
                        Text(
                          text = subtitle,
                          fontSize = 11.5.sp,
                          color = BrandBlue,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }

                    if (priceLabel.isNotBlank()) {
                      Text(
                        text = priceLabel,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextOnSurface,
                        maxLines = 1,
                        softWrap = false
                      )
                    }
                  }
                  if (itemIdx < orderedItemsList.lastIndex) {
                    HorizontalDivider(color = Color.Black.copy(alpha = 0.04f))
                  }
                }
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(18.dp),
            color = BrandBlue.copy(alpha = 0.09f),
            border = BorderStroke(1.dp, BrandBlue.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Total Cost",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Text(
                text = "TZS ${FormatUtils.formatNumber(order.resolvedTotalAmountTzs)}",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = BrandBlue,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("recent_order_detail_total")
              )
            }
          }

          if (qrBitmap != null) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = Color.White,
              shadowElevation = 1.dp,
              border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 14.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color.White,
                  border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.35f)),
                  modifier = Modifier
                    .size(108.dp)
                    .testTag("recent_order_detail_qr_container")
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .fillMaxSize()
                      .padding(8.dp)
                  ) {
                    Image(
                      bitmap = qrBitmap,
                      contentDescription = "Order QR code for ${order.orderNumber}",
                      contentScale = ContentScale.Fit,
                      modifier = Modifier
                        .fillMaxSize()
                        .testTag("recent_order_detail_qr_image")
                    )
                  }
                }
                Text(
                  text = "Order QR Code • ${order.orderNumber}",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = TextSubdued
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(9999.dp),
            border = BorderStroke(1.dp, BorderMuted),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("recent_order_detail_close_button")
          ) {
            Text(
              text = "Close",
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface
            )
          }

          Button(
            onClick = onReorder,
            shape = RoundedCornerShape(9999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("recent_order_detail_reorder_button")
          ) {
            Icon(
              imageVector = Icons.Default.Replay,
              contentDescription = null,
              tint = SurfacePure,
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Order Again",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = SurfacePure
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun ReadyOrderContactPullUpSheet(
  order: ActiveOrder,
  onDismiss: () -> Unit
) {
  BackHandler(onBack = onDismiss)

  val context = LocalContext.current
  val kitchenPhoneDisplay = "+255 754 000 111"
  val kitchenPhoneRaw = "255754000111"
  var contactFeedback by remember(order.orderNumber) { mutableStateOf<String?>(null) }

  fun copyPhoneToClipboard() {
    runCatching {
      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
      clipboard?.setPrimaryClip(ClipData.newPlainText("Kitchen Phone", kitchenPhoneDisplay))
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.46f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss
        )
    )

    Surface(
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
      color = BackgroundCream,
      shadowElevation = 24.dp,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .widthIn(max = 600.dp)
        .pointerInput(onDismiss) {
          var dragDistance = 0f
          detectVerticalDragGestures(
            onDragStart = { dragDistance = 0f },
            onVerticalDrag = { _, dragAmount ->
              if (dragAmount > 0f) dragDistance += dragAmount
            },
            onDragEnd = {
              if (dragDistance > 110f) onDismiss()
            }
          )
        }
        .testTag("ready_contact_sheet")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 22.dp, vertical = 14.dp)
          .padding(bottom = 10.dp)
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(42.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(BorderMuted)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Surface(
              shape = CircleShape,
              color = BrandBlue,
              modifier = Modifier.size(38.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = "Ready",
                  fontSize = 9.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = SurfacePure
                )
              }
            }

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Order ${order.orderNumber} is Ready",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "Reach our kitchen to check on your ready meal",
                fontSize = 12.5.sp,
                color = TextSubdued,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          Spacer(modifier = Modifier.width(8.dp))

          Surface(
            shape = CircleShape,
            color = SurfacePure,
            border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.65f)),
            modifier = Modifier.size(48.dp)
          ) {
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .fillMaxSize()
                .testTag("ready_contact_close_button")
            ) {
              Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close",
                tint = TextOnSurface,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
          shape = RoundedCornerShape(14.dp),
          color = SurfacePure,
          border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Schedule,
              contentDescription = null,
              tint = BrandBlue,
              modifier = Modifier.size(16.dp)
            )
            Text(
              text = "Kitchen Hours • 6:30 AM – 10:00 PM Daily",
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              color = TextSubdued
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 1. WhatsApp Contact Action
        Surface(
          onClick = {
            copyPhoneToClipboard()
            val message = "Hello Peter Chapati, I am checking on my ready order ${order.orderNumber}."
            val whatsappUri = Uri.parse("https://wa.me/$kitchenPhoneRaw?text=${Uri.encode(message)}")
            val opened = runCatching {
              context.startActivity(
                Intent(Intent.ACTION_VIEW, whatsappUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              )
            }.isSuccess
            contactFeedback = if (opened) {
              "Opening WhatsApp • Copied $kitchenPhoneDisplay"
            } else {
              "WhatsApp unavailable here • Copied $kitchenPhoneDisplay"
            }
          },
          shape = RoundedCornerShape(18.dp),
          color = SurfacePure,
          border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("ready_contact_whatsapp_button")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Surface(
              shape = CircleShape,
              color = BrandBlue.copy(alpha = 0.08f),
              modifier = Modifier.size(44.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Chat,
                  contentDescription = "WhatsApp kitchen",
                  tint = BrandBlue,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "WhatsApp",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Text(
                text = "$kitchenPhoneDisplay • Chat about pickup or delivery",
                fontSize = 12.sp,
                color = TextSubdued
              )
            }
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = BrandBlue
            ) {
              Text(
                text = "Message",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = SurfacePure,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. Normal Call Contact Action
        Surface(
          onClick = {
            copyPhoneToClipboard()
            val dialUri = Uri.parse("tel:+255754000111")
            val opened = runCatching {
              context.startActivity(
                Intent(Intent.ACTION_DIAL, dialUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
              )
            }.isSuccess
            contactFeedback = if (opened) {
              "Opening dialer • Copied $kitchenPhoneDisplay"
            } else {
              "Phone dialer unavailable • Copied $kitchenPhoneDisplay"
            }
          },
          shape = RoundedCornerShape(18.dp),
          color = SurfacePure,
          border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("ready_contact_call_button")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Surface(
              shape = CircleShape,
              color = BrandBlue.copy(alpha = 0.08f),
              modifier = Modifier.size(44.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.Phone,
                  contentDescription = "Call kitchen",
                  tint = BrandBlue,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Normal Call",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Text(
                text = "$kitchenPhoneDisplay • Direct phone line",
                fontSize = 12.sp,
                color = TextSubdued
              )
            }
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = BrandBlue
            ) {
              Text(
                text = "Call",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = SurfacePure,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
              )
            }
          }
        }

        if (contactFeedback != null) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = BrandBlue.copy(alpha = 0.06f),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("ready_contact_feedback")
          ) {
            Text(
              text = contactFeedback!!,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              color = TextOnSurface,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
          }
        }
      }
    }
  }
}
