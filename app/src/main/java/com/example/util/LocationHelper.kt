package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.function.Consumer
import kotlin.coroutines.resume

object LocationHelper {

  private const val FRESH_LOCATION_MAX_AGE_MS = 60_000L
  private const val ACTIVE_LOCATION_TIMEOUT_MS = 4_500L
  private const val GEOCODER_TIMEOUT_MS = 3_500L

  fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(
      context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(
      context, Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  @SuppressLint("MissingPermission")
  suspend fun fetchCurrentLocationAddress(context: Context): String = withContext(Dispatchers.IO) {
    if (!hasLocationPermission(context)) {
      return@withContext "Location permission needed"
    }

    try {
      val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return@withContext "Location unavailable"

      val lastKnown = getBestLastKnownLocation(locationManager)
      val now = System.currentTimeMillis()
      val isLastKnownFresh = lastKnown != null &&
        lastKnown.time > 0L &&
        (now - lastKnown.time) in 0L..FRESH_LOCATION_MAX_AGE_MS

      val resolvedLocation = if (isLastKnownFresh) {
        lastKnown
      } else {
        requestActiveLocation(context, locationManager) ?: lastKnown
      }

      if (resolvedLocation == null) {
        return@withContext if (!LocationManagerCompat.isLocationEnabled(locationManager)) {
          "Turn on device location"
        } else {
          "Detecting current location..."
        }
      }

      val geocoded = reverseGeocodeAddress(context, resolvedLocation)
      if (!geocoded.isNullOrBlank()) {
        return@withContext geocoded
      }

      return@withContext formatCoordinatesFallback(resolvedLocation)
    } catch (_: Exception) {
      return@withContext "Location unavailable"
    }
  }

  @SuppressLint("MissingPermission")
  internal fun getBestLastKnownLocation(locationManager: LocationManager): Location? {
    val candidateProviders = buildCandidateProviders(locationManager)
    val fixes = candidateProviders.mapNotNull { provider ->
      try {
        locationManager.getLastKnownLocation(provider)
      } catch (_: SecurityException) {
        null
      } catch (_: IllegalArgumentException) {
        null
      }
    }.filter { isValidCoordinate(it) }

    return fixes.maxWithOrNull { a, b ->
      val timeDiff = a.time - b.time
      when {
        timeDiff > 30_000L -> 1
        timeDiff < -30_000L -> -1
        else -> {
          val accA = if (a.hasAccuracy()) a.accuracy else Float.MAX_VALUE
          val accB = if (b.hasAccuracy()) b.accuracy else Float.MAX_VALUE
          accB.compareTo(accA)
        }
      }
    }
  }

  private fun buildCandidateProviders(locationManager: LocationManager): List<String> {
    val available = try {
      locationManager.allProviders
    } catch (_: Exception) {
      emptyList()
    }
    val ordered = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      ordered.add(LocationManager.FUSED_PROVIDER)
    }
    ordered.add(LocationManager.GPS_PROVIDER)
    ordered.add(LocationManager.NETWORK_PROVIDER)
    ordered.add(LocationManager.PASSIVE_PROVIDER)

    if (available.isEmpty()) return ordered
    return ordered.filter { available.contains(it) }.ifEmpty { ordered }
  }

  @SuppressLint("MissingPermission")
  private suspend fun requestActiveLocation(
    context: Context,
    locationManager: LocationManager
  ): Location? = withTimeoutOrNull(ACTIVE_LOCATION_TIMEOUT_MS) {
    val providersToQuery = buildList {
      val all = try {
        locationManager.allProviders
      } catch (_: Exception) {
        emptyList()
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        (all.isEmpty() || all.contains(LocationManager.FUSED_PROVIDER))
      ) {
        add(LocationManager.FUSED_PROVIDER)
      }
      if (isProviderUsable(locationManager, LocationManager.NETWORK_PROVIDER)) {
        add(LocationManager.NETWORK_PROVIDER)
      }
      if (isProviderUsable(locationManager, LocationManager.GPS_PROVIDER)) {
        add(LocationManager.GPS_PROVIDER)
      }
    }.distinct()

    if (providersToQuery.isEmpty()) return@withTimeoutOrNull null

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      suspendCancellableCoroutine { cont ->
        val signals = mutableListOf<CancellationSignal>()
        var settled = false
        val lock = Any()

        fun finishWith(loc: Location?) {
          synchronized(lock) {
            if (settled) return
            settled = true
            signals.forEach { runCatching { it.cancel() } }
            if (cont.isActive) cont.resume(loc)
          }
        }

        var remaining = providersToQuery.size
        val mainExecutor = ContextCompat.getMainExecutor(context)

        for (provider in providersToQuery) {
          val signal = CancellationSignal()
          signals.add(signal)
          try {
            locationManager.getCurrentLocation(
              provider,
              signal,
              mainExecutor,
              Consumer { location ->
                if (location != null && isValidCoordinate(location)) {
                  finishWith(location)
                } else {
                  val shouldFinishNull = synchronized(lock) {
                    remaining -= 1
                    !settled && remaining <= 0
                  }
                  if (shouldFinishNull) finishWith(null)
                }
              }
            )
          } catch (_: Exception) {
            val shouldFinishNull = synchronized(lock) {
              remaining -= 1
              !settled && remaining <= 0
            }
            if (shouldFinishNull) finishWith(null)
          }
        }

        cont.invokeOnCancellation {
          synchronized(lock) {
            settled = true
            signals.forEach { runCatching { it.cancel() } }
          }
        }
      }
    } else {
      suspendCancellableCoroutine { cont ->
        var settled = false
        val lock = Any()
        var listenerRef: LocationListenerCompat? = null

        val listener = LocationListenerCompat { location ->
          if (isValidCoordinate(location)) {
            synchronized(lock) {
              if (!settled) {
                settled = true
                runCatching { listenerRef?.let { locationManager.removeUpdates(it) } }
                if (cont.isActive) cont.resume(location)
              }
            }
          }
        }
        listenerRef = listener

        var registeredAny = false
        for (provider in providersToQuery) {
          try {
            locationManager.requestLocationUpdates(
              provider,
              0L,
              0f,
              listener,
              Looper.getMainLooper()
            )
            registeredAny = true
          } catch (_: Exception) {
          }
        }

        if (!registeredAny && cont.isActive) {
          cont.resume(null)
        }

        cont.invokeOnCancellation {
          synchronized(lock) {
            settled = true
            runCatching { locationManager.removeUpdates(listener) }
          }
        }
      }
    }
  }

  private fun isProviderUsable(locationManager: LocationManager, provider: String): Boolean {
    return try {
      locationManager.allProviders.contains(provider) && locationManager.isProviderEnabled(provider)
    } catch (_: Exception) {
      false
    }
  }

  private suspend fun reverseGeocodeAddress(context: Context, location: Location): String? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale.getDefault())

    val addresses: List<Address>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      withTimeoutOrNull(GEOCODER_TIMEOUT_MS) {
        suspendCancellableCoroutine { cont ->
          try {
            geocoder.getFromLocation(
              location.latitude,
              location.longitude,
              1,
              object : Geocoder.GeocodeListener {
                override fun onGeocode(results: MutableList<Address>) {
                  if (cont.isActive) cont.resume(results)
                }

                override fun onError(errorMessage: String?) {
                  if (cont.isActive) cont.resume(null)
                }
              }
            )
          } catch (_: Exception) {
            if (cont.isActive) cont.resume(null)
          }
        }
      }
    } else {
      try {
        @Suppress("DEPRECATION")
        geocoder.getFromLocation(location.latitude, location.longitude, 1)
      } catch (_: Exception) {
        null
      }
    }

    val first = addresses?.firstOrNull() ?: return null
    return formatAddress(first).takeIf { it.isNotBlank() }
  }

  internal fun formatAddress(address: Address): String {
    val street = address.thoroughfare?.takeIf { it.isNotBlank() }
    val streetNum = address.subThoroughfare?.takeIf { it.isNotBlank() }
    val neighborhood = address.subLocality?.takeIf { it.isNotBlank() }
    val city = (address.locality ?: address.subAdminArea ?: address.adminArea)
      ?.takeIf { it.isNotBlank() }

    val primary = when {
      streetNum != null && street != null -> "$streetNum $street"
      street != null -> street
      neighborhood != null -> neighborhood
      else -> address.featureName?.takeIf { it.isNotBlank() }
    }

    return when {
      primary != null && city != null && !primary.equals(city, ignoreCase = true) ->
        "$primary, $city"
      primary != null -> primary
      city != null -> city
      address.maxAddressLineIndex >= 0 -> address.getAddressLine(0).orEmpty().trim()
      else -> ""
    }
  }

  internal fun formatCoordinatesFallback(location: Location): String {
    return String.format(Locale.US, "%.4f, %.4f", location.latitude, location.longitude)
  }

  private fun isValidCoordinate(location: Location): Boolean {
    return !location.latitude.isNaN() &&
      !location.longitude.isNaN() &&
      (location.latitude != 0.0 || location.longitude != 0.0)
  }
}
