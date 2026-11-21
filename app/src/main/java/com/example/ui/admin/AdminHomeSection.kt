package com.example.ui.admin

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlin.math.roundToInt

@Composable
fun AdminHomeSection(
  activeOrders: List<ActiveOrder>,
  pastOrders: List<PastOrder>,
  onOpenOrdersTab: () -> Unit,
  onOpenQrScanner: () -> Unit,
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
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // 1. Hero Daily Overview Card (Today's Income & Profit Gained Today)
    AdminTodayFinanceHeroCard(
      summary = summary,
      onEditMarginClick = { showMarginDialog = true }
    )

    // 2. Period KPI Strip (Period Income + Profit Gained + Orders)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      AdminFinanceStatTile(
        title = "${selectedRange.days}-Day Income",
        value = AdminHomeAnalytics.formatTzs(summary.periodIncomeTzs),
        subtitle = "${summary.periodOrderCount} confirmed orders",
        icon = Icons.Default.Payments,
        accentColor = BrandBlue,
        modifier = Modifier
          .weight(1f)
          .testTag("admin_period_income_card")
      )

      AdminFinanceStatTile(
        title = "${selectedRange.days}-Day Profit",
        value = AdminHomeAnalytics.formatTzs(summary.periodProfitTzs),
        subtitle = "${summary.profitMarginPercent}% net margin",
        icon = Icons.Default.Savings,
        accentColor = AdminProfitEmerald,
        modifier = Modifier
          .weight(1f)
          .testTag("admin_period_profit_card")
      )
    }

    // 3. Interactive Dual Income Trend & Profit Per Day Chart Card
    AdminIncomeProfitChartCard(
      summary = summary,
      selectedRange = selectedRange,
      onSelectRange = { selectedRange = it },
      selectedDayIndex = selectedDayIndex,
      onSelectDayIndex = { idx -> selectedDayIndex = idx },
      inspectedDay = inspectedDay
    )

    // 4. Daily Income & Profit Breakdown List
    AdminDailyFinanceBreakdownCard(
      summary = summary,
      selectedDayIndex = selectedDayIndex,
      onSelectDayIndex = { idx -> selectedDayIndex = idx }
    )

    // 5. Quick Operations Actions (Orders Queue & QR Scanner)
    AdminHomeQuickActionsRow(
      pendingCount = summary.pendingReviewCount,
      onOpenOrdersTab = onOpenOrdersTab,
      onOpenQrScanner = onOpenQrScanner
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
private fun AdminTodayFinanceHeroCard(
  summary: AdminFinanceSummary,
  onEditMarginClick: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = PrimaryGreen,
    shadowElevation = 4.dp,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("admin_today_finance_hero_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.linearGradient(
            colors = listOf(
              Color(0xFF073E26),
              Color(0xFF0E5A38)
            )
          )
        )
        .padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "Business Performance",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
          Text(
            text = "Live revenue & daily profit gained",
            fontSize = 11.5.sp,
            color = Color.White.copy(alpha = 0.78f)
          )
        }

        // Interactive Profit Margin Chip
        Surface(
          onClick = onEditMarginClick,
          shape = RoundedCornerShape(9999.dp),
          color = Color.White.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
          modifier = Modifier
            .heightIn(min = 36.dp)
            .testTag("admin_edit_margin_button")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Edit,
              contentDescription = "Edit profit margin percentage",
              tint = Color.White,
              modifier = Modifier.size(13.dp)
            )
            Text(
              text = "Margin ${summary.profitMarginPercent}%",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text(
            text = "TODAY'S INCOME",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.78f),
            letterSpacing = 0.6.sp
          )
          Text(
            text = AdminHomeAnalytics.formatTzs(summary.todayIncomeTzs),
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("admin_today_income_value")
          )
          Text(
            text = "${summary.todayOrderCount} order${if (summary.todayOrderCount == 1) "" else "s"} today",
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.85f)
          )
        }

        Column(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF10B981).copy(alpha = 0.24f))
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text(
            text = "PROFIT GAINED TODAY",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFD1FAE5),
            letterSpacing = 0.6.sp
          )
          Text(
            text = AdminHomeAnalytics.formatTzs(summary.todayProfitTzs),
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFFA7F3D0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("admin_today_profit_value")
          )

          val delta = summary.incomeDeltaVsYesterdayPercent
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            if (delta != null) {
              Icon(
                imageVector = if (delta >= 0) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                contentDescription = null,
                tint = if (delta >= 0) Color(0xFFA7F3D0) else Color(0xFFFCA5A5),
                modifier = Modifier.size(13.dp)
              )
              Text(
                text = "${if (delta >= 0) "+" else ""}$delta% vs yesterday",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (delta >= 0) Color(0xFFD1FAE5) else Color(0xFFFECACA)
              )
            } else {
              Text(
                text = "Est. at ${summary.profitMarginPercent}% margin",
                fontSize = 10.5.sp,
                color = Color(0xFFD1FAE5)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AdminFinanceStatTile(
  title: String,
  value: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.65f)),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(13.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.12f))
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(15.dp)
          )
        }
        Text(
          text = title,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextSubdued,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Text(
        text = value,
        fontSize = 15.sp,
        fontWeight = FontWeight.ExtraBold,
        color = TextOnSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )

      Text(
        text = subtitle,
        fontSize = 10.5.sp,
        color = TextSubdued,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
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
    if (activeDays.isNotEmpty()) activeDays.take(7) else summary.dailyPoints.mapIndexed { idx, pt -> idx to pt }.reversed().take(5)
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("admin_daily_breakdown_card")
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
          text = "Daily Income & Profit Log",
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )
        Text(
          text = "Tap row to highlight",
          fontSize = 11.sp,
          color = TextSubdued
        )
      }

      recentDays.forEachIndexed { rowPos, (originalIdx, day) ->
        val isSelected = originalIdx == selectedDayIndex
        Surface(
          onClick = { onSelectDayIndex(originalIdx) },
          shape = RoundedCornerShape(12.dp),
          color = if (isSelected) BrandBlue.copy(alpha = 0.08f) else BackgroundCream.copy(alpha = 0.65f),
          border = if (isSelected) BorderStroke(1.dp, BrandBlue.copy(alpha = 0.45f)) else null,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = day.fullDateLabel,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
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
                fontWeight = FontWeight.Bold,
                color = BrandBlue
              )
              Text(
                text = "+${AdminHomeAnalytics.formatTzs(day.profitTzs)} profit",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = AdminProfitEmerald
              )
            }
          }
        }
        if (rowPos < recentDays.lastIndex) {
          HorizontalDivider(color = BorderMuted.copy(alpha = 0.35f))
        }
      }
    }
  }
}

@Composable
private fun AdminHomeQuickActionsRow(
  pendingCount: Int,
  onOpenOrdersTab: () -> Unit,
  onOpenQrScanner: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Surface(
      onClick = onOpenOrdersTab,
      shape = RoundedCornerShape(16.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
      modifier = Modifier
        .weight(1f)
        .heightIn(min = 56.dp)
        .testTag("admin_home_open_orders_button")
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
            contentDescription = null,
            tint = BrandBlue,
            modifier = Modifier.size(18.dp)
          )
          Column {
            Text(
              text = "Orders Queue",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            Text(
              text = "$pendingCount pending",
              fontSize = 10.5.sp,
              color = TextSubdued
            )
          }
        }
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          tint = TextSubdued,
          modifier = Modifier.size(16.dp)
        )
      }
    }

    Button(
      onClick = onOpenQrScanner,
      colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
      shape = RoundedCornerShape(16.dp),
      contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
      modifier = Modifier
        .weight(1f)
        .heightIn(min = 56.dp)
        .testTag("admin_home_scan_qr_button")
    ) {
      Icon(
        imageVector = Icons.Default.QrCodeScanner,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(18.dp)
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "Scan Order QR",
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White
      )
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
      shape = RoundedCornerShape(24.dp),
      color = SurfacePure,
      shadowElevation = 8.dp,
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
          text = "Configure Profit Margin",
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )

        Text(
          text = "Set your average profit margin percentage so daily profit gained is calculated automatically from real order income.",
          fontSize = 12.5.sp,
          color = TextSubdued,
          lineHeight = 18.sp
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
                  fontWeight = FontWeight.Bold,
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
          label = { Text("Profit Margin (%)") },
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
          text = "Example: TZS 10,000 order income = ${AdminHomeAnalytics.formatTzs((10_000.0 * previewMargin / 100.0).roundToInt().toLong())} profit",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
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
                validationError = "Enter a percentage between 1% and 95%."
              } else {
                onSave(parsed)
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = AdminProfitEmerald),
            modifier = Modifier.testTag("admin_profit_margin_save_button")
          ) {
            Text("Save Margin", fontWeight = FontWeight.Bold, color = Color.White)
          }
        }
      }
    }
  }
}
