package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AuthRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.FirebaseClient
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.components.LocalStaggerReplayEpoch
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.PeterChapatiTheme
import com.example.util.LocationHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * Dedicated Admin Activity for PETER CHAPATI.
 * Not exported and strictly guarded by verified Firebase ADMIN authorization.
 */
class AdminActivity : ComponentActivity() {
  private fun redirectToMain(signOutRequested: Boolean = false) {
    val intent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
      if (signOutRequested) {
        putExtra("action_sign_out", true)
      }
    }
    startActivity(intent)
    finish()
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    FirebaseClient.ensureInitialized(this)
    val initialUser = AuthRepository.getCurrentUser()
    if (!AuthRepository.isAuthorizedAdmin(this, initialUser)) {
      redirectToMain(signOutRequested = false)
      return
    }

    enableEdgeToEdge()

    setContent {
      PeterChapatiTheme {
        val context = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        val notifPermissionLauncher = rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestPermission()
        ) { /* permission result handled */ }

        DisposableEffect(Unit) {
          val initialUid = initialUser?.uid
          val auth = try {
            FirebaseClient.getAuth(context)
          } catch (_: Exception) {
            null
          }
          val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user == null || (initialUid != null && user.uid != initialUid)) {
              com.example.util.NotificationHelper.cancelAllNotifications(context)
              redirectToMain(signOutRequested = false)
            } else if (!AuthRepository.isAuthorizedAdmin(context, user)) {
              redirectToMain(signOutRequested = false)
            } else {
              coroutineScope.launch {
                val freshRole = AuthRepository.refreshUserRole(context)
                if (freshRole != UserSessionManager.ROLE_ADMIN) {
                  redirectToMain(signOutRequested = false)
                }
              }
            }
          }
          auth?.addAuthStateListener(listener)
          onDispose {
            auth?.removeAuthStateListener(listener)
          }
        }

        LaunchedEffect(Unit) {
          val freshRole = AuthRepository.refreshUserRole(context)
          if (freshRole != UserSessionManager.ROLE_ADMIN) {
            redirectToMain(signOutRequested = false)
            return@LaunchedEffect
          }

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!LocationHelper.hasNotificationPermission(context)) {
              notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
          }
        }

        val lifecycleOwner = LocalLifecycleOwner.current
        var appRefreshEpoch by remember { mutableIntStateOf(0) }
        var hasStoppedOnce by remember { mutableStateOf(false) }

        DisposableEffect(lifecycleOwner) {
          val observer = LifecycleEventObserver { _, event ->
            when (event) {
              Lifecycle.Event.ON_STOP -> hasStoppedOnce = true
              Lifecycle.Event.ON_START -> {
                if (hasStoppedOnce) {
                  hasStoppedOnce = false
                  appRefreshEpoch++
                }
              }
              else -> Unit
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
          }
        }

        Surface(
          modifier = Modifier.fillMaxSize(),
          color = BackgroundCream
        ) {
          val handleSignOut: () -> Unit = {
            AuthRepository.signOut(context)
            redirectToMain(signOutRequested = true)
          }
          val handleSwitchToCustomer: () -> Unit = {
            UserSessionManager.setActiveViewModeOverride(context, UserSessionManager.ROLE_CUSTOMER)
            redirectToMain(signOutRequested = false)
          }
          CompositionLocalProvider(LocalStaggerReplayEpoch provides appRefreshEpoch) {
            AdminDashboardScreen(
              onSignOut = handleSignOut,
              onSwitchToCustomer = handleSwitchToCustomer
            )
          }
        }
      }
    }
  }
}
