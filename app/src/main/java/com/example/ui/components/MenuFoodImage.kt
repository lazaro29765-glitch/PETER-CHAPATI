package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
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
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_DECODED_DATA_URI_PX = 640

internal val MenuRenderedImageSourceKey = SemanticsPropertyKey<String>("MenuRenderedImageSource")
private var SemanticsPropertyReceiver.menuRenderedImageSource by MenuRenderedImageSourceKey

internal fun buildDataUriCacheKey(dataUri: String): String {
  val digest = MessageDigest.getInstance("SHA-256")
    .digest(dataUri.toByteArray(Charsets.UTF_8))
    .joinToString("") { byte -> "%02x".format(byte) }
  return "${dataUri.length}:$digest"
}

internal object DataUriBitmapCache {
  private val cache = LruCache<String, ImageBitmap>(32)

  fun get(dataUri: String): ImageBitmap? = cache.get(buildDataUriCacheKey(dataUri))

  fun put(dataUri: String, bitmap: ImageBitmap) {
    cache.put(buildDataUriCacheKey(dataUri), bitmap)
  }

  fun clearForTest() {
    cache.evictAll()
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
      modifier = modifier.semantics { menuRenderedImageSource = "res:$imageRes" }
    )
    return
  }

  if (trimmedUrl.startsWith("data:image/", ignoreCase = true)) {
    key(trimmedUrl) {
      val cachedBitmap = remember(trimmedUrl) { DataUriBitmapCache.get(trimmedUrl) }
      val decodedBitmap by produceState(initialValue = cachedBitmap, key1 = trimmedUrl) {
        value = cachedBitmap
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
        val bitmapSourceTag = remember(trimmedUrl) { "bitmap:${buildDataUriCacheKey(trimmedUrl)}" }
        Image(
          bitmap = decodedBitmap!!,
          contentDescription = contentDescription,
          contentScale = contentScale,
          modifier = modifier.semantics { menuRenderedImageSource = bitmapSourceTag }
        )
      } else {
        Image(
          painter = painterResource(id = imageRes),
          contentDescription = contentDescription,
          contentScale = contentScale,
          modifier = modifier.semantics { menuRenderedImageSource = "res:$imageRes" }
        )
      }
    }
    return
  }

  key(trimmedUrl) {
    val imageRequest = remember(trimmedUrl, context) {
      ImageRequest.Builder(context)
        .data(trimmedUrl)
        .crossfade(150)
        .precision(Precision.INEXACT)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .build()
    }

    val useWhiteBacking = trimmedUrl.startsWith("content://", ignoreCase = true) ||
      trimmedUrl.contains(".png", ignoreCase = true)

    AsyncImage(
      model = imageRequest,
      contentDescription = contentDescription,
      contentScale = contentScale,
      placeholder = painterResource(id = imageRes),
      error = painterResource(id = imageRes),
      modifier = (if (useWhiteBacking) modifier.background(Color.White) else modifier)
        .semantics { menuRenderedImageSource = "remote:$trimmedUrl" }
    )
  }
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

internal fun decodeDataUriToBitmap(dataUri: String): ImageBitmap? {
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

    val mayHaveAlpha = dataUri.startsWith("data:image/png", ignoreCase = true) ||
      dataUri.startsWith("data:image/webp", ignoreCase = true)
    val decodeOptions = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = if (mayHaveAlpha) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
    }
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions) ?: return null
    val resultBitmap = if (mayHaveAlpha || decoded.hasAlpha()) {
      flattenBitmapOnWhiteBackground(decoded).also {
        if (it !== decoded) decoded.recycle()
      }
    } else {
      decoded
    }
    resultBitmap.asImageBitmap()
  } catch (_: Throwable) {
    null
  }
}

internal fun flattenBitmapOnWhiteBackground(source: Bitmap): Bitmap {
  if (source.config == Bitmap.Config.RGB_565 && !source.hasAlpha()) return source
  val readableSource = if (source.config == Bitmap.Config.HARDWARE) {
    source.copy(Bitmap.Config.ARGB_8888, false) ?: source
  } else {
    source
  }
  val width = readableSource.width.coerceAtLeast(1)
  val height = readableSource.height.coerceAtLeast(1)
  val pixels = IntArray(width * height)
  readableSource.getPixels(pixels, 0, width, 0, 0, width, height)
  if (readableSource !== source) {
    readableSource.recycle()
  }

  for (i in pixels.indices) {
    val argb = pixels[i]
    val alpha = (argb ushr 24) and 0xFF
    pixels[i] = when (alpha) {
      255 -> argb
      0 -> android.graphics.Color.WHITE
      else -> {
        val red = (argb ushr 16) and 0xFF
        val green = (argb ushr 8) and 0xFF
        val blue = argb and 0xFF
        val invAlpha = 255 - alpha
        val outRed = ((red * alpha + 255 * invAlpha + 127) / 255).coerceIn(0, 255)
        val outGreen = ((green * alpha + 255 * invAlpha + 127) / 255).coerceIn(0, 255)
        val outBlue = ((blue * alpha + 255 * invAlpha + 127) / 255).coerceIn(0, 255)
        (0xFF shl 24) or (outRed shl 16) or (outGreen shl 8) or outBlue
      }
    }
  }

  val flattened = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
  flattened.setPixels(pixels, 0, width, 0, 0, width, height)
  flattened.setHasAlpha(false)
  return flattened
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

      val exifOrientation = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          ExifInterface(stream).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
          )
        }
      }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

      val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      val sampled = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOptions)
      } ?: return@withContext null

      val oriented = applyExifOrientation(sampled, exifOrientation)
      val maxSide = max(oriented.width, oriented.height)
      val scaled = if (maxSide > MAX_DIMENSION_PX) {
        val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
        val targetW = (oriented.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (oriented.height * ratio).roundToInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(oriented, targetW, targetH, true).also {
          if (it !== oriented) oriented.recycle()
        }
      } else {
        oriented
      }

      var working = flattenBitmapOnWhiteBackground(scaled)
      if (working !== scaled) {
        scaled.recycle()
      }

      val baos = ByteArrayOutputStream()
      var quality = 78
      working.compress(Bitmap.CompressFormat.JPEG, quality, baos)
      while (baos.size() > MAX_BYTES && quality > 42) {
        baos.reset()
        quality -= 12
        working.compress(Bitmap.CompressFormat.JPEG, quality, baos)
      }
      while (baos.size() > MAX_BYTES && max(working.width, working.height) > 120) {
        val downscaledW = (working.width * 0.78f).roundToInt().coerceAtLeast(64)
        val downscaledH = (working.height * 0.78f).roundToInt().coerceAtLeast(64)
        val smaller = Bitmap.createScaledBitmap(working, downscaledW, downscaledH, true)
        if (smaller !== working) working.recycle()
        working = smaller
        baos.reset()
        working.compress(Bitmap.CompressFormat.JPEG, quality, baos)
      }
      working.recycle()
      baos.toByteArray()
    } catch (_: Throwable) {
      null
    }
  }

  private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
      else -> return bitmap
    }
    return try {
      Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
        if (it !== bitmap) bitmap.recycle()
      }
    } catch (_: Throwable) {
      bitmap
    }
  }

  fun toDataUri(bytes: ByteArray): String {
    return "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
  }
}
