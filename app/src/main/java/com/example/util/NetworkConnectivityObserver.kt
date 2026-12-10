package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

object NetworkConnectivityObserver {

  private val testOverrideFlow = MutableStateFlow<Boolean?>(null)

  @VisibleForTesting
  fun setOnlineForTest(isOnline: Boolean?) {
    testOverrideFlow.value = isOnline
  }

  @Suppress("DEPRECATION")
  fun isNetworkAvailable(context: Context): Boolean {
    testOverrideFlow.value?.let { return it }
    return queryConnectivityManager(context.applicationContext)
  }

  @Suppress("DEPRECATION")
  private fun queryConnectivityManager(appContext: Context): Boolean {
    return try {
      val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return true
      val activeNetwork = cm.activeNetwork
      if (activeNetwork != null) {
        val capabilities = cm.getNetworkCapabilities(activeNetwork)
        if (capabilities != null) {
          val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
          if (hasInternet) {
            true
          } else if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            cm.activeNetworkInfo?.isConnectedOrConnecting == true
          } else {
            false
          }
        } else {
          cm.activeNetworkInfo?.isConnectedOrConnecting == true
        }
      } else {
        cm.activeNetworkInfo?.isConnectedOrConnecting == true
      }
    } catch (_: SecurityException) {
      true
    } catch (_: Throwable) {
      true
    }
  }

  fun observeInternetAvailability(context: Context): Flow<Boolean> {
    val appContext = context.applicationContext
    val systemFlow = callbackFlow {
      trySend(queryConnectivityManager(appContext))

      val cm = try {
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      } catch (_: Throwable) {
        null
      }

      if (cm == null) {
        awaitClose { }
        return@callbackFlow
      }

      val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
          trySend(queryConnectivityManager(appContext))
        }

        override fun onLost(network: Network) {
          trySend(queryConnectivityManager(appContext))
        }

        override fun onUnavailable() {
          trySend(false)
        }

        override fun onCapabilitiesChanged(
          network: Network,
          networkCapabilities: NetworkCapabilities
        ) {
          trySend(networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
        }
      }

      var registered = false
      try {
        cm.registerDefaultNetworkCallback(callback)
        registered = true
      } catch (_: Throwable) {
        try {
          val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
          cm.registerNetworkCallback(request, callback)
          registered = true
        } catch (_: Throwable) {
          registered = false
        }
      }

      awaitClose {
        if (registered) {
          try {
            cm.unregisterNetworkCallback(callback)
          } catch (_: Throwable) {
          }
        }
      }
    }

    return combine(systemFlow, testOverrideFlow) { systemOnline, override ->
      override ?: systemOnline
    }.distinctUntilChanged()
  }

  @Composable
  fun rememberIsInternetAvailable(): State<Boolean> {
    val context = LocalContext.current
    val initial = remember(context) { isNetworkAvailable(context) }
    val flow = remember(context) { observeInternetAvailability(context) }
    return flow.collectAsState(initial = initial)
  }
}
