package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.theme.PeterChapatiTheme
import com.example.util.LocationHelper

import com.example.ui.theme.BackgroundCream

/**
 * Dedicated ADMIN Activity for PETER CHAPATI staff, kitchen, and managers.
 * Launched directly via the "ADMIN" launcher icon or switched from within the customer app.
 */
class AdminActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      PeterChapatiTheme {
        val context = LocalContext.current
        val notifPermissionLauncher = rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestPermission()
        ) { /* permission result handled */ }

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
            onSwitchToCustomerApp = {
              val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("selected_role", "CUSTOMER")
              }
              startActivity(intent)
              finish()
            },
            onSignOut = {
              val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("action_sign_out", true)
              }
              startActivity(intent)
              finish()
            }
          )
        }
      }
    }
  }
}
