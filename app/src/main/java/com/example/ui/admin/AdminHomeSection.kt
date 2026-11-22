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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.OrderRepository
import com.example.model.ActiveOrder
import com.example.model.PastOrder
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlin.math.roundToInt

@Composable
fun AdminHomeSection(
  activeOrders: List<ActiveOrder>,
  pastOrders: List<PastOrder>,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  var selectedRange by remember { mutableStateOf(FinanceChartRange.SEVEN_DAYS) }
  var profitMarginPercent by remember {
    mutableIntStateOf(OrderRepository.getProfitMarginPercent(context))
  }
  var showMarginDialog by remember { mutableStateOf(false) }

  val summary = remember(activeOrders, pastOrders, selectedRange, profitMarginPercent) {
    AdminHomeAnalytics.buildSummary(
      activeOrders = activeOrders,
      pastOrders = pastOrders,
      range = selectedRange,
      profitMarginPercent = profitMarginPercent
    )
  }

  var selectedDayIndex by remember(selectedRange, summary.dailyPoints.size) {
    mutableIntStateOf((summary.dailyPoints.size - 1).coerceAtLeast(0))
  }
  LaunchedEffect(summary.dailyPoints.size) {
    if (selectedDayIndex !in summary.dailyPoints.indices) {
      selectedDayIndex = (summary.dailyPoints.size - 1).coerceAtLeast(0)
    }
  }
  val inspectedDay = summary.dailyPoints.getOrNull(selectedDayIndex) ?: summary.dailyPoints.lastOrNull()

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .testTag("admin_home_section_root"),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // 1. Clean Minimalist Financial Summary (Today + Period Totals)
    AdminTodayFinanceOverviewCard(
      summary = summary,
      selectedRange = selectedRange,
      onEditMarginClick = { showMarginDialog = true }
    )

    // 2. Dual Income Trend & Profit Gained / Day Chart
    AdminIncomeProfitChartCard(
      summary = summary,
      selectedRange = selectedRange,
      onSelectRange = { selectedRange = it },
      selectedDayIndex = selectedDayIndex,
      onSelectDayIndex = { idx -> selectedDayIndex = idx },
      inspectedDay = inspectedDay
    )

    // 3. Minimal Daily Ledger (Recent active days only)
    AdminDailyFinanceBreakdownCard(
      summary = summary,
      selectedDayIndex = selectedDayIndex,
      onSelectDayIndex = { idx -> selectedDayIndex = idx }
    )

    Spacer(modifier = Modifier.height(6.dp))
  }

  if (showMarginDialog) {
    ProfitMarginConfigDialog(
      currentMarginPercent = profitMarginPercent,
      onDismiss = { showMarginDialog = false },
      onSave = { newMargin ->
        profitMarginPercent = newMargin
        OrderRepository.setProfitMarginPercent(context, newMargin)
        showMarginDialog = false
      }
    )
  }
}

@Composable
private fun AdminTodayFinanceOverviewCard(
  summary: AdminFinanceSummary,
  selectedRange: FinanceChartRange,
  onEditMarginClick: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("admin_today_finance_hero_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Today",
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextOnSurface
        )

        Surface(
          onClick = onEditMarginClick,
          shape = RoundedCornerShape(9999.dp),
          color = SecondaryContainer,
          modifier = Modifier
            .heightIn(min = 32.dp)
            .testTag("admin_edit_margin_button")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Edit,
              contentDescription = "Edit profit margin",
              tint = TextSubdued,
              modifier = Modifier.size(12.dp)
            )
            Text(
              text = "Margin ${summary.profitMarginPercent}%",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Text(
            text = "Income",
            fontSize = 11.5.sp,
            color = TextSubdued
          )
          Text(
            text = AdminHomeAnalytics.formatTzs(summary.todayIncomeTzs),
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("admin_today_income_value")
          )
          val delta = summary.incomeDeltaVsYesterdayPercent
          val caption = buildString {
            append("${summary.todayOrderCount} order${if (summary.todayOrderCount == 1) "" else "s"}")
            if (delta != null) {
              append(" · ${if (delta >= 0) "+" else ""}$delta% vs yesterday")
            }
          }
          Text(
            text = caption,
            fontSize = 11.sp,
            color = TextSubdued,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        VerticalDivider(
          color = BorderMuted.copy(alpha = 0.45f),
          modifier = Modifier
            .height(52.dp)
            .padding(horizontal = 14.dp)
        )

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Text(
            text = "Profit Gained",
            fontSize = 11.5.sp,
            color = TextSubdued
          )
          Text(
            text = AdminHomeAnalytics.formatTzs(summary.todayProfitTzs),
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = AdminProfitEmerald,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("admin_today_profit_value")
          )
          Text(
            text = "${summary.profitMarginPercent}% net margin",
            fontSize = 11.sp,
            color = TextSubdued,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      HorizontalDivider(color = BorderMuted.copy(alpha = 0.4f))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .testTag("admin_period_income_card"),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = "${selectedRange.days}-Day Income",
            fontSize = 11.sp,
            color = TextSubdued
          )
          Text(
            text = AdminHomeAnalytics.formatTzs(summary.periodIncomeTzs),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Column(
          horizontalAlignment = Alignment.End,
          modifier = Modifier
            .weight(1f)
            .testTag("admin_period_profit_card"),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = "${selectedRange.days}-Day Profit",
            fontSize = 11.sp,
            color = TextSubdued
          )
          Text(
            text = AdminHomeAnalytics.formatTzs(summary.periodProfitTzs),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = AdminProfitEmerald,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

@Composable
private fun AdminDailyFinanceBreakdownCard(
  summary: AdminFinanceSummary,
  selectedDayIndex: Int,
  onSelectDayIndex: (Int) -> Unit
) {
  val recentDays = remember(summary.dailyPoints) {
    val activeDays = summary.dailyPoints
      .mapIndexed { idx, pt -> idx to pt }
      .filter { (_, pt) -> pt.orderCount > 0 || pt.isToday }
      .reversed()
    activeDays.take(5)
  }

  if (recentDays.isEmpty()) return

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("admin_daily_breakdown_card")
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
      Text(
        text = "Recent Days",
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = TextOnSurface,
        modifier = Modifier.padding(bottom = 8.dp)
      )

      recentDays.forEachIndexed { rowPos, (originalIdx, day) ->
        val isSelected = originalIdx == selectedDayIndex
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              if (isSelected) BrandBlue.copy(alpha = 0.05f) else Color.Transparent,
              RoundedCornerShape(10.dp)
            )
            .clickable { onSelectDayIndex(originalIdx) }
            .padding(horizontal = 6.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = day.fullDateLabel,
              fontSize = 12.5.sp,
              fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
              color = TextOnSurface
            )
            Text(
              text = "${day.orderCount} order${if (day.orderCount == 1) "" else "s"}",
              fontSize = 11.sp,
              color = TextSubdued
            )
          }

          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = AdminHomeAnalytics.formatTzs(day.incomeTzs),
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface
            )
            Text(
              text = "+${AdminHomeAnalytics.formatTzs(day.profitTzs)}",
              fontSize = 11.sp,
              fontWeight = FontWeight.Medium,
              color = AdminProfitEmerald
            )
          }
        }
        if (rowPos < recentDays.lastIndex) {
          HorizontalDivider(color = BorderMuted.copy(alpha = 0.3f))
        }
      }
    }
  }
}

@Composable
private fun ProfitMarginConfigDialog(
  currentMarginPercent: Int,
  onDismiss: () -> Unit,
  onSave: (Int) -> Unit
) {
  var marginInput by remember { mutableStateOf(currentMarginPercent.toString()) }
  var validationError by remember { mutableStateOf<String?>(null) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = SurfacePure,
      shadowElevation = 6.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 24.dp)
        .testTag("admin_profit_margin_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(
          text = "Profit Margin",
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )

        Text(
          text = "Used to calculate daily profit from order income.",
          fontSize = 12.5.sp,
          color = TextSubdued
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          listOf(25, 35, 45, 55).forEach { preset ->
            val selected = marginInput == preset.toString()
            Surface(
              onClick = {
                marginInput = preset.toString()
                validationError = null
              },
              shape = RoundedCornerShape(9999.dp),
              color = if (selected) AdminProfitEmerald else SecondaryContainer,
              modifier = Modifier.weight(1f)
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 8.dp)
              ) {
                Text(
                  text = "$preset%",
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = if (selected) Color.White else TextOnSurface
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = marginInput,
          onValueChange = { raw ->
            if (raw.all { it.isDigit() } && raw.length <= 2) {
              marginInput = raw
              validationError = null
            }
          },
          label = { Text("Margin (%)") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AdminProfitEmerald,
            unfocusedBorderColor = BorderMuted
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_profit_margin_input")
        )

        val previewMargin = marginInput.toIntOrNull()?.coerceIn(1, 95) ?: currentMarginPercent
        Text(
          text = "TZS 10,000 income = ${AdminHomeAnalytics.formatTzs((10_000.0 * previewMargin / 100.0).roundToInt().toLong())} profit",
          fontSize = 11.5.sp,
          color = AdminProfitEmerald
        )

        if (validationError != null) {
          Text(
            text = validationError!!,
            fontSize = 11.5.sp,
            color = ErrorRed
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          TextButton(onClick = onDismiss) {
            Text("Cancel", color = TextSubdued)
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = {
              val parsed = marginInput.toIntOrNull()
              if (parsed == null || parsed !in 1..95) {
                validationError = "Enter a value between 1% and 95%."
              } else {
                onSave(parsed)
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = AdminProfitEmerald),
            modifier = Modifier.testTag("admin_profit_margin_save_button")
          ) {
            Text("Save", fontWeight = FontWeight.SemiBold, color = Color.White)
          }
        }
      }
    }
  }
}
