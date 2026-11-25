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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.data.AuthRepository
import com.example.data.firebase.FirebaseClient
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.PeterChapatiTheme
import com.example.util.LocationHelper
import com.google.firebase.auth.FirebaseAuth

/**
 * Dedicated ADMIN Activity for PETER CHAPATI.
 * Not exported and strictly guarded by verified Firebase administrator authorization.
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
    if (!AuthRepository.isAuthorizedAdminSignedIn()) {
      redirectToMain(signOutRequested = false)
      return
    }

    enableEdgeToEdge()

    setContent {
      PeterChapatiTheme {
        val context = LocalContext.current
        val notifPermissionLauncher = rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestPermission()
        ) { /* permission result handled */ }

        DisposableEffect(Unit) {
          val auth = try {
            FirebaseClient.getAuth(context)
          } catch (_: Exception) {
            null
          }
          val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            if (!AuthRepository.isAuthorizedAdmin(firebaseAuth.currentUser)) {
              redirectToMain(signOutRequested = false)
            }
          }
          auth?.addAuthStateListener(listener)
          onDispose {
            auth?.removeAuthStateListener(listener)
          }
        }

        LaunchedEffect(Unit) {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!LocationHelper.hasNotificationPermission(context)) {
              notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
          }
        }

        Surface(
          modifier = Modifier.fillMaxSize(),
          color = BackgroundCream
        ) {
          AdminDashboardScreen(
            onSignOut = {
              AuthRepository.signOut(context)
              redirectToMain(signOutRequested = true)
            }
          )
        }
      }
    }
  }
}
