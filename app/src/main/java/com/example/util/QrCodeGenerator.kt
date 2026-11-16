package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.security.SecureRandom

object QrCodeGenerator {
  private val secureRandom = SecureRandom()
  private val TOKEN_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-"
  private const val DEFAULT_TOKEN_LENGTH = 44

  /**
   * Generates a high-entropy (264-bit) cryptographically random, opaque URL-safe token.
   * Contains zero customer PII, order numbers, database paths, or credentials.
   */
  fun generateOpaqueToken(length: Int = DEFAULT_TOKEN_LENGTH): String {
    require(length >= 32) { "Token length must be at least 32 characters." }
    val bytes = ByteArray(length)
    secureRandom.nextBytes(bytes)
    val sb = StringBuilder(length)
    for (b in bytes) {
      val idx = (b.toInt() and 0xFF) % TOKEN_ALPHABET.length
      sb.append(TOKEN_ALPHABET[idx])
    }
    return sb.toString()
  }

  /**
   * Encodes an opaque token into a crisp scannable QR code Android Bitmap.
   */
  fun generateQrBitmap(content: String, sizePx: Int = 640): Bitmap? {
    if (content.isBlank() || sizePx <= 0) return null
    return try {
      val hints = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to 2,
        EncodeHintType.CHARACTER_SET to "UTF-8"
      )
      val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
      val width = bitMatrix.width
      val height = bitMatrix.height
      val pixels = IntArray(width * height)
      for (y in 0 until height) {
        val offset = y * width
        for (x in 0 until width) {
          pixels[offset + x] = if (bitMatrix[x, y]) Color.BLACK else Color.WHITE
        }
      }
      Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
      }
    } catch (_: Exception) {
      null
    }
  }

  fun generateQrImageBitmap(content: String, sizePx: Int = 640): ImageBitmap? {
    return generateQrBitmap(content, sizePx)?.asImageBitmap()
  }
}
