package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Thread-safe cached number, currency, and date formatters to avoid repeated allocations
 * inside Compose items, Canvas labels, analytics calculations, and lists.
 */
object FormatUtils {
  private val usNumberFormat = object : ThreadLocal<NumberFormat>() {
    override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(Locale.US)
  }

  private val isoDateFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat =
      SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
  }

  private val shortDateFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMM yyyy", Locale.US)
  }

  private val longDateFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMMM yyyy", Locale.US)
  }

  private val timeAmPmShortFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("h:mm a", Locale.US)
  }

  private val timeAmPmPaddedFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
  }

  private val dateOrderedFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.US)
  }

  private val receiptDateFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE, d MMM yyyy • hh:mm a", Locale.US)
  }

  private val weekdayShortFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE", Locale.US)
  }

  private val dayOfMonthFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d", Locale.US)
  }

  private val fullShortDateFormat = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("EEE, MMM d", Locale.US)
  }

  fun formatNumber(value: Int): String {
    return (usNumberFormat.get() ?: NumberFormat.getNumberInstance(Locale.US)).format(value)
  }

  fun formatNumber(value: Long): String {
    return (usNumberFormat.get() ?: NumberFormat.getNumberInstance(Locale.US)).format(value)
  }

  fun formatTzs(value: Int): String = "TZS ${formatNumber(value)}"

  fun formatTzs(value: Long): String = "TZS ${formatNumber(value)}"

  fun formatIsoDate(date: Date, timeZone: TimeZone = TimeZone.getDefault()): String {
    val fmt = isoDateFormat.get() ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    fmt.timeZone = timeZone
    return fmt.format(date)
  }

  fun parseIsoDate(dateStr: String): Date? {
    val fmt = isoDateFormat.get() ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    fmt.timeZone = TimeZone.getDefault()
    return runCatching { fmt.parse(dateStr) }.getOrNull()
  }

  fun formatShortDate(millis: Long): String {
    val fmt = shortDateFormat.get() ?: SimpleDateFormat("d MMM yyyy", Locale.US)
    return fmt.format(Date(millis))
  }

  fun formatLongDate(millis: Long): String {
    val fmt = longDateFormat.get() ?: SimpleDateFormat("d MMMM yyyy", Locale.US)
    return fmt.format(Date(millis))
  }

  fun formatTimeShortAmPm(millis: Long): String {
    val fmt = timeAmPmShortFormat.get() ?: SimpleDateFormat("h:mm a", Locale.US)
    return fmt.format(Date(millis))
  }

  fun formatTimePaddedAmPm(date: Date = Date()): String {
    val fmt = timeAmPmPaddedFormat.get() ?: SimpleDateFormat("hh:mm a", Locale.getDefault())
    return fmt.format(date)
  }

  fun formatDateOrdered(date: Date): String {
    val fmt = dateOrderedFormat.get() ?: SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.US)
    return fmt.format(date)
  }

  fun formatReceiptDateTime(millis: Long): String {
    val fmt = receiptDateFormat.get() ?: SimpleDateFormat("EEE, d MMM yyyy • hh:mm a", Locale.US)
    return fmt.format(Date(millis))
  }

  fun formatWeekdayShort(date: Date, timeZone: TimeZone): String {
    val fmt = weekdayShortFormat.get() ?: SimpleDateFormat("EEE", Locale.US)
    fmt.timeZone = timeZone
    return fmt.format(date)
  }

  fun formatDayOfMonth(date: Date, timeZone: TimeZone): String {
    val fmt = dayOfMonthFormat.get() ?: SimpleDateFormat("d", Locale.US)
    fmt.timeZone = timeZone
    return fmt.format(date)
  }

  fun formatFullShortDate(date: Date, timeZone: TimeZone): String {
    val fmt = fullShortDateFormat.get() ?: SimpleDateFormat("EEE, MMM d", Locale.US)
    fmt.timeZone = timeZone
    return fmt.format(date)
  }
}
