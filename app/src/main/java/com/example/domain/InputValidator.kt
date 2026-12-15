package com.example.domain

/**
 * Pure input validation and sanitization rules shared across Auth, Checkout, Settings,
 * Admin Management, and Firestore Repositories.
 */
object InputValidator {
  private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
  private val VALID_FIRESTORE_ID_REGEX = Regex("^[a-zA-Z0-9_.-]+$")
  private val CONTROL_CHAR_REGEX = Regex("[\\p{Cntrl}&&[^\n\t]]")

  fun isValidEmail(email: String?): Boolean {
    val clean = email?.trim().orEmpty()
    return clean.length in 3..200 && EMAIL_REGEX.matches(clean)
  }

  fun normalizeEmail(email: String?): String = email?.trim()?.lowercase().orEmpty()

  fun isValidDocumentId(id: String?): Boolean {
    val clean = id?.trim().orEmpty()
    return clean.length in 1..128 && VALID_FIRESTORE_ID_REGEX.matches(clean)
  }

  /**
   * Validates password strength: minimum 8 characters, at least one letter and one digit.
   * Returns null if valid, or a clear validation message otherwise.
   */
  fun validatePasswordStrength(password: String): String? {
    if (password.length < 8) {
      return "Password must be at least 8 characters long."
    }
    if (!password.any { it.isLetter() } || !password.any { it.isDigit() }) {
      return "Password must include both letters and numbers."
    }
    return null
  }

  fun sanitizeSingleLine(raw: String?, maxLength: Int): String {
    if (raw.isNullOrBlank()) return ""
    return CONTROL_CHAR_REGEX.replace(raw, " ")
      .replace('\n', ' ')
      .replace('\r', ' ')
      .trim()
      .take(maxLength)
  }

  fun sanitizeMultiLine(raw: String?, maxLength: Int): String {
    if (raw.isNullOrBlank()) return ""
    return CONTROL_CHAR_REGEX.replace(raw, "")
      .trim()
      .take(maxLength)
  }

  fun sanitizePhone(raw: String?, maxLength: Int = 40): String {
    val cleaned = sanitizeSingleLine(raw, maxLength)
    return cleaned.filter { it.isDigit() || it in charArrayOf('+', ' ', '-', '(', ')') }
      .trim()
      .take(maxLength)
  }

  fun isValidPhoneDigits(raw: String?): Boolean {
    val digits = raw.orEmpty().count { it.isDigit() }
    return digits in 7..15
  }
}
