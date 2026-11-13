package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

object LocationHelper {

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
      return@withContext "Prinsengracht 512, Dar es Salaam"
    }

    try {
      val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return@withContext "Prinsengracht 512, Dar es Salaam"

      val location: Location? = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
        ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        ?: locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)

      if (location != null) {
        val geocoder = Geocoder(context, Locale.getDefault())
        @Suppress("DEPRECATION")
        val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
        if (!addresses.isNullOrEmpty()) {
          val address = addresses[0]
          val thoroughfare = address.thoroughfare ?: address.subLocality ?: address.featureName
          val locality = address.locality ?: address.subAdminArea ?: address.adminArea ?: "Dar es Salaam"
          val streetNum = address.subThoroughfare?.let { "$it " } ?: ""

          val result = when {
            !thoroughfare.isNullOrBlank() -> "$streetNum$thoroughfare, $locality"
            address.maxAddressLineIndex >= 0 -> address.getAddressLine(0)
            else -> "$locality, Tanzania"
          }
          return@withContext result
        } else {
          return@withContext "Msasani Peninsula, Dar es Salaam"
        }
      } else {
        return@withContext "Masaki, Dar es Salaam"
      }
    } catch (_: Exception) {
      return@withContext "Masaki, Dar es Salaam"
    }
  }
}
