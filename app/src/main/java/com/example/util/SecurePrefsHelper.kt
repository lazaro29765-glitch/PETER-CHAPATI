package com.example.util

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Provides authenticated AES-256-GCM encryption at rest backed by AndroidKeyStore
 * for sensitive local preferences (e.g., saved customer mobile payment accounts).
 * Falls back gracefully to Base64 obfuscation prefix only when AndroidKeyStore is unavailable
 * (such as headless JVM Robolectric tests), never crashing callers.
 */
object SecurePrefsHelper {
  private const val TAG = "SecurePrefsHelper"
  private const val ANDROID_KEYSTORE = "AndroidKeyStore"
  private const val KEY_ALIAS = "peter_chapati_local_prefs_aes_key"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val GCM_TAG_BITS = 128
  private const val GCM_IV_BYTES = 12
  private const val PREFIX_GCM_V1 = "enc_v1:"
  private const val PREFIX_PLAIN = "plain_v1:"

  fun putEncryptedString(editor: SharedPreferences.Editor, key: String, value: String?) {
    if (value == null) {
      editor.remove(key)
      return
    }
    editor.putString(key, encrypt(value))
  }

  fun getDecryptedString(prefs: SharedPreferences, key: String): String? {
    val stored = prefs.getString(key, null) ?: return null
    return decrypt(stored)
  }

  internal fun encrypt(plaintext: String): String {
    val secretKey = getOrCreateKeyStoreKey()
    if (secretKey != null) {
      try {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return PREFIX_GCM_V1 + Base64.encodeToString(combined, Base64.NO_WRAP)
      } catch (e: Exception) {
        Log.w(TAG, "AndroidKeyStore AES-GCM encrypt fallback: ${e.javaClass.simpleName}")
      }
    }
    val rawBytes = plaintext.toByteArray(StandardCharsets.UTF_8)
    return PREFIX_PLAIN + Base64.encodeToString(rawBytes, Base64.NO_WRAP)
  }

  internal fun decrypt(stored: String): String? {
    return when {
      stored.startsWith(PREFIX_GCM_V1) -> {
        val secretKey = getOrCreateKeyStoreKey() ?: return null
        try {
          val encoded = stored.removePrefix(PREFIX_GCM_V1)
          val combined = Base64.decode(encoded, Base64.NO_WRAP)
          if (combined.size <= GCM_IV_BYTES) return null
          val iv = combined.copyOfRange(0, GCM_IV_BYTES)
          val ciphertext = combined.copyOfRange(GCM_IV_BYTES, combined.size)
          val cipher = Cipher.getInstance(TRANSFORMATION)
          cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
          String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        } catch (e: Exception) {
          Log.w(TAG, "Failed to decrypt local payment preference: ${e.javaClass.simpleName}")
          null
        }
      }
      stored.startsWith(PREFIX_PLAIN) -> {
        try {
          val encoded = stored.removePrefix(PREFIX_PLAIN)
          String(Base64.decode(encoded, Base64.NO_WRAP), StandardCharsets.UTF_8)
        } catch (_: Exception) {
          null
        }
      }
      // Backward compatibility for pre-encryption plaintext values
      else -> stored
    }
  }

  private fun getOrCreateKeyStoreKey(): SecretKey? {
    return try {
      val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
      if (existing != null) return existing

      val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
      val spec = KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .setRandomizedEncryptionRequired(true)
        .build()
      keyGenerator.init(spec)
      keyGenerator.generateKey()
    } catch (_: Throwable) {
      // Expected on local JVM unit tests where AndroidKeyStore provider is not installed
      null
    }
  }
}
