package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

internal val AdminProfitEmerald = Color(0xFF059669)
internal val AdminProfitEmeraldSoft = Color(0xFFECFDF5)

@Composable
internal fun AdminIncomeProfitChartCard(
  summary: AdminFinanceSummary,
  selectedRange: FinanceChartRange,
  onSelectRange: (FinanceChartRange) -> Unit,
  selectedDayIndex: Int,
  onSelectDayIndex: (Int) -> Unit,
  inspectedDay: DailyFinancePoint?
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("admin_income_profit_chart_card")
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Header + Range Switcher
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Income & Daily Profit Trend",
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = "Tap any day to inspect income vs profit",
            fontSize = 11.sp,
            color = TextSubdued
          )
        }

        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(9999.dp))
            .background(SecondaryContainer)
            .padding(3.dp),
          horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          FinanceChartRange.entries.forEach { range ->
            val isSelected = range == selectedRange
            Surface(
              onClick = { onSelectRange(range) },
              shape = RoundedCornerShape(9999.dp),
              color = if (isSelected) BrandBlue else Color.Transparent,
              modifier = Modifier.testTag("chart_range_${range.label.lowercase()}")
            ) {
              Text(
                text = range.label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) Color.White else TextSubdued,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
              )
            }
          }
        }
      }

      // Series Legend
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(
            modifier = Modifier
              .width(14.dp)
              .height(3.dp)
              .clip(RoundedCornerShape(9999.dp))
              .background(BrandBlue)
          )
          Text(
            text = "Income Trend",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .clip(RoundedCornerShape(3.dp))
              .background(AdminProfitEmerald)
          )
          Text(
            text = "Profit Gained / Day",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface
          )
        }
      }

      // Selected Day Callout Strip
      if (inspectedDay != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = BackgroundCream,
          border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.8f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_selected_day_callout")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.weight(1f)
            ) {
              Icon(
                imageVector = Icons.Default.CalendarToday,
                contentDescription = null,
                tint = BrandBlue,
                modifier = Modifier.size(14.dp)
              )
              Column {
                Text(
                  text = inspectedDay.fullDateLabel,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextOnSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = "${inspectedDay.orderCount} order${if (inspectedDay.orderCount == 1) "" else "s"}",
                  fontSize = 10.sp,
                  color = TextSubdued
                )
              }
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "Income",
                  fontSize = 9.5.sp,
                  color = TextSubdued
                )
                Text(
                  text = AdminHomeAnalytics.formatTzs(inspectedDay.incomeTzs),
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = BrandBlue
                )
              }

              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "Profit",
                  fontSize = 9.5.sp,
                  color = TextSubdued
                )
                Text(
                  text = AdminHomeAnalytics.formatTzs(inspectedDay.profitTzs),
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = AdminProfitEmerald
                )
              }
            }
          }
        }
      }

      // Canvas Chart (Y-axis labels + Dual Income Curve & Daily Profit Bars)
      val points = summary.dailyPoints
      val maxIncome = (points.maxOfOrNull { it.incomeTzs } ?: 0L).coerceAtLeast(1L)
      val yAxisTopValue = if (summary.periodIncomeTzs == 0L) 10_000L else maxIncome

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(190.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        // Y-Axis Labels Column
        Column(
          modifier = Modifier
            .width(38.dp)
            .height(176.dp)
            .padding(vertical = 4.dp),
          verticalArrangement = Arrangement.SpaceBetween,
          horizontalAlignment = Alignment.End
        ) {
          Text(
            text = AdminHomeAnalytics.formatCompactTzs(yAxisTopValue),
            fontSize = 9.5.sp,
            color = TextSubdued
          )
          Text(
            text = AdminHomeAnalytics.formatCompactTzs(yAxisTopValue / 2L),
            fontSize = 9.5.sp,
            color = TextSubdued
          )
          Text(
            text = "0",
            fontSize = 9.5.sp,
            color = TextSubdued
          )
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Interactive Canvas Plot
        Canvas(
          modifier = Modifier
            .weight(1f)
            .fillMaxSize()
            .testTag("admin_income_profit_canvas")
            .pointerInput(points.size) {
              detectTapGestures { offset ->
                if (points.isNotEmpty() && size.width > 0) {
                  val slotWidth = size.width.toFloat() / points.size.toFloat()
                  val tapped = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                  onSelectDayIndex(tapped)
                }
              }
            }
        ) {
          val chartTop = 10.dp.toPx()
          val chartBottom = size.height - 12.dp.toPx()
          val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)
          val n = points.size
          if (n == 0) return@Canvas

          val slotWidth = size.width / n.toFloat()

          // Horizontal dashed gridlines (Top, Middle, Bottom)
          val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
          listOf(0f, 0.5f, 1f).forEach { fraction ->
            val y = chartTop + chartHeight * fraction
            drawLine(
              color = BorderMuted.copy(alpha = if (fraction == 1f) 0.9f else 0.55f),
              start = Offset(0f, y),
              end = Offset(size.width, y),
              strokeWidth = if (fraction == 1f) 1.5.dp.toPx() else 1.dp.toPx(),
              pathEffect = if (fraction == 1f) null else dashEffect
            )
          }

          // Vertical guide line for selected day
          if (selectedDayIndex in points.indices) {
            val selectedX = slotWidth * selectedDayIndex + slotWidth / 2f
            drawLine(
              color = BrandBlue.copy(alpha = 0.25f),
              start = Offset(selectedX, chartTop),
              end = Offset(selectedX, chartBottom),
              strokeWidth = 1.5.dp.toPx(),
              pathEffect = dashEffect
            )
          }

          // 1. Daily Profit Bars (Emerald) + subtle Income column backdrop
          val barWidth = (slotWidth * 0.44f).coerceIn(5.dp.toPx(), 24.dp.toPx())
          val incomeOffsets = ArrayList<Offset>(n)

          points.forEachIndexed { index, pt ->
            val centerX = slotWidth * index + slotWidth / 2f
            val isSelected = index == selectedDayIndex

            val incomeFraction = if (summary.periodIncomeTzs == 0L) 0f else (pt.incomeTzs.toFloat() / maxIncome.toFloat()).coerceIn(0f, 1f)
            val profitFraction = if (summary.periodIncomeTzs == 0L) 0f else (pt.profitTzs.toFloat() / maxIncome.toFloat()).coerceIn(0f, 1f)

            val incomeY = chartBottom - (incomeFraction * chartHeight)
            incomeOffsets.add(Offset(centerX, incomeY))

            // Faint income shadow bar behind profit bar
            if (incomeFraction > 0f) {
              val incBarHeight = (incomeFraction * chartHeight).coerceAtLeast(3.dp.toPx())
              drawRoundRect(
                color = BrandBlue.copy(alpha = if (isSelected) 0.16f else 0.08f),
                topLeft = Offset(centerX - barWidth / 2f, chartBottom - incBarHeight),
                size = Size(barWidth, incBarHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
              )
            }

            // Solid Profit Gained emerald bar
            if (profitFraction > 0f) {
              val profitBarHeight = (profitFraction * chartHeight).coerceAtLeast(4.dp.toPx())
              drawRoundRect(
                color = if (isSelected) AdminProfitEmerald else AdminProfitEmerald.copy(alpha = 0.78f),
                topLeft = Offset(centerX - barWidth / 2f, chartBottom - profitBarHeight),
                size = Size(barWidth, profitBarHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
              )
            } else {
              // Flat zero baseline marker so empty days remain legible
              drawRoundRect(
                color = BorderMuted.copy(alpha = 0.65f),
                topLeft = Offset(centerX - barWidth / 2f, chartBottom - 2.dp.toPx()),
                size = Size(barWidth, 2.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
              )
            }
          }

          // 2. Smooth Income Trend Line & Gradient Area Fill
          if (incomeOffsets.size >= 2 && summary.periodIncomeTzs > 0L) {
            val linePath = Path().apply {
              moveTo(incomeOffsets[0].x, incomeOffsets[0].y)
              for (i in 0 until incomeOffsets.lastIndex) {
                val p0 = incomeOffsets[i]
                val p1 = incomeOffsets[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
              }
            }

            val areaPath = Path().apply {
              addPath(linePath)
              lineTo(incomeOffsets.last().x, chartBottom)
              lineTo(incomeOffsets.first().x, chartBottom)
              close()
            }

            drawPath(
              path = areaPath,
              brush = Brush.verticalGradient(
                colors = listOf(
                  BrandBlue.copy(alpha = 0.22f),
                  BrandBlue.copy(alpha = 0.01f)
                ),
                startY = chartTop,
                endY = chartBottom
              )
            )

            drawPath(
              path = linePath,
              color = BrandBlue,
              style = Stroke(
                width = 2.6.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
              )
            )
          }

          // 3. Income Trend Circular Nodes (always highlight selected point)
          incomeOffsets.forEachIndexed { index, center ->
            val isSelected = index == selectedDayIndex
            if (isSelected || summary.periodIncomeTzs > 0L) {
              if (isSelected) {
                drawCircle(
                  color = BrandBlue.copy(alpha = 0.22f),
                  radius = 8.dp.toPx(),
                  center = center
                )
              }
              drawCircle(
                color = SurfacePure,
                radius = if (isSelected) 4.8.dp.toPx() else 3.2.dp.toPx(),
                center = center
              )
              drawCircle(
                color = BrandBlue,
                radius = if (isSelected) 4.8.dp.toPx() else 3.2.dp.toPx(),
                center = center,
                style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 1.8.dp.toPx())
              )
            }
          }
        }
      }

      // X-Axis Day Labels Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 44.dp),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        val labelStep = when (selectedRange) {
          FinanceChartRange.SEVEN_DAYS -> 1
          FinanceChartRange.FOURTEEN_DAYS -> 2
          FinanceChartRange.THIRTY_DAYS -> 5
        }
        points.forEachIndexed { index, pt ->
          val showLabel = index == 0 || index == points.lastIndex || index % labelStep == 0
          val isSelected = index == selectedDayIndex
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .weight(1f)
              .clickable { onSelectDayIndex(index) }
          ) {
            Text(
              text = if (showLabel) pt.dayShortLabel else "",
              fontSize = 9.5.sp,
              fontWeight = if (isSelected || pt.isToday) FontWeight.Bold else FontWeight.Medium,
              color = if (isSelected) BrandBlue else TextSubdued,
              maxLines = 1
            )
          }
        }
      }

      if (summary.periodIncomeTzs == 0L) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = AdminProfitEmeraldSoft,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_empty_notice")
        ) {
          Text(
            text = "No verified or completed orders in this window yet. New paid orders automatically populate your daily income & profit chart.",
            fontSize = 11.5.sp,
            color = PrimaryGreen,
            lineHeight = 16.sp,
            modifier = Modifier.padding(11.dp)
          )
        }
      }
    }
  }
}
