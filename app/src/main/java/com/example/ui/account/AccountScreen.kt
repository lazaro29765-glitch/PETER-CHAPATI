package com.example.ui.account

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.data.UserSessionManager
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirestoreUserRepository
import com.example.util.NotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import androidx.compose.foundation.BorderStroke
import com.example.ui.components.AppFloatingBottomBar
import com.example.ui.components.AppPullToRefreshBox
import com.example.ui.components.UserAvatar
import com.example.ui.components.staggeredEntrance
import com.example.ui.home.NavigationTab
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.DarkGreenButton
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

@Composable
fun AccountScreen(
  onNavigateTab: (NavigationTab) -> Unit,
  onBack: () -> Unit,
  onOpenLogin: () -> Unit = {},
  isLoggedIn: Boolean = false,
  userName: String = "Valued Customer",
  userEmail: String = "",
  userPhone: String = "",
  userPhotoUrl: String? = null,
  onLogout: () -> Unit = {},
  onProfileUpdated: (name: String, phone: String) -> Unit = { _, _ -> },
  cartItemCount: Int = 0,
  currentAddress: String = "Masaki, Dar es Salaam",
  onAddressUpdated: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var notificationsEnabled by remember {
    mutableStateOf(UserSessionManager.isNotificationsEnabled(context))
  }
  var profileName by remember(userName) { mutableStateOf(userName) }
  var profilePhone by remember(userPhone) { mutableStateOf(userPhone) }
  var userAddress by remember(currentAddress) { mutableStateOf(currentAddress) }

  var showHelpDialog by remember { mutableStateOf(false) }
  var showEditProfileDialog by remember { mutableStateOf(false) }
  var showPrivacyDialog by remember { mutableStateOf(false) }
  var showSecurityDialog by remember { mutableStateOf(false) }
  var showLogoutDialog by remember { mutableStateOf(false) }
  var showPaymentSettingsDialog by remember { mutableStateOf(false) }
  var savedPaymentPhone by remember {
    mutableStateOf(com.example.data.UserSessionManager.getSavedPaymentPhone(context))
  }
  var savedPaymentName by remember {
    mutableStateOf(com.example.data.UserSessionManager.getSavedPaymentName(context))
  }
  var savedPaymentProvider by remember {
    mutableStateOf(com.example.data.UserSessionManager.getSavedPaymentProvider(context))
  }


  var isRefreshing by remember { mutableStateOf(false) }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .testTag("account_screen_root")
  ) {
    AppPullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = {
        if (isRefreshing) return@AppPullToRefreshBox
        isRefreshing = true
        coroutineScope.launch {
          val startMs = System.currentTimeMillis()
          try {
            if (com.example.data.AuthRepository.isFirebaseSignedIn()) {
              val restored = com.example.data.AuthRepository.restoreSession(context)
              if (restored is com.example.data.SessionRestoreResult.Authenticated) {
                profileName = restored.fullName
                profilePhone = restored.phone
              }
            }
            savedPaymentPhone = com.example.data.UserSessionManager.getSavedPaymentPhone(context)
            savedPaymentName = com.example.data.UserSessionManager.getSavedPaymentName(context)
            savedPaymentProvider = com.example.data.UserSessionManager.getSavedPaymentProvider(context)
            val elapsed = System.currentTimeMillis() - startMs
            if (elapsed < 380L) delay(380L - elapsed)
          } finally {
            isRefreshing = false
          }
        }
      },
      indicatorModifier = Modifier.statusBarsPadding(),
      testTag = "account_pull_to_refresh",
      modifier = Modifier.fillMaxSize()
    ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(bottom = 100.dp) // Clearance for floating bottom nav
    ) {
      // 1. Top Bar: Back Button, Title ("Settings"), Help Button
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 0)
          .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = SurfacePure,
            shadowElevation = 2.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
            modifier = Modifier.size(40.dp)
          ) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.fillMaxSize().testTag("settings_back_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Go back",
                tint = TextOnSurface,
                modifier = Modifier.size(18.dp)
              )
            }
          }

          Text(
            text = "Settings",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF242824),
            letterSpacing = (-0.5).sp
          )
        }

        // Quick Help / Support Button
        Surface(
          shape = CircleShape,
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
          modifier = Modifier.size(40.dp)
        ) {
          IconButton(
            onClick = { showHelpDialog = true },
            modifier = Modifier.fillMaxSize().testTag("settings_help_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.HelpOutline,
              contentDescription = "Help support",
              tint = TextSubdued,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 2. User Profile Summary Card (User Icon + Name + Mobile Number below it)
      val displayName = profileName
        .takeIf { it.isNotBlank() && it != "Valued Customer" }
        ?: savedPaymentName.takeIf { it.isNotBlank() }
        ?: "Valued Customer"
      val displayPhone = profilePhone.ifBlank { savedPaymentPhone }

      val hasActiveSession = isLoggedIn ||
        com.example.data.UserSessionManager.isLoggedIn(context) ||
        com.example.data.AuthRepository.isFirebaseSignedIn()
      val resolvedPhotoUrl = remember(userPhotoUrl, hasActiveSession) {
        if (!hasActiveSession) {
          null
        } else {
          userPhotoUrl?.takeIf { it.isNotBlank() }
            ?: com.example.data.UserSessionManager.getUserPhotoUrl(context)
            ?: com.example.data.AuthRepository.getCurrentUser()?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
        }
      }

      Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfacePure,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1)
          .padding(horizontal = 20.dp)
          .testTag("user_profile_card")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
          ) {
            UserAvatar(
              name = displayName,
              photoUrl = resolvedPhotoUrl,
              size = 52.dp,
              contentDescription = "$displayName profile picture",
              modifier = Modifier.testTag("settings_user_icon")
            )

            // Name + Mobile Number directly below it
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Text(
                  text = displayName,
                  fontSize = 17.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFF242824),
                  modifier = Modifier.testTag("settings_user_name")
                )
                if (isLoggedIn) {
                  Image(
                    painter = painterResource(id = R.drawable.ic_verified_badge_blue),
                    contentDescription = "Verified account",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(17.dp)
                  )
                }
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(top = 4.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.Phone,
                  contentDescription = "Mobile number",
                  tint = if (displayPhone.isNotBlank()) DarkGreenButton else TextSubdued,
                  modifier = Modifier.size(14.dp)
                )
                Text(
                  text = displayPhone.ifBlank { "No mobile number added" },
                  fontSize = 13.sp,
                  color = if (displayPhone.isNotBlank()) DarkGreenButton else TextSubdued,
                  fontWeight = FontWeight.Medium,
                  modifier = Modifier.testTag("settings_user_phone")
                )
              }
            }
          }

          // Edit Profile Action Button
          IconButton(
            onClick = { showEditProfileDialog = true },
            modifier = Modifier
              .size(48.dp)
              .testTag("edit_profile_button")
          ) {
            Icon(
              imageVector = Icons.Default.Edit,
              contentDescription = "Edit Profile",
              tint = TextSubdued,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }


      Spacer(modifier = Modifier.height(10.dp))

      // 3. Account Settings Menu Group
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 2)
          .padding(horizontal = 20.dp)
      ) {
        Text(
          text = "Account settings",
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF191D19),
          letterSpacing = (-0.3).sp,
          modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
        )

        Surface(
          shape = RoundedCornerShape(24.dp),
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column {
            // Row 1: Notifications with Switch
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFF4F4F6))
                ) {
                  Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = "Notifications",
                    tint = Color(0xFF414943),
                    modifier = Modifier.size(22.dp)
                  )
                }

                Text(
                  text = "Notifications",
                  fontSize = 15.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = Color(0xFF191D19)
                )
              }

              Switch(
                checked = notificationsEnabled,
                onCheckedChange = { enabled ->
                  notificationsEnabled = enabled
                  UserSessionManager.setNotificationsEnabled(context, enabled)
                  if (!enabled) {
                    NotificationHelper.cancelAllNotifications(context)
                  }
                },
                colors = SwitchDefaults.colors(
                  checkedThumbColor = SurfacePure,
                  checkedTrackColor = BrandBlue,
                  uncheckedThumbColor = SurfacePure,
                  uncheckedTrackColor = Color(0xFFE5E7EB)
                ),
                modifier = Modifier.testTag("notifications_switch")
              )
            }

            HorizontalDivider(color = Color.Black.copy(alpha = 0.05f))

            // Row 2: Saved Mobile Payment Method
            SettingsLinkRow(
              icon = Icons.Default.Phone,
              title = "Saved Mobile Payment",
              subtitle = if (savedPaymentPhone.isNotBlank()) "$savedPaymentPhone (${if (savedPaymentName.isNotBlank()) savedPaymentName else "Mixx by Yas"})" else "Save mobile payment details for quick orders",
              onClick = { showPaymentSettingsDialog = true },
              testTag = "settings_saved_payment"
            )

            HorizontalDivider(color = Color.Black.copy(alpha = 0.05f))

            // Row 3: Privacy
            SettingsLinkRow(
              icon = Icons.Default.Security,
              title = "Privacy",
              onClick = { showPrivacyDialog = true },
              testTag = "settings_privacy"
            )

            HorizontalDivider(color = Color.Black.copy(alpha = 0.05f))

            // Row 4: Login & Security
            SettingsLinkRow(
              icon = Icons.Default.Lock,
              title = "Login & security",
              onClick = { showSecurityDialog = true },
              testTag = "settings_security"
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))

      // 4. Log out or Sign In Button
      Box(
        modifier = Modifier
          .staggeredEntrance(index = 3)
          .padding(horizontal = 20.dp)
      ) {
        if (isLoggedIn) {
          Surface(
            onClick = { showLogoutDialog = true },
            shape = RoundedCornerShape(18.dp),
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth().testTag("logout_button")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(38.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color(0xFFFFF1F2))
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.Logout,
                  contentDescription = "Log out",
                  tint = Color(0xFFE11D48),
                  modifier = Modifier.size(18.dp)
                )
              }

              Text(
                text = "Log out",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE11D48)
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(28.dp))

      // 5. App Branding & Version Note
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 4),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Text(
          text = "Peter Chapati",
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = DarkGreenButton,
          letterSpacing = 1.sp
        )
        Text(
          text = "Version 1.0.0",
          fontSize = 11.sp,
          color = Color(0xFFA6ACA5),
          modifier = Modifier.padding(top = 2.dp)
        )
      }
    }
    }

    // Dialogs for functional buttons
    if (showHelpDialog) {
      androidx.compose.material3.AlertDialog(
        onDismissRequest = { showHelpDialog = false },
        title = {
          Text("Help & Customer Support", fontWeight = FontWeight.Bold)
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("We're here to assist you with your orders and inquiries.", fontSize = 13.sp, color = TextSubdued)
            Text("📞 Hotline: +255 754 000 111", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text("💬 WhatsApp: +255 754 000 111", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text("✉️ Email: support@peterchapati.co.tz", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text("🕒 Kitchen Hours: 6:30 AM – 10:00 PM Daily", fontSize = 12.sp, color = TextSubdued)
          }
        },
        confirmButton = {
          androidx.compose.material3.Button(
            onClick = { showHelpDialog = false },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = DarkGreenButton)
          ) {
            Text("Close")
          }
        }
      )
    }

    if (showEditProfileDialog) {
      var editName by remember { mutableStateOf(profileName) }
      var editPhone by remember { mutableStateOf(profilePhone) }
      var editAddress by remember { mutableStateOf(userAddress) }

      androidx.compose.material3.AlertDialog(
        onDismissRequest = { showEditProfileDialog = false },
        title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.OutlinedTextField(
              value = editName,
              onValueChange = { editName = it },
              label = { Text("Full Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            androidx.compose.material3.OutlinedTextField(
              value = editPhone,
              onValueChange = { editPhone = it },
              label = { Text("Phone Number") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            androidx.compose.material3.OutlinedTextField(
              value = editAddress,
              onValueChange = { editAddress = it },
              label = { Text("Delivery Address") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
        },
        confirmButton = {
          androidx.compose.material3.Button(
            onClick = {
              if (editName.isNotBlank()) profileName = editName.trim()
              if (editPhone.isNotBlank()) profilePhone = editPhone.trim()
              if (editAddress.isNotBlank()) {
                userAddress = editAddress.trim()
                onAddressUpdated(userAddress)
              }
              com.example.data.UserSessionManager.saveSession(
                context = context,
                email = userEmail,
                fullName = profileName,
                phone = profilePhone
              )
              onProfileUpdated(profileName, profilePhone)
              val currentUser = try {
                FirebaseClient.getAuth().currentUser
              } catch (_: Exception) {
                null
              }
              if (currentUser != null) {
                coroutineScope.launch {
                  FirestoreUserRepository(context).upsertCustomerProfile(
                    user = currentUser,
                    fallbackFullName = profileName,
                    fallbackPhone = profilePhone
                  )
                }
              }
              showEditProfileDialog = false
            },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = DarkGreenButton)
          ) {
            Text("Save")
          }
        },
        dismissButton = {
          androidx.compose.material3.TextButton(onClick = { showEditProfileDialog = false }) {
            Text("Cancel")
          }
        }
      )
    }

    if (showPrivacyDialog) {
      androidx.compose.material3.AlertDialog(
        onDismissRequest = { showPrivacyDialog = false },
        title = { Text("Privacy Policy", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Your privacy is protected with end-to-end security.", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("• Location data is solely used to deliver fresh food swiftly to your exact door.", fontSize = 12.sp, color = TextSubdued)
            Text("• Order history is encrypted and never sold or shared with external advertising networks.", fontSize = 12.sp, color = TextSubdued)
            Text("• Payment credentials through mobile money (M-Pesa, Tigo Pesa) are processed directly by certified gateways.", fontSize = 12.sp, color = TextSubdued)
          }
        },
        confirmButton = {
          androidx.compose.material3.Button(
            onClick = { showPrivacyDialog = false },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = DarkGreenButton)
          ) {
            Text("Understood")
          }
        }
      )
    }

    if (showSecurityDialog) {
      androidx.compose.material3.AlertDialog(
        onDismissRequest = { showSecurityDialog = false },
        title = { Text("Login & Security", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isLoggedIn) {
              Text("Status: Authenticated as $profileName", fontSize = 13.sp, fontWeight = FontWeight.Medium)
              Text("✉️ Email: $userEmail", fontSize = 12.sp, color = TextSubdued)
              if (profilePhone.isNotBlank()) {
                Text("📞 Phone: $profilePhone", fontSize = 12.sp, color = TextSubdued)
              }
              Text("🛡️ Authenticated session: Active", fontSize = 12.sp, color = TextSubdued)
            } else {
              Text("Status: Browsing as Guest", fontSize = 13.sp, fontWeight = FontWeight.Medium)
              Text("You are not signed in. Log in to synchronize past orders and delivery spots.", fontSize = 12.sp, color = TextSubdued)
            }
          }
        },
        confirmButton = {
          androidx.compose.material3.Button(
            onClick = {
              showSecurityDialog = false
              onOpenLogin()
            },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = DarkGreenButton)
          ) {
            Text(if (isLoggedIn) "Switch Account" else "Log In")
          }
        },
        dismissButton = {
          androidx.compose.material3.TextButton(onClick = { showSecurityDialog = false }) {
            Text("Close")
          }
        }
      )
    }

    if (showLogoutDialog) {
      androidx.compose.material3.AlertDialog(
        onDismissRequest = { showLogoutDialog = false },
        title = { Text("Log out", fontWeight = FontWeight.Bold) },
        text = { Text("Are you sure you want to log out of Peter Chapati?", fontSize = 14.sp) },
        confirmButton = {
          androidx.compose.material3.Button(
            onClick = {
              showLogoutDialog = false
              onLogout()
            },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
            modifier = Modifier.testTag("confirm_logout_button")
          ) {
            Text("Log out")
          }
        },
        dismissButton = {
          androidx.compose.material3.TextButton(onClick = { showLogoutDialog = false }) {
            Text("Cancel")
          }
        }
      )
    }

    if (showPaymentSettingsDialog) {
      var editPhone by remember(savedPaymentPhone) { mutableStateOf(savedPaymentPhone) }
      var editName by remember(savedPaymentName) { mutableStateOf(savedPaymentName) }

      androidx.compose.material3.AlertDialog(
        onDismissRequest = { showPaymentSettingsDialog = false },
        title = { Text("Saved Mobile Payment", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = "Save your mobile number and registered name to quickly fill payment details during checkout.",
              fontSize = 12.5.sp,
              color = TextSubdued
            )
            androidx.compose.material3.OutlinedTextField(
              value = editPhone,
              onValueChange = { editPhone = it },
              label = { Text("Sender Mobile Number (e.g. 07XXXXXXXX)") },
              placeholder = { Text("07XXXXXXXX") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("saved_payment_phone_field")
            )
            androidx.compose.material3.OutlinedTextField(
              value = editName,
              onValueChange = { editName = it },
              label = { Text("Sender Full Name (as on SIM)") },
              placeholder = { Text("e.g. Juma Hamisi") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("saved_payment_name_field")
            )
          }
        },
        confirmButton = {
          androidx.compose.material3.Button(
            onClick = {
              savedPaymentPhone = editPhone.trim()
              savedPaymentName = editName.trim()
              com.example.data.UserSessionManager.savePaymentMethod(
                context = context,
                phone = savedPaymentPhone,
                name = savedPaymentName,
                provider = "Lipa Namba Mixx by Yas"
              )
              if (profilePhone.isBlank() && savedPaymentPhone.isNotBlank()) {
                profilePhone = savedPaymentPhone
              }
              if ((profileName.isBlank() || profileName == "Valued Customer") && savedPaymentName.isNotBlank()) {
                profileName = savedPaymentName
              }
              onProfileUpdated(profileName, profilePhone)
              val currentUser = try {
                FirebaseClient.getAuth().currentUser
              } catch (_: Exception) {
                null
              }
              if (currentUser != null && (savedPaymentPhone.isNotBlank() || savedPaymentName.isNotBlank())) {
                coroutineScope.launch {
                  FirestoreUserRepository(context).upsertCustomerProfile(
                    user = currentUser,
                    fallbackFullName = profileName.takeIf { it.isNotBlank() && it != "Valued Customer" },
                    fallbackPhone = profilePhone.takeIf { it.isNotBlank() }
                  )
                }
              }
              showPaymentSettingsDialog = false
            },
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = BrandBlue)
          ) {
            Text("Save Payment Details")
          }
        },
        dismissButton = {
          androidx.compose.material3.TextButton(onClick = { showPaymentSettingsDialog = false }) {
            Text("Cancel", color = TextSubdued)
          }
        }
      )
    }

    // Floating Bottom Navigation Bar with cart badge
    AppFloatingBottomBar(
      selectedTab = NavigationTab.ACCOUNT,
      onSelectTab = onNavigateTab,
      cartItemCount = cartItemCount,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 12.dp)
    )
  }
}

@Composable
private fun SettingsLinkRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String? = null,
  onClick: () -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 14.dp)
      .testTag(testTag),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.weight(1f, fill = false)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(Color(0xFFF4F4F6))
      ) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = Color(0xFF414943),
          modifier = Modifier.size(22.dp)
        )
      }

      Column {
        Text(
          text = title,
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFF191D19)
        )
        if (!subtitle.isNullOrBlank()) {
          Text(
            text = subtitle,
            fontSize = 11.5.sp,
            color = Color(0xFF6B7280),
            modifier = Modifier.padding(top = 2.dp)
          )
        }
      }
    }

    Icon(
      imageVector = Icons.Default.ChevronRight,
      contentDescription = "Navigate to $title",
      tint = Color(0xFF9CA3AF),
      modifier = Modifier.size(20.dp)
    )
  }
}
