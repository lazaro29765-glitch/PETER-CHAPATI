package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ActiveOrder
import com.example.model.PastOrder
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils

private val AdminProfitEmerald = Color(0xFF059669)
private val AdminPendingAmber = Color(0xFFD97706)

@Composable
fun AdminHomeSection(
  activeOrders: List<ActiveOrder>,
  pastOrders: List<PastOrder>,
  onOpenPendingOrders: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val summary = remember(activeOrders, pastOrders) {
    AdminHomeAnalytics.buildSummary(
      activeOrders = activeOrders,
      pastOrders = pastOrders,
      range = FinanceChartRange.SEVEN_DAYS,
      profitMarginPercent = 40
    )
  }

  val pendingOrders = remember(activeOrders) {
    activeOrders.filter {
      it.status !in listOf("READY", "OUT_FOR_DELIVERY", "COMPLETED", "REJECTED", "CANCELLED")
    }
  }

  val completedOrders = remember(activeOrders, pastOrders) {
    val seenOrderNumbers = HashSet<String>(pastOrders.size)
    val merged = ArrayList<PastOrder>(pastOrders.size)
    pastOrders.forEach { past ->
      val key = past.orderNumber.ifBlank { past.id }
      if (seenOrderNumbers.add(key)) {
        merged.add(past)
      }
    }
    activeOrders
      .filter { it.status == "COMPLETED" }
      .forEach { active ->
        val key = active.orderNumber.ifBlank { active.orderId }
        if (seenOrderNumbers.add(key)) {
          merged.add(
            PastOrder(
              id = active.orderId,
              orderNumber = active.orderNumber,
              status = "Completed",
              isDelivered = true,
              timeText = active.orderedTime,
              priceTzs = FormatUtils.formatTzs(active.totalSpent),
              itemsSummary = active.items.joinToString(", ") { "${it.name} x${it.quantity}" },
              dateCompletedMillis = active.createdAtMillis ?: System.currentTimeMillis(),
              totalAmountTzs = active.totalSpent,
              items = active.items
            )
          )
        }
      }
    merged.sortedByDescending { it.dateCompletedMillis }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .testTag("admin_home_section_root"),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // 1. Earnings Today Card
    AdminEarningsTodayCard(
      summary = summary,
      modifier = Modifier.staggeredEntrance(index = 0)
    )

    // 2. Pending Orders Card (with count badge, e.g., "Pending 12")
    AdminPendingOrdersSummaryCard(
      pendingOrders = pendingOrders,
      onClick = onOpenPendingOrders,
      modifier = Modifier.staggeredEntrance(index = 1)
    )

    // 3. Completed Orders Card
    AdminCompletedOrdersSummaryCard(
      completedOrders = completedOrders,
      modifier = Modifier.staggeredEntrance(index = 2)
    )

    Spacer(modifier = Modifier.height(6.dp))
  }
}

@Composable
private fun AdminEarningsTodayCard(
  summary: AdminFinanceSummary,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_today_finance_hero_card")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Text(
          text = "Earnings today",
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          color = TextSubdued
        )
        Text(
          text = AdminHomeAnalytics.formatTzs(summary.todayIncomeTzs),
          fontSize = 24.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("admin_today_income_value")
        )
        Text(
          text = "${summary.todayOrderCount} order${if (summary.todayOrderCount == 1) "" else "s"}",
          fontSize = 11.5.sp,
          color = TextSubdued,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(44.dp)
          .clip(CircleShape)
          .background(BrandBlue.copy(alpha = 0.10f))
      ) {
        Icon(
          imageVector = Icons.Default.AccountBalanceWallet,
          contentDescription = null,
          tint = BrandBlue,
          modifier = Modifier.size(22.dp)
        )
      }
    }
  }
}

@Composable
private fun AdminPendingOrdersSummaryCard(
  pendingOrders: List<ActiveOrder>,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_home_pending_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(32.dp)
              .clip(CircleShape)
              .background(AdminPendingAmber.copy(alpha = 0.12f))
          ) {
            Icon(
              imageVector = Icons.Default.Schedule,
              contentDescription = null,
              tint = AdminPendingAmber,
              modifier = Modifier.size(17.dp)
            )
          }
          Text(
            text = "Pending Orders",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(9999.dp),
            color = AdminPendingAmber.copy(alpha = 0.12f)
          ) {
            Text(
              text = "Pending ${pendingOrders.size}",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = AdminPendingAmber,
              modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 5.dp)
                .testTag("admin_home_pending_count")
            )
          }
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open pending orders",
            tint = TextSubdued,
            modifier = Modifier.size(20.dp)
          )
        }
      }

      if (pendingOrders.isEmpty()) {
        Text(
          text = "No pending orders right now.",
          fontSize = 12.5.sp,
          color = TextSubdued,
          modifier = Modifier.testTag("admin_home_pending_empty")
        )
      } else {
        HorizontalDivider(color = BorderMuted.copy(alpha = 0.35f))
        val preview = remember(pendingOrders) { pendingOrders.take(4) }
        preview.forEachIndexed { idx, order ->
          val itemCount = order.items.sumOf { it.quantity }.coerceAtLeast(order.items.size)
          val customerLabel = order.senderName?.takeIf { it.isNotBlank() } ?: "Customer"
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${order.orderNumber} · $customerLabel",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "$itemCount item${if (itemCount == 1) "" else "s"} · ${order.orderedTime}",
                fontSize = 11.5.sp,
                color = TextSubdued,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = FormatUtils.formatTzs(order.totalSpent),
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = BrandBlue
            )
          }
          if (idx < preview.lastIndex) {
            HorizontalDivider(color = BorderMuted.copy(alpha = 0.25f))
          }
        }
        if (pendingOrders.size > preview.size) {
          Text(
            text = "View all ${pendingOrders.size} pending orders",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = BrandBlue
          )
        }
      }
    }
  }
}

@Composable
private fun AdminCompletedOrdersSummaryCard(
  completedOrders: List<PastOrder>,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_home_completed_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(32.dp)
              .clip(CircleShape)
              .background(AdminProfitEmerald.copy(alpha = 0.12f))
          ) {
            Icon(
              imageVector = Icons.Default.CheckCircle,
              contentDescription = null,
              tint = AdminProfitEmerald,
              modifier = Modifier.size(17.dp)
            )
          }
          Text(
            text = "Completed",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = AdminProfitEmerald.copy(alpha = 0.12f)
        ) {
          Text(
            text = "Completed ${completedOrders.size}",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = AdminProfitEmerald,
            modifier = Modifier
              .padding(horizontal = 12.dp, vertical = 5.dp)
              .testTag("admin_home_completed_count")
          )
        }
      }

      if (completedOrders.isEmpty()) {
        Text(
          text = "No completed orders yet.",
          fontSize = 12.5.sp,
          color = TextSubdued,
          modifier = Modifier.testTag("admin_home_completed_empty")
        )
      } else {
        var showAllCompleted by remember { mutableStateOf(false) }
        val displayedCompleted = remember(completedOrders, showAllCompleted) {
          if (showAllCompleted) completedOrders else completedOrders.take(5)
        }

        HorizontalDivider(color = BorderMuted.copy(alpha = 0.35f))
        displayedCompleted.forEachIndexed { idx, order ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = order.orderNumber,
              fontSize = 13.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = order.priceTzs.ifBlank { FormatUtils.formatTzs(order.resolvedTotalAmountTzs) },
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              color = AdminProfitEmerald
            )
          }
          if (idx < displayedCompleted.lastIndex) {
            HorizontalDivider(color = BorderMuted.copy(alpha = 0.25f))
          }
        }

        if (completedOrders.size > 5) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth()
          ) {
            TextButton(
              onClick = { showAllCompleted = !showAllCompleted },
              modifier = Modifier.testTag("admin_home_completed_show_more")
            ) {
              Text(
                text = if (showAllCompleted) "Show less" else "Show more",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = BrandBlue
              )
            }
          }
        }
      }
    }
  }
}
