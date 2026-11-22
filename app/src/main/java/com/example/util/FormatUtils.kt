package com.example.util

import java.text.NumberFormat
import java.util.Locale

/**
 * Thread-safe cached number and currency formatters to avoid repeated NumberFormat allocations
 * inside Compose items, Canvas labels, and lists.
 */
object FormatUtils {
  private val usNumberFormat = object : ThreadLocal<NumberFormat>() {
    override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(Locale.US)
  }

  fun formatNumber(value: Int): String {
    return (usNumberFormat.get() ?: NumberFormat.getNumberInstance(Locale.US)).format(value)
  }

  fun formatNumber(value: Long): String {
    return (usNumberFormat.get() ?: NumberFormat.getNumberInstance(Locale.US)).format(value)
  }

  fun formatTzs(value: Int): String = "TZS ${formatNumber(value)}"

  fun formatTzs(value: Long): String = "TZS ${formatNumber(value)}"
}
