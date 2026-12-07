package com.example.ui.admin

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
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
import com.example.model.ActiveOrder
import com.example.model.PastOrder
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlin.math.roundToInt

private val AdminProfitEmerald = Color(0xFF059669)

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
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // 1. Earnings Today Card
      AdminEarningsTodayCard(
        summary = summary,
        modifier = Modifier.staggeredEntrance(index = 0)
      )

      // 2. Minimalist Income Growth Graph Card
      AdminIncomeGrowthGraphCard(
        summary = summary,
        selectedRange = selectedRange,
        onSelectRange = { selectedRange = it },
        modifier = Modifier.staggeredEntrance(index = 1)
      )

      // 3. Income for Previous Days Card
      AdminPreviousDaysIncomeCard(
        previousDayPoints = previousDayPoints,
        range = selectedRange,
        modifier = Modifier.staggeredEntrance(index = 2)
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
private fun AdminIncomeGrowthGraphCard(
  summary: AdminFinanceSummary,
  selectedRange: FinanceChartRange,
  onSelectRange: (FinanceChartRange) -> Unit,
  modifier: Modifier = Modifier
) {
  val points = summary.dailyPoints
  var selectedPointIndex by remember(points) {
    mutableIntStateOf((points.lastIndex).coerceAtLeast(0))
  }
  val focusedPoint = points.getOrNull(selectedPointIndex) ?: points.lastOrNull()

  val growthPercent = remember(points, summary.incomeDeltaVsYesterdayPercent) {
    if (points.size >= 4) {
      val split = points.size / 2
      val earlierHalf = points.take(split).sumOf { it.incomeTzs }
      val recentHalf = points.drop(split).sumOf { it.incomeTzs }
      when {
        earlierHalf > 0L -> (((recentHalf - earlierHalf).toDouble() / earlierHalf.toDouble()) * 100.0).roundToInt()
        else -> summary.incomeDeltaVsYesterdayPercent
      }
    } else {
      summary.incomeDeltaVsYesterdayPercent
    }
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_home_income_growth_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Minimalist header: Title + Period Total + Compact 7D/14D/30D Pills
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = "Income Growth",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            if (growthPercent != null) {
              val isPositive = growthPercent >= 0
              val badgeColor = if (isPositive) AdminProfitEmerald else ErrorRed
              Surface(
                shape = RoundedCornerShape(9999.dp),
                color = badgeColor.copy(alpha = 0.12f)
              ) {
                Text(
                  text = "${if (growthPercent > 0) "+" else ""}$growthPercent%",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = badgeColor,
                  modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .testTag("admin_income_growth_badge")
                )
              }
            }
          }
          Text(
            text = "${selectedRange.label} total · ${AdminHomeAnalytics.formatTzs(summary.periodIncomeTzs)}",
            fontSize = 12.sp,
            color = TextSubdued,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("admin_income_growth_period_total")
          )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier
            .clip(RoundedCornerShape(9999.dp))
            .background(BorderMuted.copy(alpha = 0.22f))
            .padding(3.dp)
        ) {
          FinanceChartRange.entries.forEach { rangeOption ->
            val selected = rangeOption == selectedRange
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = if (selected) SurfacePure else Color.Transparent,
              shadowElevation = if (selected) 1.dp else 0.dp,
              modifier = Modifier
                .clip(RoundedCornerShape(9999.dp))
                .clickable { onSelectRange(rangeOption) }
                .testTag("admin_growth_range_${rangeOption.label.lowercase()}")
            ) {
              Text(
                text = rangeOption.label,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) BrandBlue else TextSubdued,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
              )
            }
          }
        }
      }

      // Focused day readout (interactive on tap)
      if (focusedPoint != null) {
        Text(
          text = "${focusedPoint.fullDateLabel} · ${AdminHomeAnalytics.formatTzs(focusedPoint.incomeTzs)}",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = BrandBlue,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("admin_income_growth_selected_readout")
        )
      }

      // Minimalist Smooth Line + Soft Area Canvas
      MinimalistIncomeLineChart(
        points = points,
        selectedIndex = selectedPointIndex,
        onSelectIndex = { selectedPointIndex = it },
        modifier = Modifier
          .fillMaxWidth()
          .height(140.dp)
          .testTag("admin_home_income_growth_canvas")
      )

      // Minimalist X-Axis Labels
      MinimalistChartXAxisLabels(
        points = points,
        selectedIndex = selectedPointIndex
      )
    }
  }
}

@Composable
private fun MinimalistIncomeLineChart(
  points: List<DailyFinancePoint>,
  selectedIndex: Int,
  onSelectIndex: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val maxIncome = remember(points) {
    (points.maxOfOrNull { it.incomeTzs } ?: 0L).coerceAtLeast(1L)
  }
  val hasAnyIncome = remember(points) { points.any { it.incomeTzs > 0L } }
  val animatedReveal by animateFloatAsState(
    targetValue = 1f,
    animationSpec = tween(durationMillis = 320),
    label = "income_growth_reveal"
  )

  Box(modifier = modifier) {
    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .pointerInput(points) {
          detectTapGestures { offset ->
            if (points.size <= 1 || size.width <= 0) return@detectTapGestures
            val horizontalPad = 14.dp.toPx()
            val usableW = (size.width - horizontalPad * 2f).coerceAtLeast(1f)
            val ratio = ((offset.x - horizontalPad) / usableW).coerceIn(0f, 1f)
            val nearest = (ratio * points.lastIndex).roundToInt().coerceIn(0, points.lastIndex)
            onSelectIndex(nearest)
          }
        }
    ) {
      val leftPad = 14.dp.toPx()
      val rightPad = 14.dp.toPx()
      val topPad = 14.dp.toPx()
      val bottomPad = 12.dp.toPx()

      val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
      val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
      val baseY = topPad + chartH

      // Two whisper-light guide lines only (baseline + mid)
      drawLine(
        color = BorderMuted.copy(alpha = 0.45f),
        start = Offset(leftPad, baseY),
        end = Offset(leftPad + chartW, baseY),
        strokeWidth = 1.dp.toPx()
      )
      drawLine(
        color = BorderMuted.copy(alpha = 0.25f),
        start = Offset(leftPad, topPad + chartH * 0.5f),
        end = Offset(leftPad + chartW, topPad + chartH * 0.5f),
        strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
      )

      if (points.isEmpty()) return@Canvas

      val coords = points.mapIndexed { idx, pt ->
        val x = if (points.size == 1) {
          leftPad + chartW / 2f
        } else {
          leftPad + chartW * (idx.toFloat() / points.lastIndex.toFloat())
        }
        val normalized = if (hasAnyIncome) {
          (pt.incomeTzs.toFloat() / maxIncome.toFloat()).coerceIn(0f, 1f) * animatedReveal
        } else {
          0f
        }
        val y = baseY - chartH * normalized
        Offset(x, y)
      }

      val linePath = Path().apply {
        moveTo(coords.first().x, coords.first().y)
        for (i in 0 until coords.lastIndex) {
          val p0 = coords[i]
          val p1 = coords[i + 1]
          val midX = (p0.x + p1.x) / 2f
          cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
        }
      }

      if (hasAnyIncome) {
        val fillPath = Path().apply {
          addPath(linePath)
          lineTo(coords.last().x, baseY)
          lineTo(coords.first().x, baseY)
          close()
        }
        drawPath(
          path = fillPath,
          brush = Brush.verticalGradient(
            colors = listOf(
              BrandBlue.copy(alpha = 0.20f),
              BrandBlue.copy(alpha = 0.01f)
            ),
            startY = topPad,
            endY = baseY
          )
        )
      }

      drawPath(
        path = linePath,
        color = if (hasAnyIncome) BrandBlue else BorderMuted,
        style = Stroke(
          width = 2.6.dp.toPx(),
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
      )

      // Subtle dots along the curve (larger focused ring on selected index)
      val showAllDots = coords.size <= 14
      coords.forEachIndexed { idx, center ->
        val isSelected = idx == selectedIndex
        if (isSelected) {
          drawCircle(
            color = BrandBlue.copy(alpha = 0.18f),
            radius = 9.dp.toPx(),
            center = center
          )
          drawCircle(
            color = Color.White,
            radius = 5.dp.toPx(),
            center = center
          )
          drawCircle(
            color = BrandBlue,
            radius = 3.5.dp.toPx(),
            center = center
          )
        } else if (showAllDots && points[idx].incomeTzs > 0L) {
          drawCircle(
            color = Color.White,
            radius = 3.2.dp.toPx(),
            center = center
          )
          drawCircle(
            color = BrandBlue,
            radius = 2.2.dp.toPx(),
            center = center
          )
        }
      }
    }
  }
}

@Composable
private fun MinimalistChartXAxisLabels(
  points: List<DailyFinancePoint>,
  selectedIndex: Int
) {
  if (points.isEmpty()) return

  val labelIndices = remember(points) {
    when {
      points.size <= 7 -> points.indices.toList()
      points.size <= 14 -> listOf(0, 3, 6, 9, 13).filter { it in points.indices }
      else -> listOf(0, 7, 14, 21, points.lastIndex).distinct().filter { it in points.indices }
    }
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 6.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    labelIndices.forEach { idx ->
      val pt = points[idx]
      val isFocused = idx == selectedIndex
      Text(
        text = pt.dayShortLabel,
        fontSize = 10.5.sp,
        fontWeight = if (isFocused || pt.isToday) FontWeight.Bold else FontWeight.Medium,
        color = if (isFocused) BrandBlue else TextSubdued,
        maxLines = 1
      )
    }
  }
}

@Composable
private fun AdminPreviousDaysIncomeCard(
  previousDayPoints: List<DailyFinancePoint>,
  range: FinanceChartRange,
  modifier: Modifier = Modifier
) {
  val previousTotalTzs = remember(previousDayPoints) {
    previousDayPoints.sumOf { it.incomeTzs }
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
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
              imageVector = Icons.Default.CalendarToday,
              contentDescription = null,
              tint = AdminProfitEmerald,
              modifier = Modifier.size(16.dp)
            )
          }
          Column {
            Text(
              text = "Previous Days Income",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            Text(
              text = "Last ${previousDayPoints.size} day${if (previousDayPoints.size == 1) "" else "s"} (${range.label})",
              fontSize = 11.sp,
              color = TextSubdued
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = AdminProfitEmerald.copy(alpha = 0.12f)
        ) {
          Text(
            text = AdminHomeAnalytics.formatTzs(previousTotalTzs),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AdminProfitEmerald,
            modifier = Modifier
              .padding(horizontal = 10.dp, vertical = 5.dp)
              .testTag("admin_home_previous_days_total")
          )
        }
      }

      if (previousDayPoints.isEmpty()) {
        Text(
          text = "No previous days available.",
          fontSize = 12.5.sp,
          color = TextSubdued,
          modifier = Modifier.testTag("admin_home_previous_days_empty")
        )
      } else {
        var showAllDays by remember(range) { mutableStateOf(false) }
        val displayedDays = remember(previousDayPoints, showAllDays) {
          if (showAllDays) previousDayPoints else previousDayPoints.take(6)
        }

        HorizontalDivider(color = BorderMuted.copy(alpha = 0.35f))
        displayedDays.forEachIndexed { idx, day ->
          val dayTitle = if (idx == 0) "Yesterday · ${day.fullDateLabel}" else day.fullDateLabel
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(
                index = idx.coerceAtMost(5),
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
                fontWeight = FontWeight.SemiBold,
                color = TextOnSurface,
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
                color = TextSubdued,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = AdminHomeAnalytics.formatTzs(day.incomeTzs),
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              color = if (day.incomeTzs > 0L) AdminProfitEmerald else TextSubdued,
              modifier = Modifier.testTag("admin_previous_day_amount_${day.dateKey}")
            )
          }
          if (idx < displayedDays.lastIndex) {
            HorizontalDivider(color = BorderMuted.copy(alpha = 0.25f))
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
                color = BrandBlue
              )
            }
          }
        }
      }
    }
  }
}
