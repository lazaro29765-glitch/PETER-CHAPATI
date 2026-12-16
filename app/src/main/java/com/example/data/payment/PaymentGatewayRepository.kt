package com.example.data.payment

import com.example.BuildConfig
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.awaitResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * HTTP client communicating exclusively with the trusted Cloudflare Worker payment backend.
 * Never handles AzamPay API credentials or Firebase Service Account keys on the Android client.
 */
object PaymentGatewayRepository {
  private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .build()
  }

  fun configuredBaseUrl(overrideUrl: String? = null): String {
    val raw = (overrideUrl ?: BuildConfig.PAYMENT_API_BASE_URL).trim().trimEnd('/')
    return if (
      raw.startsWith("https://", ignoreCase = true) ||
      raw.startsWith("http://127.0.0.1", ignoreCase = true) ||
      raw.startsWith("http://10.0.2.2", ignoreCase = true) ||
      raw.startsWith("http://localhost", ignoreCase = true)
    ) {
      raw
    } else {
      ""
    }
  }

  fun isConfigured(overrideUrl: String? = null): Boolean = configuredBaseUrl(overrideUrl).isNotEmpty()

  suspend fun initiatePayment(
    requestData: PaymentInitiationRequest,
    overrideBaseUrl: String? = null
  ): PaymentInitiationResult = withContext(Dispatchers.IO) {
    val baseUrl = configuredBaseUrl(overrideBaseUrl)
    if (baseUrl.isEmpty()) {
      return@withContext PaymentInitiationResult.NotConfigured(
        "Direct mobile money push gateway URL is not configured yet."
      )
    }

    val user = runCatching { FirebaseClient.getAuth().currentUser }.getOrNull()
      ?: return@withContext PaymentInitiationResult.Failure("Please sign in to place your order.")

    val idToken = try {
      user.getIdToken(false).awaitResult().token.orEmpty()
    } catch (ce: CancellationException) {
      throw ce
    } catch (_: Throwable) {
      return@withContext PaymentInitiationResult.Failure("Unable to verify your session. Please sign in again.")
    }

    if (idToken.isBlank()) {
      return@withContext PaymentInitiationResult.Failure("Unable to verify your session. Please sign in again.")
    }

    val itemsArray = JSONArray().apply {
      requestData.items.forEach { item ->
        put(
          JSONObject().apply {
            put("id", item.id)
            put("menuItemCode", item.menuItemCode)
            put("quantity", item.quantity)
            item.selectedOption?.takeIf { it.isNotBlank() }?.let { put("selectedOption", it) }
          }
        )
      }
    }

    val payloadJson = JSONObject().apply {
      put("provider", requestData.provider)
      put("phone", requestData.phone)
      put("senderName", requestData.senderName)
      put("fulfillmentType", requestData.fulfillmentType)
      requestData.reservationDate?.takeIf { it.isNotBlank() }?.let { put("reservationDate", it) }
      requestData.reservationTime?.takeIf { it.isNotBlank() }?.let { put("reservationTime", it) }
      requestData.specialInstructions?.takeIf { it.isNotBlank() }?.let { put("specialInstructions", it) }
      put("items", itemsArray)
    }

    val httpRequest = Request.Builder()
      .url("$baseUrl/payments/azampay/initiate")
      .header("Authorization", "Bearer $idToken")
      .header("Idempotency-Key", requestData.idempotencyKey)
      .post(payloadJson.toString().toRequestBody(JSON_MEDIA))
      .build()

    try {
      httpClient.newCall(httpRequest).execute().use { response ->
        val rawBody = response.body?.string().orEmpty()
        val parsed = runCatching { JSONObject(rawBody) }.getOrNull()

        if (!response.isSuccessful) {
          val errorCode = parsed?.optString("error").orEmpty()
          val serverMessage = parsed?.optString("message").orEmpty()
          if (response.code == 501 || errorCode == "AZAMPAY_DOCS_REQUIRED") {
            return@withContext PaymentInitiationResult.NotConfigured(
              serverMessage.ifBlank {
                "Direct mobile money push is awaiting gateway activation."
              }
            )
          }
          return@withContext PaymentInitiationResult.Failure(
            message = serverMessage.ifBlank {
              "Could not send payment prompt (HTTP ${response.code}). Please try again."
            }
          )
        }

        if (parsed == null || !parsed.optBoolean("ok", false)) {
          return@withContext PaymentInitiationResult.Failure(
            parsed?.optString("message").orEmpty().ifBlank {
              "Unexpected response from payment server."
            }
          )
        }

        PaymentInitiationResult.PendingConfirmation(
          orderId = parsed.optString("orderId"),
          orderNumber = parsed.optString("orderNumber"),
          transactionId = parsed.optString("transactionId"),
          amountTzs = parsed.optInt("amountTzs", 0),
          expiresAtMillis = parsed.optLong("expiresAtMillis", 0L),
          gatewayReference = parsed.optString("gatewayReference").takeIf { it.isNotBlank() }
        )
      }
    } catch (ce: CancellationException) {
      throw ce
    } catch (_: IOException) {
      PaymentInitiationResult.Failure(
        message = "Network error while contacting payment service. Please check your connection and try again.",
        isNetworkError = true
      )
    } catch (_: Throwable) {
      PaymentInitiationResult.Failure(
        message = "Payment initiation failed unexpectedly. Please try again."
      )
    }
  }

  suspend fun checkPaymentStatus(
    transactionId: String,
    orderId: String,
    overrideBaseUrl: String? = null
  ): Result<PaymentStatusSnapshot> = withContext(Dispatchers.IO) {
    val baseUrl = configuredBaseUrl(overrideBaseUrl)
    if (baseUrl.isEmpty()) {
      return@withContext Result.failure(IllegalStateException("Payment gateway URL not configured"))
    }
    val user = runCatching { FirebaseClient.getAuth().currentUser }.getOrNull()
      ?: return@withContext Result.failure(IllegalStateException("User not signed in"))

    try {
      val idToken = user.getIdToken(false).awaitResult().token.orEmpty()
      if (idToken.isBlank()) {
        return@withContext Result.failure(IllegalStateException("Missing auth token"))
      }

      val request = Request.Builder()
        .url("$baseUrl/payments/azampay/status?transactionId=$transactionId&orderId=$orderId")
        .header("Authorization", "Bearer $idToken")
        .get()
        .build()

      httpClient.newCall(request).execute().use { response ->
        val rawBody = response.body?.string().orEmpty()
        val parsed = runCatching { JSONObject(rawBody) }.getOrNull()
        if (!response.isSuccessful || parsed == null || !parsed.optBoolean("ok", false)) {
          val msg = parsed?.optString("message").orEmpty().ifBlank { "Unable to check payment status." }
          return@withContext Result.failure(IllegalStateException(msg))
        }
        Result.success(
          PaymentStatusSnapshot(
            orderId = parsed.optString("orderId", orderId),
            orderNumber = parsed.optString("orderNumber"),
            transactionId = parsed.optString("transactionId", transactionId),
            paymentStatus = parsed.optString("paymentStatus", "PROCESSING"),
            amountTzs = parsed.optInt("amountTzs", 0),
            expiresAtMillis = parsed.optLong("expiresAtMillis", 0L),
            failureReason = parsed.optString("failureReason").takeIf { it.isNotBlank() && it != "null" }
          )
        )
      }
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: Throwable) {
      Result.failure(e)
    }
  }
}
