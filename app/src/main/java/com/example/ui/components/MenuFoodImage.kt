package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_DECODED_DATA_URI_PX = 640

private fun buildDataUriCacheKey(dataUri: String): String {
  return "${dataUri.length}:${dataUri.hashCode()}:${dataUri.take(48)}:${dataUri.takeLast(24)}"
}

private object DataUriBitmapCache {
  private val cache = LruCache<String, ImageBitmap>(32)

  fun get(dataUri: String): ImageBitmap? = cache.get(buildDataUriCacheKey(dataUri))

  fun put(dataUri: String, bitmap: ImageBitmap) {
    cache.put(buildDataUriCacheKey(dataUri), bitmap)
  }
}

object MenuImagePrefetcher {
  private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun prefetch(context: Context, urls: Collection<String?>) {
    val cleanUrls = urls.asSequence()
      .mapNotNull { it?.trim()?.takeIf(String::isNotBlank) }
      .distinct()
      .toList()
    if (cleanUrls.isEmpty()) return

    val appContext = context.applicationContext
    prefetchScope.launch {
      val imageLoader = try {
        appContext.imageLoader
      } catch (_: Throwable) {
        null
      }

      for (url in cleanUrls) {
        if (url.startsWith("data:image/", ignoreCase = true)) {
          if (DataUriBitmapCache.get(url) == null) {
            decodeDataUriToBitmap(url)?.let { decoded ->
              DataUriBitmapCache.put(url, decoded)
            }
          }
        } else if (imageLoader != null &&
          (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true))
        ) {
          try {
            val request = ImageRequest.Builder(appContext)
              .data(url)
              .precision(Precision.INEXACT)
              .memoryCachePolicy(CachePolicy.ENABLED)
              .diskCachePolicy(CachePolicy.ENABLED)
              .build()
            imageLoader.enqueue(request)
          } catch (_: Throwable) {
          }
        }
      }
    }
  }
}

/**
 * Renders a menu or cart product image from:
 * 1) Inline compressed data URI (`data:image/jpeg;base64,...`) decoded asynchronously off the UI thread & LRU-cached
 * 2) Remote HTTPS / local content URI via Coil AsyncImage (with crossfade, memory/disk cache, and drawable fallback)
 * 3) Built-in drawable resource ID
 */
@Composable
fun MenuFoodImage(
  @DrawableRes imageRes: Int,
  imageUrl: String?,
  contentDescription: String,
  modifier: Modifier = Modifier,
  contentScale: ContentScale = ContentScale.Crop
) {
  val context = LocalContext.current
  val trimmedUrl = remember(imageUrl) { imageUrl?.trim().orEmpty() }
  if (trimmedUrl.isBlank()) {
    Image(
      painter = painterResource(id = imageRes),
      contentDescription = contentDescription,
      contentScale = contentScale,
      modifier = modifier
    )
    return
  }

  if (trimmedUrl.startsWith("data:image/", ignoreCase = true)) {
    val cachedBitmap = remember(trimmedUrl) { DataUriBitmapCache.get(trimmedUrl) }
    val decodedBitmap by produceState(initialValue = cachedBitmap, key1 = trimmedUrl) {
      if (value == null) {
        val decoded = withContext(Dispatchers.Default) {
          decodeDataUriToBitmap(trimmedUrl)
        }
        if (decoded != null) {
          DataUriBitmapCache.put(trimmedUrl, decoded)
          value = decoded
        }
      }
    }
    if (decodedBitmap != null) {
      Image(
        bitmap = decodedBitmap!!,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
      )
    } else {
      Image(
        painter = painterResource(id = imageRes),
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
      )
    }
    return
  }

  val imageRequest = remember(trimmedUrl, context) {
    ImageRequest.Builder(context)
      .data(trimmedUrl)
      .crossfade(150)
      .precision(Precision.INEXACT)
      .memoryCachePolicy(CachePolicy.ENABLED)
      .diskCachePolicy(CachePolicy.ENABLED)
      .build()
  }

  AsyncImage(
    model = imageRequest,
    contentDescription = contentDescription,
    contentScale = contentScale,
    placeholder = painterResource(id = imageRes),
    error = painterResource(id = imageRes),
    modifier = modifier
  )
}

fun isDeliveryBannerLottie(
  bannerId: String,
  fallbackImageCode: String,
  imageUrl: String?,
  @DrawableRes imageRes: Int? = null,
  mediaType: String = "AUTO"
): Boolean {
  val normalizedType = mediaType.uppercase().trim()
  if (normalizedType == "LOTTIE_DELIVERY") return true
  if (normalizedType == "LOTTIE_CUSTOM" || normalizedType == "IMAGE" || normalizedType == "NONE") return false
  if (!imageUrl.isNullOrBlank()) return false
  return bannerId.equals("banner_delivery", ignoreCase = true) ||
    fallbackImageCode.equals("delivery", ignoreCase = true) ||
    imageRes == com.example.R.drawable.banner_delivery
}

@Composable
fun DeliveryBannerLottie(
  contentDescriptionText: String,
  modifier: Modifier = Modifier,
  isPlaying: Boolean = true,
  contentScale: ContentScale = ContentScale.Fit,
  testTag: String? = null
) {
  BannerLottieAnimation(
    lottieJson = null,
    useDeliveryBuiltIn = true,
    contentDescriptionText = contentDescriptionText,
    modifier = modifier,
    isPlaying = isPlaying,
    contentScale = contentScale,
    testTag = testTag
  )
}

@Composable
fun BannerLottieAnimation(
  lottieJson: String?,
  useDeliveryBuiltIn: Boolean,
  contentDescriptionText: String,
  modifier: Modifier = Modifier,
  isPlaying: Boolean = true,
  contentScale: ContentScale = ContentScale.Fit,
  testTag: String? = null
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
  val cleanJson = remember(lottieJson) { lottieJson?.trim()?.takeIf { it.isNotBlank() } }
  val compositionResult = if (!useDeliveryBuiltIn && cleanJson != null) {
    rememberLottieComposition(
      spec = LottieCompositionSpec.JsonString(cleanJson),
      cacheKey = "banner_lottie_${cleanJson.hashCode()}_${cleanJson.length}"
    )
  } else {
    rememberLottieComposition(
      LottieCompositionSpec.RawRes(com.example.R.raw.banner_delivery_man)
    )
  }
  val composition = compositionResult.value
  val animatedProgress by animateLottieCompositionAsState(
    composition = composition,
    iterations = LottieConstants.IterateForever,
    isPlaying = isPlaying && !reduceMotion
  )
  val displayProgress = if (reduceMotion) 0.45f else animatedProgress

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .semantics { contentDescription = contentDescriptionText }
      .let { base -> if (testTag != null) base.testTag(testTag) else base }
  ) {
    if (composition != null) {
      LottieAnimation(
        composition = composition,
        progress = { displayProgress },
        contentScale = contentScale,
        modifier = Modifier.fillMaxSize()
      )
    }
  }
}

private fun decodeDataUriToBitmap(dataUri: String): ImageBitmap? {
  return try {
    val commaIndex = dataUri.indexOf(',')
    if (commaIndex <= 0 || commaIndex >= dataUri.length - 1) return null
    val base64Part = dataUri.substring(commaIndex + 1)
    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
    val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)

    var sampleSize = 1
    val largest = max(boundsOptions.outWidth, boundsOptions.outHeight)
    if (largest > MAX_DECODED_DATA_URI_PX) {
      while (largest / (sampleSize * 2) >= MAX_DECODED_DATA_URI_PX) {
        sampleSize *= 2
      }
    }

    val decodeOptions = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.RGB_565
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)?.asImageBitmap()
  } catch (_: Throwable) {
    null
  }
}

object MenuImageProcessor {
  private const val MAX_DIMENSION_PX = 420
  private const val MAX_BYTES = 120_000

  suspend fun compressUriToJpegBytes(context: Context, uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
    try {
      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOptions)
      }

      val srcWidth = boundsOptions.outWidth
      val srcHeight = boundsOptions.outHeight
      if (srcWidth <= 0 || srcHeight <= 0) return@withContext null

      var sampleSize = 1
      val largest = max(srcWidth, srcHeight)
      while (largest / sampleSize > MAX_DIMENSION_PX * 2) {
        sampleSize *= 2
      }

      val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val sampled = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOptions)
      } ?: return@withContext null

      val maxSide = max(sampled.width, sampled.height)
      val scaled = if (maxSide > MAX_DIMENSION_PX) {
        val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
        val targetW = (sampled.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (sampled.height * ratio).roundToInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(sampled, targetW, targetH, true).also {
          if (it !== sampled) sampled.recycle()
        }
      } else {
        sampled
      }

      val baos = ByteArrayOutputStream()
      var quality = 78
      scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
      while (baos.size() > MAX_BYTES && quality > 45) {
        baos.reset()
        quality -= 12
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
      }
      scaled.recycle()
      baos.toByteArray()
    } catch (_: Throwable) {
      null
    }
  }

  fun toDataUri(bytes: ByteArray): String {
    return "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
  }
}
