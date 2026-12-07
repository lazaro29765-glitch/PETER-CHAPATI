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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.data.AuthRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.FirebaseClient
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.admin.DeveloperDashboardScreen
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.PeterChapatiTheme
import com.example.util.LocationHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * Dedicated Staff / Developer Activity for PETER CHAPATI.
 * Not exported and strictly guarded by verified Firebase STAFF or DEVELOPER authorization.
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
    if (!AuthRepository.isAuthorizedOperationsUser(this, initialUser)) {
      redirectToMain(signOutRequested = false)
      return
    }

    enableEdgeToEdge()

    setContent {
      PeterChapatiTheme {
        val context = LocalContext.current
        val coroutineScope = rememberCoroutineScope()
        var activeRole by remember {
          mutableStateOf(AuthRepository.resolveRoleForUser(context, AuthRepository.getCurrentUser()))
        }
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
            val user = firebaseAuth.currentUser
            if (!AuthRepository.isAuthorizedOperationsUser(context, user)) {
              redirectToMain(signOutRequested = false)
            } else {
              activeRole = AuthRepository.resolveRoleForUser(context, user)
              coroutineScope.launch {
                val freshRole = AuthRepository.refreshUserRole(context)
                if (freshRole == UserSessionManager.ROLE_CUSTOMER) {
                  redirectToMain(signOutRequested = false)
                } else {
                  activeRole = freshRole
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
          if (freshRole == UserSessionManager.ROLE_CUSTOMER) {
            redirectToMain(signOutRequested = false)
            return@LaunchedEffect
          }
          activeRole = freshRole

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
          val handleSignOut: () -> Unit = {
            AuthRepository.signOut(context)
            redirectToMain(signOutRequested = true)
          }
          val handleSwitchToCustomer: () -> Unit = {
            UserSessionManager.setViewingAsCustomer(context, true)
            redirectToMain(signOutRequested = false)
          }
          if (activeRole == UserSessionManager.ROLE_DEVELOPER) {
            DeveloperDashboardScreen(
              onSignOut = handleSignOut,
              onSwitchToCustomer = handleSwitchToCustomer
            )
          } else {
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
