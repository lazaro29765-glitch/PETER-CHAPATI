package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.CartDividerSubtle
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.CartSoftControlBg
import com.example.ui.theme.SurfacePure

@Composable
fun AdminHomeSection(
  activeOrders: List<ActiveOrder>,
  pastOrders: List<PastOrder>,
  modifier: Modifier = Modifier
) {
  var selectedRange by remember { mutableStateOf(FinanceChartRange.SEVEN_DAYS) }

  val summary = remember(activeOrders, pastOrders, selectedRange) {
    AdminHomeAnalytics.buildSummary(
      activeOrders = activeOrders,
      pastOrders = pastOrders,
      range = selectedRange,
      profitMarginPercent = 40
    )
  }

  // Previous days ordered most-recent first (Yesterday -> older days), excluding Today
  val previousDayPoints = remember(summary.dailyPoints) {
    summary.dailyPoints
      .filter { !it.isToday }
      .asReversed()
  }

  val homeScrollState = rememberScrollState()
  ScrollRevealContainer(scrollState = homeScrollState) { viewportModifier ->
    Column(
      modifier = modifier
        .fillMaxSize()
        .then(viewportModifier)
        .verticalScroll(homeScrollState)
        .padding(horizontal = 20.dp, vertical = 10.dp)
        .testTag("admin_home_section_root"),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // 1. Minimalist Earnings Today Card
      AdminEarningsTodayCard(
        summary = summary,
        modifier = Modifier.staggeredEntrance(index = 0)
      )

      // 2. Minimalist Previous Days Income Card with inline 7D / 14D / 30D filter
      AdminPreviousDaysIncomeCard(
        previousDayPoints = previousDayPoints,
        selectedRange = selectedRange,
        onSelectRange = { selectedRange = it },
        modifier = Modifier.staggeredEntrance(index = 1)
      )

      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}

@Composable
private fun AdminEarningsTodayCard(
  summary: AdminFinanceSummary,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, CartDividerSubtle),
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_today_finance_hero_card")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 20.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Bottom
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text(
          text = "Earnings today",
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          color = CartMutedLabel
        )
        Text(
          text = AdminHomeAnalytics.formatTzs(summary.todayIncomeTzs),
          fontSize = 28.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary,
          letterSpacing = (-0.5).sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("admin_today_income_value")
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Surface(
        shape = RoundedCornerShape(9999.dp),
        color = CartSoftControlBg
      ) {
        Text(
          text = "${summary.todayOrderCount} order${if (summary.todayOrderCount == 1) "" else "s"}",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = CartInkPrimary,
          maxLines = 1,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
      }
    }
  }
}

@Composable
private fun AdminPreviousDaysIncomeCard(
  previousDayPoints: List<DailyFinancePoint>,
  selectedRange: FinanceChartRange,
  onSelectRange: (FinanceChartRange) -> Unit,
  modifier: Modifier = Modifier
) {
  val previousTotalTzs = remember(previousDayPoints) {
    previousDayPoints.sumOf { it.incomeTzs }
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, CartDividerSubtle),
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_home_previous_days_card")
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
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = "Previous Days Income",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = CartInkPrimary
          )
          Text(
            text = AdminHomeAnalytics.formatTzs(previousTotalTzs),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary,
            modifier = Modifier.testTag("admin_home_previous_days_total")
          )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          modifier = Modifier
            .clip(RoundedCornerShape(9999.dp))
            .background(CartSoftControlBg)
            .padding(3.dp)
        ) {
          FinanceChartRange.entries.forEach { rangeOption ->
            val selected = rangeOption == selectedRange
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = if (selected) SurfacePure else Color.Transparent,
              shadowElevation = if (selected) 0.5.dp else 0.dp,
              modifier = Modifier
                .clip(RoundedCornerShape(9999.dp))
                .clickable { onSelectRange(rangeOption) }
                .testTag("admin_growth_range_${rangeOption.label.lowercase()}")
            ) {
              Text(
                text = rangeOption.label,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) CartInkPrimary else CartMutedLabel,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
              )
            }
          }
        }
      }

      if (previousDayPoints.isEmpty()) {
        Text(
          text = "No previous days available.",
          fontSize = 12.5.sp,
          color = CartMutedLabel,
          modifier = Modifier.testTag("admin_home_previous_days_empty")
        )
      } else {
        var showAllDays by remember(selectedRange) { mutableStateOf(false) }
        val displayedDays = remember(previousDayPoints, showAllDays) {
          if (showAllDays) previousDayPoints else previousDayPoints.take(6)
        }

        HorizontalDivider(color = CartDividerSubtle)
        displayedDays.forEachIndexed { idx, day ->
          val dayTitle = if (idx == 0) "Yesterday · ${day.fullDateLabel}" else day.fullDateLabel
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(
                index = 2 + idx,
                triggerKey = "prev_day_${day.dateKey}"
              )
              .padding(vertical = 6.dp)
              .testTag("admin_previous_day_row_${day.dateKey}"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = dayTitle,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = CartInkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = if (day.orderCount == 0) {
                  "No orders"
                } else {
                  "${day.orderCount} order${if (day.orderCount == 1) "" else "s"}"
                },
                fontSize = 11.5.sp,
                color = CartMutedLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = AdminHomeAnalytics.formatTzs(day.incomeTzs),
              fontSize = 13.5.sp,
              fontWeight = if (day.incomeTzs > 0L) FontWeight.SemiBold else FontWeight.Normal,
              color = if (day.incomeTzs > 0L) CartInkPrimary else CartMutedLabel,
              modifier = Modifier.testTag("admin_previous_day_amount_${day.dateKey}")
            )
          }
          if (idx < displayedDays.lastIndex) {
            HorizontalDivider(color = CartDividerSubtle.copy(alpha = 0.7f))
          }
        }

        if (previousDayPoints.size > 6) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth()
          ) {
            TextButton(
              onClick = { showAllDays = !showAllDays },
              modifier = Modifier.testTag("admin_home_previous_days_show_more")
            ) {
              Text(
                text = if (showAllDays) "Show less" else "Show more",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = CartInkPrimary
              )
            }
          }
        }
      }
    }
  }
}
