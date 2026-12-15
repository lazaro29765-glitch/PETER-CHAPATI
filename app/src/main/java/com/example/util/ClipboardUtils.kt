package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/**
 * Centralized clipboard copy helper replacing duplicated ClipboardManager boilerplate across screens.
 */
object ClipboardUtils {
  fun copyText(context: Context, label: String, text: String): Boolean {
    val clean = text.trim()
    if (clean.isEmpty()) return false
    return try {
      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return false
      clipboard.setPrimaryClip(ClipData.newPlainText(label, clean))
      true
    } catch (_: Exception) {
      false
    }
  }
}
