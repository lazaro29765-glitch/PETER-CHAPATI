package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

/**
 * Configures a shared, tuned Coil ImageLoader lazily on first image request
 * with bounded memory/disk caches, RGB_565 decoding, and fast crossfade transitions.
 */
class PeterChapatiApp : Application(), ImageLoaderFactory {
  override fun newImageLoader(): ImageLoader {
    return ImageLoader.Builder(this)
      .memoryCache {
        MemoryCache.Builder(this)
          .maxSizePercent(0.25)
          .build()
      }
      .diskCache {
        DiskCache.Builder()
          .directory(cacheDir.resolve("image_cache"))
          .maxSizeBytes(35L * 1024L * 1024L)
          .build()
      }
      .allowRgb565(true)
      .respectCacheHeaders(false)
      .crossfade(150)
      .build()
  }
}
