package com.example.ui.admin

import com.example.model.ActiveOrder
import com.example.model.PastOrder
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

enum class FinanceChartRange(val days: Int, val label: String) {
  SEVEN_DAYS(7, "7D"),
  FOURTEEN_DAYS(14, "14D"),
  THIRTY_DAYS(30, "30D")
}

data class DailyFinancePoint(
  val dateKey: String,
  val dayShortLabel: String,
  val fullDateLabel: String,
  val incomeTzs: Long,
  val profitTzs: Long,
  val costTzs: Long,
  val orderCount: Int,
  val isToday: Boolean
)

data class AdminFinanceSummary(
  val range: FinanceChartRange,
  val profitMarginPercent: Int,
  val todayIncomeTzs: Long,
  val todayProfitTzs: Long,
  val todayOrderCount: Int,
  val periodIncomeTzs: Long,
  val periodProfitTzs: Long,
  val periodOrderCount: Int,
  val pendingReviewCount: Int,
  val incomeDeltaVsYesterdayPercent: Int?,
  val dailyPoints: List<DailyFinancePoint>
)

private data class RevenueEvent(
  val orderNumber: String,
  val amountTzs: Long,
  val timestampMillis: Long
)

object AdminHomeAnalytics {
  private val verifiedActiveStatuses = setOf(
    "PAYMENT_VERIFIED",
    "ACCEPTED",
    "PREPARING",
    "READY",
    "OUT_FOR_DELIVERY",
    "COMPLETED"
  )

  fun buildSummary(
    activeOrders: List<ActiveOrder>,
    pastOrders: List<PastOrder>,
    range: FinanceChartRange,
    profitMarginPercent: Int,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault()
  ): AdminFinanceSummary {
    val safeMargin = profitMarginPercent.coerceIn(1, 95)
    val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
      this.timeZone = timeZone
    }
    val weekdayFormat = SimpleDateFormat("EEE", Locale.US).apply {
      this.timeZone = timeZone
    }
    val dayNumFormat = SimpleDateFormat("d", Locale.US).apply {
      this.timeZone = timeZone
    }
    val fullDateFormat = SimpleDateFormat("EEE, MMM d", Locale.US).apply {
      this.timeZone = timeZone
    }

    // Deduplicate across active + past orders by orderNumber, keeping only confirmed/verified/completed revenue
    val revenueByOrder = LinkedHashMap<String, RevenueEvent>()

    for (past in pastOrders) {
      val amount = past.resolvedTotalAmountTzs.toLong()
      if (amount <= 0L) continue
      val key = past.orderNumber.ifBlank { past.id }
      revenueByOrder[key] = RevenueEvent(
        orderNumber = key,
        amountTzs = amount,
        timestampMillis = past.dateCompletedMillis
      )
    }

    for (active in activeOrders) {
      if (active.status in setOf("REJECTED", "CANCELLED", "PENDING_PAYMENT")) continue
      if (active.paymentStatus == "REJECTED") continue
      val isRealized = active.paymentStatus == "VERIFIED" || active.status in verifiedActiveStatuses
      if (!isRealized) continue

      val amount = active.totalSpent.toLong()
      if (amount <= 0L) continue
      val key = active.orderNumber.ifBlank { active.orderId }
      if (!revenueByOrder.containsKey(key)) {
        val ts = active.createdAtMillis ?: active.readyTimestamp ?: nowMillis
        revenueByOrder[key] = RevenueEvent(
          orderNumber = key,
          amountTzs = amount,
          timestampMillis = ts
        )
      }
    }

    val incomeByDay = mutableMapOf<String, Long>()
    val countByDay = mutableMapOf<String, Int>()
    for (event in revenueByOrder.values) {
      val dateKey = dayKeyFormat.format(Date(event.timestampMillis))
      incomeByDay[dateKey] = (incomeByDay[dateKey] ?: 0L) + event.amountTzs
      countByDay[dateKey] = (countByDay[dateKey] ?: 0) + 1
    }

    val baseCalendar = Calendar.getInstance(timeZone).apply {
      timeInMillis = nowMillis
      set(Calendar.HOUR_OF_DAY, 12)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val todayKey = dayKeyFormat.format(baseCalendar.time)

    val points = ArrayList<DailyFinancePoint>(range.days)
    for (offset in (range.days - 1) downTo 0) {
      val dayCal = (baseCalendar.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, -offset)
      }
      val date = dayCal.time
      val dateKey = dayKeyFormat.format(date)
      val dayIncome = incomeByDay[dateKey] ?: 0L
      val dayOrders = countByDay[dateKey] ?: 0
      val dayProfit = ((dayIncome * safeMargin) / 100.0).roundToLong()
      val dayCost = (dayIncome - dayProfit).coerceAtLeast(0L)
      val isToday = dateKey == todayKey
      val shortLabel = when {
        isToday -> "Today"
        range == FinanceChartRange.SEVEN_DAYS -> weekdayFormat.format(date)
        else -> dayNumFormat.format(date)
      }
      val fullLabel = if (isToday) "Today (${fullDateFormat.format(date)})" else fullDateFormat.format(date)

      points.add(
        DailyFinancePoint(
          dateKey = dateKey,
          dayShortLabel = shortLabel,
          fullDateLabel = fullLabel,
          incomeTzs = dayIncome,
          profitTzs = dayProfit,
          costTzs = dayCost,
          orderCount = dayOrders,
          isToday = isToday
        )
      )
    }

    val todayPoint = points.lastOrNull()
    val yesterdayPoint = if (points.size >= 2) points[points.size - 2] else null
    val incomeDeltaPercent = if (yesterdayPoint != null && yesterdayPoint.incomeTzs > 0L && todayPoint != null) {
      (((todayPoint.incomeTzs - yesterdayPoint.incomeTzs).toDouble() / yesterdayPoint.incomeTzs.toDouble()) * 100.0).toInt()
    } else {
      null
    }

    val pendingReviewCount = activeOrders.count {
      it.status !in setOf("READY", "OUT_FOR_DELIVERY", "COMPLETED", "REJECTED", "CANCELLED")
    }

    return AdminFinanceSummary(
      range = range,
      profitMarginPercent = safeMargin,
      todayIncomeTzs = todayPoint?.incomeTzs ?: 0L,
      todayProfitTzs = todayPoint?.profitTzs ?: 0L,
      todayOrderCount = todayPoint?.orderCount ?: 0,
      periodIncomeTzs = points.sumOf { it.incomeTzs },
      periodProfitTzs = points.sumOf { it.profitTzs },
      periodOrderCount = points.sumOf { it.orderCount },
      pendingReviewCount = pendingReviewCount,
      incomeDeltaVsYesterdayPercent = incomeDeltaPercent,
      dailyPoints = points
    )
  }

  fun formatTzs(amount: Long): String {
    return "TZS ${NumberFormat.getNumberInstance(Locale.US).format(amount)}"
  }

  fun formatCompactTzs(amount: Long): String {
    return when {
      amount >= 1_000_000L -> {
        val m = amount / 1_000_000.0
        String.format(Locale.US, "%.1fM", m).removeSuffix(".0")
      }
      amount >= 1_000L -> {
        val k = amount / 1_000.0
        if (k >= 10.0) "${k.toLong()}k" else String.format(Locale.US, "%.1fk", k).removeSuffix(".0")
      }
      else -> amount.toString()
    }
  }
}
