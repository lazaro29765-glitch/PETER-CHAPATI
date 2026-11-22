package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

internal val AdminProfitEmerald = Color(0xFF059669)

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
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("admin_income_profit_chart_card")
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Minimal header + segmented range selector
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Income & Profit",
          fontSize = 15.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextOnSurface
        )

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
              color = if (isSelected) SurfacePure else Color.Transparent,
              shadowElevation = if (isSelected) 1.dp else 0.dp,
              modifier = Modifier.testTag("chart_range_${range.label.lowercase()}")
            ) {
              Text(
                text = range.label,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) TextOnSurface else TextSubdued,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
              )
            }
          }
        }
      }

      // Single-line selected day readout + color legend
      if (inspectedDay != null) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_selected_day_callout"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "${inspectedDay.fullDateLabel} · ${inspectedDay.orderCount} order${if (inspectedDay.orderCount == 1) "" else "s"}",
            fontSize = 11.5.sp,
            color = TextSubdued,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(BrandBlue)
              )
              Text(
                text = AdminHomeAnalytics.formatTzs(inspectedDay.incomeTzs),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextOnSurface
              )
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(AdminProfitEmerald)
              )
              Text(
                text = AdminHomeAnalytics.formatTzs(inspectedDay.profitTzs),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = AdminProfitEmerald
              )
            }
          }
        }
      }

      // Clean dual-series Canvas chart
      val points = summary.dailyPoints
      val maxIncome = (points.maxOfOrNull { it.incomeTzs } ?: 0L).coerceAtLeast(1L)
      val yAxisTopValue = if (summary.periodIncomeTzs == 0L) 10_000L else maxIncome

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(184.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(
          modifier = Modifier
            .width(34.dp)
            .height(170.dp)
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

        Spacer(modifier = Modifier.width(8.dp))

        Spacer(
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
            .drawWithCache {
              val chartTop = 10.dp.toPx()
              val chartBottom = size.height - 10.dp.toPx()
              val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)
              val n = points.size
              val slotWidth = if (n > 0) size.width / n.toFloat() else 0f
              val barWidth = (slotWidth * 0.36f).coerceIn(4.dp.toPx(), 18.dp.toPx())
              val barCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
              val minBarHeight = 4.dp.toPx()
              val hairlineStrokeWidth = 1.dp.toPx()
              val lineStroke = Stroke(
                width = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
              )
              val pointRingStroke = Stroke(width = 2.dp.toPx())
              val areaBrush = Brush.verticalGradient(
                colors = listOf(
                  BrandBlue.copy(alpha = 0.14f),
                  BrandBlue.copy(alpha = 0.0f)
                ),
                startY = chartTop,
                endY = chartBottom
              )

              val incomeOffsets = ArrayList<Offset>(n)
              val profitBarHeights = FloatArray(n)
              if (n > 0) {
                points.forEachIndexed { index, pt ->
                  val centerX = slotWidth * index + slotWidth / 2f
                  val incomeFraction = if (summary.periodIncomeTzs == 0L) 0f else (pt.incomeTzs.toFloat() / maxIncome.toFloat()).coerceIn(0f, 1f)
                  val profitFraction = if (summary.periodIncomeTzs == 0L) 0f else (pt.profitTzs.toFloat() / maxIncome.toFloat()).coerceIn(0f, 1f)
                  incomeOffsets.add(Offset(centerX, chartBottom - (incomeFraction * chartHeight)))
                  profitBarHeights[index] = if (profitFraction > 0f) {
                    (profitFraction * chartHeight).coerceAtLeast(minBarHeight)
                  } else {
                    0f
                  }
                }
              }

              val linePath = Path()
              val areaPath = Path()
              if (incomeOffsets.size >= 2 && summary.periodIncomeTzs > 0L) {
                linePath.moveTo(incomeOffsets[0].x, incomeOffsets[0].y)
                for (i in 0 until incomeOffsets.lastIndex) {
                  val p0 = incomeOffsets[i]
                  val p1 = incomeOffsets[i + 1]
                  val midX = (p0.x + p1.x) / 2f
                  linePath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
                areaPath.addPath(linePath)
                areaPath.lineTo(incomeOffsets.last().x, chartBottom)
                areaPath.lineTo(incomeOffsets.first().x, chartBottom)
                areaPath.close()
              }

              val gridYTop = chartTop
              val gridYMid = chartTop + chartHeight * 0.5f
              val gridYBottom = chartBottom
              val gridLineColorLight = BorderMuted.copy(alpha = 0.30f)
              val gridLineColorBase = BorderMuted.copy(alpha = 0.65f)
              val mutedBarColor = AdminProfitEmerald.copy(alpha = 0.68f)
              val haloRadius = 8.dp.toPx()
              val dotRadius = 4.2.dp.toPx()
              val haloColor = BrandBlue.copy(alpha = 0.16f)

              onDrawBehind {
                if (n == 0) return@onDrawBehind

                drawLine(gridLineColorLight, Offset(0f, gridYTop), Offset(size.width, gridYTop), hairlineStrokeWidth)
                drawLine(gridLineColorLight, Offset(0f, gridYMid), Offset(size.width, gridYMid), hairlineStrokeWidth)
                drawLine(gridLineColorBase, Offset(0f, gridYBottom), Offset(size.width, gridYBottom), hairlineStrokeWidth)

                for (index in 0 until n) {
                  val profitBarHeight = profitBarHeights[index]
                  if (profitBarHeight > 0f) {
                    val centerX = incomeOffsets[index].x
                    drawRoundRect(
                      color = if (index == selectedDayIndex) AdminProfitEmerald else mutedBarColor,
                      topLeft = Offset(centerX - barWidth / 2f, chartBottom - profitBarHeight),
                      size = Size(barWidth, profitBarHeight),
                      cornerRadius = barCorner
                    )
                  }
                }

                if (incomeOffsets.size >= 2 && summary.periodIncomeTzs > 0L) {
                  drawPath(path = areaPath, brush = areaBrush)
                  drawPath(path = linePath, color = BrandBlue, style = lineStroke)
                }

                if (selectedDayIndex in incomeOffsets.indices) {
                  val center = incomeOffsets[selectedDayIndex]
                  drawCircle(color = haloColor, radius = haloRadius, center = center)
                  drawCircle(color = SurfacePure, radius = dotRadius, center = center)
                  drawCircle(color = BrandBlue, radius = dotRadius, center = center, style = pointRingStroke)
                }
              }
            }
        )
      }

      // X-axis date labels
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 42.dp),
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
              fontWeight = if (isSelected || pt.isToday) FontWeight.SemiBold else FontWeight.Normal,
              color = if (isSelected) BrandBlue else TextSubdued,
              maxLines = 1
            )
          }
        }
      }

      if (summary.periodIncomeTzs == 0L) {
        Text(
          text = "No completed orders in this period yet.",
          fontSize = 11.5.sp,
          color = TextSubdued,
          modifier = Modifier.testTag("chart_empty_notice")
        )
      }
    }
  }
}
