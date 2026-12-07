package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.StorefrontConfigRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.BusinessSettingsRepository
import com.example.ui.components.AppPullToRefreshBox
import com.example.ui.components.BrandedWelcomeHeader
import com.example.ui.components.ModeSwitchBlurOverlay
import com.example.ui.components.RevolvingModeChangeButton
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.components.verifiedBadgeContentDescription
import com.example.ui.components.verifiedBadgeForRole
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DeveloperNavTab(val label: String, val icon: ImageVector) {
  HOME("Analytics", Icons.Outlined.Home),
  MENUS("Menus", Icons.Outlined.RestaurantMenu),
  BANNERS("Banners", Icons.Outlined.ViewCarousel),
  SETTINGS("Settings", Icons.Outlined.Settings)
}

enum class DeveloperSettingsSection {
  TEAM_ROLES,
  NOTIFICATIONS,
  DELIVERY
}

/**
 * Dedicated Developer mode portal for Peter Chapati:
 * - Analytics (same revenue & growth overview)
 * - Menus & product images editor
 * - Banners & banner images editor
 * - Settings: Team Role Assignment (Staff / Developer), Customer Pop-up Notifications, Delivery Pricing, Sign Out.
 */
@Composable
fun DeveloperDashboardScreen(
  onSignOut: () -> Unit = {},
  onSwitchToStaff: () -> Unit = {},
  onSwitchToCustomer: () -> Unit = {},
  skipRepositoryInitForTest: Boolean = false,
  initialTab: DeveloperNavTab = DeveloperNavTab.HOME,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
  var showModePicker by remember { mutableStateOf(false) }
  var isRefreshing by remember { mutableStateOf(false) }
  val modePickerBlurRadius by animateDpAsState(
    targetValue = if (showModePicker) 20.dp else 0.dp,
    animationSpec = tween(durationMillis = 200),
    label = "developer_mode_blur"
  )

  val liveOrders by OrderRepository.activeOrdersFlow.collectAsState()
  val pastOrders by OrderRepository.pastOrdersFlow.collectAsState()
  val menuItems by MenuRepository.menuItemsFlow.collectAsState()
  val banners by StorefrontConfigRepository.promoBannersFlow.collectAsState()
  val activeAnnouncement by StorefrontConfigRepository.activeAnnouncementFlow.collectAsState()

  LaunchedEffect(skipRepositoryInitForTest) {
    withContext(Dispatchers.IO) {
      StorefrontConfigRepository.initLocalCacheIfNeeded(context)
    }
    if (!skipRepositoryInitForTest) {
      OrderRepository.initIfNeeded(context)
      MenuRepository.startRealtimeSync(context)
      StorefrontConfigRepository.startRealtimeSync(context)
    }
  }

  fun triggerDeveloperRefresh() {
    if (isRefreshing) return
    isRefreshing = true
    coroutineScope.launch {
      val startMs = System.currentTimeMillis()
      try {
        if (!skipRepositoryInitForTest) {
          when (selectedTab) {
            DeveloperNavTab.HOME -> OrderRepository.refreshFromServer(context)
            DeveloperNavTab.MENUS -> MenuRepository.refreshMenuFromFirestore(context, force = true)
            DeveloperNavTab.BANNERS -> {
              MenuRepository.refreshMenuFromFirestore(context, force = true)
              StorefrontConfigRepository.refreshFromServer(context)
            }
            DeveloperNavTab.SETTINGS -> {
              BusinessSettingsRepository(context).getBusinessSettings(forceRefresh = true)
              StorefrontConfigRepository.refreshFromServer(context)
            }
          }
        }
        val elapsed = System.currentTimeMillis() - startMs
        if (elapsed < 380L) {
          delay(380L - elapsed)
        }
      } finally {
        isRefreshing = false
      }
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .testTag("developer_dashboard_root")
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .then(if (modePickerBlurRadius > 0.dp) Modifier.blur(modePickerBlurRadius) else Modifier)
        .testTag("developer_blur_container")
    ) {
    AppPullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = ::triggerDeveloperRefresh,
      testTag = "developer_pull_to_refresh",
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(bottom = 80.dp)
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
        ) {
          DeveloperTopHeader(onProfileClick = { selectedTab = DeveloperNavTab.SETTINGS })
        }

        val tabStateHolder = rememberSaveableStateHolder()
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
        ) {
          Crossfade(
            targetState = selectedTab,
            animationSpec = tween(150),
            label = "developer_tab_crossfade"
          ) { tab ->
            tabStateHolder.SaveableStateProvider(tab) {
              when (tab) {
                DeveloperNavTab.HOME -> {
                  AdminHomeSection(
                    activeOrders = liveOrders,
                    pastOrders = pastOrders
                  )
                }

                DeveloperNavTab.MENUS -> {
                  val menusScrollState = rememberScrollState()
                  ScrollRevealContainer(scrollState = menusScrollState) { viewportModifier ->
                    Column(
                      modifier = Modifier
                        .fillMaxSize()
                        .then(viewportModifier)
                        .verticalScroll(menusScrollState)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag("developer_menus_tab"),
                      verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(index = 0),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = "Menus & Product Images",
                          fontSize = 18.sp,
                          fontWeight = FontWeight.Bold,
                          color = TextOnSurface
                        )
                        Text(
                          text = "Add or update menu items, pricing, descriptions, and product photos.",
                          fontSize = 12.sp,
                          color = TextSubdued
                        )
                      }
                      Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = BrandBlue.copy(alpha = 0.1f)
                      ) {
                        Text(
                          text = "${menuItems.size} items",
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Bold,
                          color = BrandBlue,
                          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                      }
                    }

                    AdminProductSettingsSection()
                    }
                  }
                }

                DeveloperNavTab.BANNERS -> {
                  val bannersScrollState = rememberScrollState()
                  ScrollRevealContainer(scrollState = bannersScrollState) { viewportModifier ->
                    Column(
                      modifier = Modifier
                        .fillMaxSize()
                        .then(viewportModifier)
                        .verticalScroll(bannersScrollState)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag("developer_banners_tab"),
                      verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(index = 0),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = "Storefront Banners",
                          fontSize = 18.sp,
                          fontWeight = FontWeight.Bold,
                          color = TextOnSurface
                        )
                        Text(
                          text = "Add or edit featured promotional banners and banner photos.",
                          fontSize = 12.sp,
                          color = TextSubdued
                        )
                      }
                      Surface(
                        shape = RoundedCornerShape(9999.dp),
                        color = BrandBlue.copy(alpha = 0.1f)
                      ) {
                        Text(
                          text = "${banners.size} banners",
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Bold,
                          color = BrandBlue,
                          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                      }
                    }

                    AdminBannerSettingsSection()
                    }
                  }
                }

                DeveloperNavTab.SETTINGS -> {
                  DeveloperSettingsTab(
                    isAnnouncementLive = activeAnnouncement?.isActive == true,
                    onSignOut = onSignOut,
                    onOpenModePicker = { showModePicker = true },
                    skipRepositoryInitForTest = skipRepositoryInitForTest
                  )
                }
              }
            }
          }
        }
      }
    }

    DeveloperFloatingBottomBar(
      selectedTab = selectedTab,
      onSelectTab = { selectedTab = it },
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(horizontal = 14.dp, vertical = 12.dp)
    )
    }

    AnimatedVisibility(
      visible = showModePicker,
      enter = fadeIn(animationSpec = tween(180)),
      exit = fadeOut(animationSpec = tween(150))
    ) {
      ModeSwitchBlurOverlay(
        authorizedRole = UserSessionManager.ROLE_DEVELOPER,
        currentActiveMode = UserSessionManager.ROLE_DEVELOPER,
        onSelectMode = { targetMode ->
          showModePicker = false
          when (targetMode) {
            UserSessionManager.ROLE_STAFF -> onSwitchToStaff()
            UserSessionManager.ROLE_CUSTOMER -> onSwitchToCustomer()
            else -> Unit
          }
        },
        onDismiss = { showModePicker = false }
      )
    }
  }
}

@Composable
private fun DeveloperTopHeader(
  onProfileClick: () -> Unit = {}
) {
  val context = LocalContext.current
  val currentUser = remember {
    try {
      AuthRepository.getCurrentUser()
    } catch (_: Exception) {
      null
    }
  }
  val displayName = remember(currentUser) {
    UserSessionManager.getCustomerName(context, "")
      .takeIf { it.isNotBlank() && it != "Valued Customer" }
      ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
      ?: UserSessionManager.getCustomerEmail(context, "")
        .substringBefore("@")
        .takeIf { it.isNotBlank() }
      ?: "Developer"
  }
  val photoUrl = remember(currentUser) {
    UserSessionManager.getUserPhotoUrl(context)
      ?: currentUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
  }

  BrandedWelcomeHeader(
    userName = displayName,
    userPhotoUrl = photoUrl,
    onAvatarClick = onProfileClick,
    cardTestTag = "developer_profile_header",
    avatarTestTag = "developer_header_user_avatar",
    usernameTestTag = "developer_header_username",
    badgeTestTag = "developer_verified_badge",
    badgeDrawableRes = com.example.R.drawable.ic_verified_badge_gold,
    trailingActions = {
      Surface(
        shape = RoundedCornerShape(9999.dp),
        color = Color(0xFFFEF3C7),
        modifier = Modifier.testTag("developer_role_badge")
      ) {
        Text(
          text = "Developer",
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFFB45309),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
      }
    },
    modifier = Modifier
      .staggeredEntrance(index = 0)
      .padding(horizontal = 20.dp, vertical = 10.dp)
  )
}

@Composable
private fun DeveloperSettingsTab(
  isAnnouncementLive: Boolean,
  onSignOut: () -> Unit,
  onOpenModePicker: () -> Unit = {},
  skipRepositoryInitForTest: Boolean = false
) {
  val context = LocalContext.current
  val currentUser = remember {
    try {
      AuthRepository.getCurrentUser()
    } catch (_: Exception) {
      null
    }
  }
  val developerName = remember(currentUser) {
    UserSessionManager.getCustomerName(context, "")
      .takeIf { it.isNotBlank() && it != "Valued Customer" }
      ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
      ?: UserSessionManager.getCustomerEmail(context, "")
        .substringBefore("@")
        .takeIf { it.isNotBlank() }
      ?: "Developer"
  }
  val developerEmail = remember(currentUser) {
    UserSessionManager.getCustomerEmail(context, "")
      .takeIf { it.isNotBlank() }
      ?: currentUser?.email.orEmpty()
  }
  var activeSection by remember { mutableStateOf<DeveloperSettingsSection?>(null) }
  var currentDeliveryFee by remember { mutableIntStateOf(OrderRepository.getFixedDeliveryFee(context)) }

  LaunchedEffect(skipRepositoryInitForTest) {
    StorefrontConfigRepository.initLocalCacheIfNeeded(context)
    if (skipRepositoryInitForTest) return@LaunchedEffect
    StorefrontConfigRepository.startRealtimeSync(context)
    try {
      BusinessSettingsRepository(context).getBusinessSettings().onSuccess { settings ->
        val remoteFee = settings.deliveryPricing.baseDeliveryFee?.toInt()
        if (remoteFee != null && remoteFee >= 0) {
          currentDeliveryFee = remoteFee
          UserSessionManager.setDeliveryFeePref(context, remoteFee)
        }
      }
    } catch (_: Exception) {
      // Keep local cached fee when offline
    }
  }

  if (activeSection != null) {
    BackHandler {
      activeSection = null
    }
  }

  val devSettingsScrollState = rememberScrollState()
  ScrollRevealContainer(scrollState = devSettingsScrollState) { viewportModifier ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .then(viewportModifier)
        .verticalScroll(devSettingsScrollState)
        .padding(horizontal = 20.dp, vertical = 14.dp)
        .testTag("developer_settings_tab"),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
    when (activeSection) {
      null -> {
        Text(
          text = "Developer Settings",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface,
          modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "dev_settings_hub")
        )
        Text(
          text = "Manage team roles, delivery fees, and customer pop-up notifications.",
          fontSize = 12.5.sp,
          color = TextSubdued,
          modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "dev_settings_hub")
        )

        val devBadgeRes = verifiedBadgeForRole(UserSessionManager.ROLE_DEVELOPER)
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
          modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index = 1, triggerKey = "dev_settings_hub")
            .testTag("developer_account_card")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.weight(1f)
            ) {
              Icon(
                imageVector = Icons.Default.Badge,
                contentDescription = null,
                tint = BrandBlue,
                modifier = Modifier.size(24.dp)
              )
              Column(modifier = Modifier.weight(1f)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Text(
                    text = developerName,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                      .weight(1f, fill = false)
                      .testTag("developer_settings_username")
                  )
                  Image(
                    painter = painterResource(id = devBadgeRes),
                    contentDescription = verifiedBadgeContentDescription(devBadgeRes),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                      .size(17.dp)
                      .testTag("developer_settings_verified_badge")
                  )
                  RevolvingModeChangeButton(
                    onClick = onOpenModePicker
                  )
                }
                if (developerEmail.isNotBlank()) {
                  Text(
                    text = developerEmail,
                    fontSize = 12.sp,
                    color = TextSubdued,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = Color(0xFFFEF3C7)
            ) {
              Text(
                text = "Developer",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFB45309),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
              )
            }
          }
        }

        DeveloperSettingsMenuRow(
          icon = Icons.Default.ManageAccounts,
          title = "Team & Roles",
          subtitle = "Add or remove Staff and Developer accounts",
          badgeText = "Manage",
          onClick = { activeSection = DeveloperSettingsSection.TEAM_ROLES },
          testTag = "developer_settings_item_roles",
          modifier = Modifier.staggeredEntrance(index = 2, triggerKey = "dev_settings_hub")
        )

        DeveloperSettingsMenuRow(
          icon = Icons.Default.NotificationsActive,
          title = "Notification Settings",
          subtitle = "Post pop-up notifications to customers",
          badgeText = if (isAnnouncementLive) "Live" else "Ready",
          badgeHighlight = isAnnouncementLive,
          onClick = { activeSection = DeveloperSettingsSection.NOTIFICATIONS },
          testTag = "admin_settings_item_notifications",
          modifier = Modifier.staggeredEntrance(index = 3, triggerKey = "dev_settings_hub")
        )

        DeveloperSettingsMenuRow(
          icon = Icons.Default.DeliveryDining,
          title = "Delivery Settings",
          subtitle = "Set prices for delivery fees",
          badgeText = if (currentDeliveryFee == 0) "Free" else "TZS $currentDeliveryFee",
          onClick = { activeSection = DeveloperSettingsSection.DELIVERY },
          testTag = "admin_settings_item_delivery",
          modifier = Modifier.staggeredEntrance(index = 4, triggerKey = "dev_settings_hub")
        )

        Spacer(modifier = Modifier.height(6.dp))

        Button(
          onClick = {
            AuthRepository.signOut(context)
            onSignOut()
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFFDC2626)
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index = 5, triggerKey = "dev_settings_hub")
            .height(48.dp)
            .testTag("developer_sign_out_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Logout,
            contentDescription = "Sign Out",
            tint = Color.White,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Sign Out",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }

      DeveloperSettingsSection.TEAM_ROLES -> {
        DeveloperSettingsSubHeader(
          title = "Team & Roles",
          subtitle = "Assign Staff or Developer access by verified email",
          onBack = { activeSection = null }
        )
        DeveloperTeamRolesSection(skipRepositoryInitForTest = skipRepositoryInitForTest)
      }

      DeveloperSettingsSection.NOTIFICATIONS -> {
        DeveloperSettingsSubHeader(
          title = "Notification Settings",
          subtitle = "Post pop-up alerts that appear in front of customers",
          onBack = { activeSection = null }
        )
        AdminNotificationSettingsSection()
      }

      DeveloperSettingsSection.DELIVERY -> {
        DeveloperSettingsSubHeader(
          title = "Delivery Settings",
          subtitle = "Configure delivery fee prices for customer orders",
          onBack = { activeSection = null }
        )
        AdminDeliverySettingsSection(
          currentDeliveryFee = currentDeliveryFee,
          onDeliveryFeeUpdated = { updated -> currentDeliveryFee = updated }
        )
      }
    }
    }
  }
}

@Composable
private fun DeveloperSettingsMenuRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  badgeText: String,
  badgeHighlight: Boolean = false,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 68.dp)
      .testTag(testTag)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(44.dp)
          .background(BrandBlue.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = BrandBlue,
          modifier = Modifier.size(22.dp)
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = title,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )
        Text(
          text = subtitle,
          fontSize = 12.sp,
          color = TextSubdued,
          lineHeight = 16.sp
        )
      }

      Surface(
        shape = RoundedCornerShape(9999.dp),
        color = if (badgeHighlight) Color(0xFFDCFCE7) else SecondaryContainer
      ) {
        Text(
          text = badgeText,
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          color = if (badgeHighlight) Color(0xFF047857) else TextSubdued,
          modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
      }

      Icon(
        imageVector = Icons.Default.ChevronRight,
        contentDescription = "Open $title",
        tint = TextSubdued,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}

@Composable
private fun DeveloperSettingsSubHeader(
  title: String,
  subtitle: String,
  onBack: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    IconButton(
      onClick = onBack,
      modifier = Modifier
        .size(48.dp)
        .testTag("developer_settings_back_button")
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "Back to Developer Settings",
        tint = TextOnSurface
      )
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        fontSize = 17.5.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface
      )
      Text(
        text = subtitle,
        fontSize = 12.sp,
        color = TextSubdued
      )
    }
  }
}

@Composable
private fun DeveloperFloatingBottomBar(
  selectedTab: DeveloperNavTab,
  onSelectTab: (DeveloperNavTab) -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(9999.dp),
    color = SurfacePure.copy(alpha = 0.98f),
    shadowElevation = 10.dp,
    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.06f)),
    modifier = modifier
      .fillMaxWidth()
      .height(64.dp)
      .testTag("developer_floating_bottom_bar")
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 8.dp),
      horizontalArrangement = Arrangement.SpaceAround,
      verticalAlignment = Alignment.CenterVertically
    ) {
      DeveloperNavTab.entries.forEach { tab ->
        val isSelected = selectedTab == tab
        if (isSelected) {
          Surface(
            onClick = { onSelectTab(tab) },
            shape = RoundedCornerShape(9999.dp),
            color = BrandBlue,
            shadowElevation = 3.dp,
            modifier = Modifier.testTag("developer_nav_${tab.name.lowercase()}_active")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = SurfacePure,
                modifier = Modifier.size(18.dp)
              )
              Text(
                text = tab.label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = SurfacePure,
                maxLines = 1,
                softWrap = false
              )
            }
          }
        } else {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .clickable { onSelectTab(tab) }
              .padding(horizontal = 8.dp, vertical = 6.dp)
              .testTag("developer_nav_${tab.name.lowercase()}")
          ) {
            Icon(
              imageVector = tab.icon,
              contentDescription = tab.label,
              tint = TextSubdued,
              modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = tab.label,
              fontSize = 10.sp,
              fontWeight = FontWeight.Medium,
              color = TextSubdued,
              maxLines = 1,
              softWrap = false
            )
          }
        }
      }
    }
  }
}
