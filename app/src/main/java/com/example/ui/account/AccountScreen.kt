package com.example.ui.account

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirestoreUserRepository
import com.example.ui.components.AppFloatingBottomBar
import com.example.ui.components.AppPullToRefreshBox
import com.example.ui.components.ModeSwitchBlurOverlay
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.components.verifiedBadgeForRole
import com.example.ui.home.NavigationTab
import com.example.ui.theme.CartCanvasLight
import com.example.ui.theme.CartDividerSubtle
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.SurfacePure
import com.example.util.NotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
  switchableOperationsRole: String? = null,
  onSwitchBackToOperationsRole: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var notificationsEnabled by remember {
    mutableStateOf(UserSessionManager.isNotificationsEnabled(context))
  }
  var profileName by remember(userName) { mutableStateOf(userName) }
  var profilePhone by remember(userPhone) { mutableStateOf(userPhone) }
  var userAddress by remember(currentAddress) { mutableStateOf(currentAddress) }

  var activeSubPage by remember { mutableStateOf(AccountSubPage.NONE) }
  var showLogoutDialog by remember { mutableStateOf(false) }
  var showModePicker by remember { mutableStateOf(false) }

  val normalizedOpsRole = UserSessionManager.normalizeRole(switchableOperationsRole).takeIf {
    it == UserSessionManager.ROLE_ADMIN
  }
  val canSwitchModes = isLoggedIn && normalizedOpsRole != null
  val modePickerBlurRadius by animateDpAsState(
    targetValue = if (showModePicker && canSwitchModes) 20.dp else 0.dp,
    animationSpec = tween(durationMillis = 200),
    label = "account_mode_blur"
  )

  var savedPaymentMethods by remember {
    mutableStateOf(UserSessionManager.getSavedPaymentMethods(context))
  }
  val primaryPayment = savedPaymentMethods.firstOrNull { it.isDefault } ?: savedPaymentMethods.firstOrNull()
  val savedPaymentPhone = primaryPayment?.phoneNumber ?: UserSessionManager.getSavedPaymentPhone(context)
  val savedPaymentName = primaryPayment?.accountName ?: UserSessionManager.getSavedPaymentName(context)

  var isRefreshing by remember { mutableStateOf(false) }

  val hasActiveSession = isLoggedIn ||
    UserSessionManager.isLoggedIn(context) ||
    AuthRepository.isFirebaseSignedIn()
  val resolvedPhotoUrl = remember(userPhotoUrl, hasActiveSession) {
    if (!hasActiveSession) {
      null
    } else {
      userPhotoUrl?.takeIf { it.isNotBlank() }
        ?: UserSessionManager.getUserPhotoUrl(context)
        ?: AuthRepository.getCurrentUser()?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
    }
  }

  val displayName = profileName
    .takeIf { it.isNotBlank() && it != "Valued Customer" }
    ?: savedPaymentName.takeIf { it.isNotBlank() }
    ?: "Valued Customer"
  val displayPhone = profilePhone.ifBlank { savedPaymentPhone }
  val subtitleText = remember(userEmail, displayPhone) {
    when {
      userEmail.isNotBlank() && displayPhone.isNotBlank() -> "$userEmail • $displayPhone"
      userEmail.isNotBlank() -> userEmail
      displayPhone.isNotBlank() -> displayPhone
      else -> "Peter Chapati Member"
    }
  }

  AnimatedContent(
    targetState = activeSubPage,
    transitionSpec = {
      fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
    },
    label = "account_subpage_transition",
    modifier = modifier.fillMaxSize()
  ) { currentSubPage ->
    if (currentSubPage != AccountSubPage.NONE) {
      when (currentSubPage) {
        AccountSubPage.INVITE_FRIENDS -> {
          InviteFriendsFullPage(
            senderName = displayName,
            onBack = { activeSubPage = AccountSubPage.NONE }
          )
        }
        AccountSubPage.SAVED_PAYMENT_METHODS -> {
          SavedPaymentMethodsFullPage(
            savedMethods = savedPaymentMethods,
            onAddOrUpdateMethod = { method ->
              savedPaymentMethods = UserSessionManager.addOrUpdateSavedPaymentMethod(context, method)
              if (profilePhone.isBlank() && method.phoneNumber.isNotBlank()) {
                profilePhone = method.phoneNumber
              }
              if ((profileName.isBlank() || profileName == "Valued Customer") && method.accountName.isNotBlank()) {
                profileName = method.accountName
              }
              onProfileUpdated(profileName, profilePhone)
              val currentUser = try {
                FirebaseClient.getAuth().currentUser
              } catch (_: Exception) {
                null
              }
              if (currentUser != null && (method.phoneNumber.isNotBlank() || method.accountName.isNotBlank())) {
                coroutineScope.launch {
                  FirestoreUserRepository(context).upsertCustomerProfile(
                    user = currentUser,
                    fallbackFullName = profileName.takeIf { it.isNotBlank() && it != "Valued Customer" },
                    fallbackPhone = profilePhone.takeIf { it.isNotBlank() }
                  )
                }
              }
            },
            onRemoveMethod = { methodId ->
              savedPaymentMethods = UserSessionManager.removeSavedPaymentMethod(context, methodId)
            },
            onSetDefaultMethod = { methodId ->
              savedPaymentMethods = UserSessionManager.setDefaultSavedPaymentMethod(context, methodId)
            },
            onBack = { activeSubPage = AccountSubPage.NONE }
          )
        }
        AccountSubPage.EDIT_PROFILE -> {
          EditProfileFullPage(
            initialName = profileName,
            initialPhone = profilePhone,
            initialAddress = userAddress,
            userEmail = userEmail,
            userPhotoUrl = resolvedPhotoUrl,
            onSaveProfile = { editName, editPhone, editAddress ->
              if (editName.isNotBlank()) profileName = editName.trim()
              if (editPhone.isNotBlank()) profilePhone = editPhone.trim()
              if (editAddress.isNotBlank()) {
                userAddress = editAddress.trim()
                onAddressUpdated(userAddress)
              }
              UserSessionManager.saveSession(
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
              activeSubPage = AccountSubPage.NONE
            },
            onBack = { activeSubPage = AccountSubPage.NONE }
          )
        }
        AccountSubPage.PRIVACY -> {
          PrivacyPolicyFullPage(onBack = { activeSubPage = AccountSubPage.NONE })
        }
        AccountSubPage.LOGIN_AND_SECURITY -> {
          LoginSecurityFullPage(
            isLoggedIn = isLoggedIn,
            profileName = profileName,
            userEmail = userEmail,
            profilePhone = profilePhone,
            onSwitchAccount = {
              activeSubPage = AccountSubPage.NONE
              onOpenLogin()
            },
            onBack = { activeSubPage = AccountSubPage.NONE }
          )
        }
        AccountSubPage.HELP_SUPPORT -> {
          HelpSupportFullPage(onBack = { activeSubPage = AccountSubPage.NONE })
        }
        AccountSubPage.REPORT_BUG -> {
          ReportBugFullPage(onBack = { activeSubPage = AccountSubPage.NONE })
        }
        AccountSubPage.NONE -> Unit
      }
      return@AnimatedContent
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(CartCanvasLight)
        .testTag("account_screen_root")
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .then(if (modePickerBlurRadius > 0.dp) Modifier.blur(modePickerBlurRadius) else Modifier)
          .testTag("account_blur_container")
      ) {
        AppPullToRefreshBox(
          isRefreshing = isRefreshing,
          onRefresh = {
            if (isRefreshing) return@AppPullToRefreshBox
            isRefreshing = true
            coroutineScope.launch {
              val startMs = System.currentTimeMillis()
              try {
                if (AuthRepository.isFirebaseSignedIn()) {
                  val restored = AuthRepository.restoreSession(context)
                  if (restored is com.example.data.SessionRestoreResult.Authenticated) {
                    profileName = restored.fullName
                    profilePhone = restored.phone
                  }
                }
                savedPaymentMethods = UserSessionManager.getSavedPaymentMethods(context)
                val elapsed = System.currentTimeMillis() - startMs
                if (elapsed < 380L) delay(380L - elapsed)
              } finally {
                isRefreshing = false
              }
            }
          },
          indicatorModifier = Modifier.statusBarsPadding(),
          testTag = "account_pull_to_refresh",
          modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(bottom = 88.dp)
        ) {
          val accountScrollState = rememberScrollState()
          ScrollRevealContainer(scrollState = accountScrollState) { viewportModifier ->
            Column(
              modifier = Modifier
                .fillMaxSize()
                .background(SettingsHeaderLavenderBg)
                .statusBarsPadding()
                .then(viewportModifier)
                .verticalScroll(accountScrollState)
                .background(CartCanvasLight)
                .padding(bottom = 24.dp)
            ) {
              // 1. Soft lavender geometric hero header with centered Avatar, Name & Email/Phone
              SettingsHeroHeader(
                displayName = displayName,
                subtitleText = subtitleText,
                photoUrl = resolvedPhotoUrl,
                verifiedBadgeRes = if (isLoggedIn) verifiedBadgeForRole(switchableOperationsRole) else null,
                showVerifiedBadge = isLoggedIn,
                showBackButton = true,
                onBack = onBack,
                onOpenModePicker = if (canSwitchModes) { { showModePicker = true } } else null,
                heroCardTestTag = "user_profile_card",
                backButtonTestTag = "settings_back_button",
                avatarTestTag = "settings_user_icon",
                nameTestTag = "settings_user_name",
                subtitleTestTag = "settings_user_phone",
                badgeTestTag = "settings_verified_badge",
                modifier = Modifier.staggeredEntrance(index = 0)
              )

              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                // 2. Featured Invite Friends Card
                InviteFriendsBannerCard(
                  onClick = { activeSubPage = AccountSubPage.INVITE_FRIENDS },
                  testTag = "settings_invite_friends",
                  modifier = Modifier.staggeredEntrance(index = 1)
                )

                // 3. Profile & Payment Preferences Card Group
                val savedPaymentSubtitle = when {
                  savedPaymentMethods.isNotEmpty() -> {
                    val primary = savedPaymentMethods.firstOrNull { it.isDefault } ?: savedPaymentMethods.first()
                    val extraCount = savedPaymentMethods.size - 1
                    if (extraCount > 0) {
                      "${primary.phoneNumber} (${primary.network.displayName}) • +$extraCount"
                    } else {
                      "${primary.phoneNumber} (${primary.network.displayName})"
                    }
                  }
                  savedPaymentPhone.isNotBlank() -> savedPaymentPhone
                  else -> null
                }

                SettingsGroupedCard(
                  modifier = Modifier.staggeredEntrance(index = 2)
                ) {
                  SettingsNavRow(
                    icon = Icons.Outlined.Settings,
                    title = "Manage profile",
                    onClick = { activeSubPage = AccountSubPage.EDIT_PROFILE },
                    testTag = "edit_profile_button"
                  )
                  HorizontalDivider(color = CartDividerSubtle)
                  SettingsNavRow(
                    icon = Icons.Outlined.Tune,
                    title = "Saved mobile payments",
                    subtitle = savedPaymentSubtitle,
                    onClick = { activeSubPage = AccountSubPage.SAVED_PAYMENT_METHODS },
                    testTag = "settings_saved_payment"
                  )
                }

                // 4. App Preferences, Security & Support Card Group
                SettingsGroupedCard(
                  modifier = Modifier.staggeredEntrance(index = 3)
                ) {
                  SettingsSwitchRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Manage notifications",
                    checked = notificationsEnabled,
                    onCheckedChange = { enabled ->
                      notificationsEnabled = enabled
                      UserSessionManager.setNotificationsEnabled(context, enabled)
                      if (!enabled) {
                        NotificationHelper.cancelAllNotifications(context)
                      }
                    },
                    switchTestTag = "notifications_switch"
                  )
                  HorizontalDivider(color = CartDividerSubtle)
                  SettingsNavRow(
                    icon = Icons.Outlined.Shield,
                    title = "Privacy",
                    onClick = { activeSubPage = AccountSubPage.PRIVACY },
                    testTag = "settings_privacy"
                  )
                  HorizontalDivider(color = CartDividerSubtle)
                  SettingsNavRow(
                    icon = Icons.Outlined.Lock,
                    title = "Login & security",
                    onClick = { activeSubPage = AccountSubPage.LOGIN_AND_SECURITY },
                    testTag = "settings_security"
                  )
                  HorizontalDivider(color = CartDividerSubtle)
                  SettingsNavRow(
                    icon = Icons.Outlined.Lightbulb,
                    title = "FAQ",
                    onClick = { activeSubPage = AccountSubPage.HELP_SUPPORT },
                    testTag = "settings_help_button"
                  )
                  HorizontalDivider(color = CartDividerSubtle)
                  SettingsNavRow(
                    icon = Icons.Outlined.SentimentDissatisfied,
                    title = "Report a bug",
                    onClick = { activeSubPage = AccountSubPage.REPORT_BUG },
                    testTag = "settings_report_bug"
                  )
                }

                // 5. Log out Row (when signed in)
                if (isLoggedIn) {
                  Surface(
                    onClick = { showLogoutDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    color = SurfacePure,
                    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
                    modifier = Modifier
                      .fillMaxWidth()
                      .staggeredEntrance(index = 4)
                      .testTag("logout_button")
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                          .size(34.dp)
                          .clip(RoundedCornerShape(10.dp))
                          .background(Color(0xFFFFF1F2))
                      ) {
                        Icon(
                          imageVector = Icons.AutoMirrored.Filled.Logout,
                          contentDescription = "Log out",
                          tint = Color(0xFFE11D48),
                          modifier = Modifier.size(17.dp)
                        )
                      }
                      Text(
                        text = "Log out",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFE11D48)
                      )
                    }
                  }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Column(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalAlignment = Alignment.CenterHorizontally
                ) {
                  Text(
                    text = "Peter Chapati",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = CartInkPrimary,
                    letterSpacing = 0.8.sp
                  )
                  Text(
                    text = "Version 1.0.0",
                    fontSize = 11.sp,
                    color = CartMutedLabel,
                    modifier = Modifier.padding(top = 2.dp)
                  )
                }
              }
            }
          }
        }

        if (showLogoutDialog) {
          AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Log out", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to log out of Peter Chapati?", fontSize = 14.sp) },
            confirmButton = {
              Button(
                onClick = {
                  showLogoutDialog = false
                  onLogout()
                },
                colors = ButtonDefaults.buttonColors(containerColor = CartInkPrimary),
                modifier = Modifier.testTag("confirm_logout_button")
              ) {
                Text("Log out", color = SurfacePure)
              }
            },
            dismissButton = {
              TextButton(onClick = { showLogoutDialog = false }) {
                Text("Cancel", color = CartMutedLabel)
              }
            }
          )
        }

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

      AnimatedVisibility(
        visible = showModePicker && canSwitchModes,
        enter = fadeIn(animationSpec = tween(180)),
        exit = fadeOut(animationSpec = tween(150))
      ) {
        ModeSwitchBlurOverlay(
          authorizedRole = normalizedOpsRole ?: UserSessionManager.ROLE_CUSTOMER,
          currentActiveMode = UserSessionManager.ROLE_CUSTOMER,
          onSelectMode = { targetMode ->
            showModePicker = false
            if (targetMode == UserSessionManager.ROLE_ADMIN && normalizedOpsRole == UserSessionManager.ROLE_ADMIN) {
              onSwitchBackToOperationsRole()
            }
          },
          onDismiss = { showModePicker = false }
        )
      }
    }
  }
}
