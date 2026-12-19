package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.StorefrontConfigRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.BusinessSettingsRepository
import com.example.data.firebase.ErrorContext
import com.example.ui.account.InviteFriendsBannerCard
import com.example.ui.account.InviteFriendsFullPage
import com.example.ui.account.SettingsGroupedCard
import com.example.ui.account.SettingsHeroHeader
import com.example.ui.account.SettingsNavRow
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.components.verifiedBadgeForRole
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CartDividerSubtle
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AdminSettingsSection {
  INVITE_FRIENDS,
  PRODUCTS,
  BANNERS,
  TEAM_ROLES,
  NOTIFICATIONS,
  DELIVERY,
  CONTACT_HELPDESK,
  ORDER_DATABASE
}

/**
 * Unified Admin Settings & Store Management Hub:
 * Matches the customer Settings visual design with hero profile, Invite Friends banner,
 * grouped Store & Operations cards, and mode switching.
 */
@Composable
fun AdminSettingsTab(
  onSignOut: () -> Unit,
  onOpenModePicker: () -> Unit = {},
  onBackToHome: () -> Unit = {},
  initialSection: AdminSettingsSection? = null,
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
  val adminName = remember(currentUser) {
    UserSessionManager.getCustomerName(context, "")
      .takeIf { it.isNotBlank() && it != "Valued Customer" }
      ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
      ?: UserSessionManager.getCustomerEmail(context, "")
        .substringBefore("@")
        .takeIf { it.isNotBlank() }
      ?: "Admin"
  }
  val adminEmail = remember(currentUser) {
    UserSessionManager.getCustomerEmail(context, "")
      .takeIf { it.isNotBlank() }
      ?: currentUser?.email.orEmpty()
  }

  val adminPhotoUrl = remember(currentUser) {
    UserSessionManager.getUserPhotoUrl(context)
      ?: currentUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
  }

  var activeSection by remember(initialSection) { mutableStateOf(initialSection) }
  var currentDeliveryFee by remember { mutableIntStateOf(OrderRepository.getFixedDeliveryFee(context)) }
  val menuItems by MenuRepository.menuItemsFlow.collectAsState()
  val banners by StorefrontConfigRepository.promoBannersFlow.collectAsState()
  val activeAnnouncement by StorefrontConfigRepository.activeAnnouncementFlow.collectAsState()
  val isAnnouncementLive = activeAnnouncement?.isActive == true

  LaunchedEffect(skipRepositoryInitForTest) {
    StorefrontConfigRepository.initLocalCacheIfNeeded(context)
    if (skipRepositoryInitForTest) return@LaunchedEffect
    MenuRepository.startRealtimeSync(context)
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
      // Keep cached fee when offline
    }
  }

  if (activeSection != null) {
    BackHandler {
      activeSection = null
    }
  }

  when (activeSection) {
    AdminSettingsSection.INVITE_FRIENDS -> {
      Box(modifier = Modifier.fillMaxSize().testTag("admin_settings_tab")) {
        InviteFriendsFullPage(
          senderName = adminName,
          onBack = { activeSection = null },
          applySystemBarsPadding = false
        )
      }
      return
    }
    else -> Unit
  }

  val settingsScrollState = rememberScrollState()
  ScrollRevealContainer(scrollState = settingsScrollState) { viewportModifier ->
    if (activeSection == null) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .background(SurfacePure)
          .then(viewportModifier)
          .verticalScroll(settingsScrollState)
          .padding(bottom = 24.dp)
          .testTag("admin_settings_tab")
      ) {
        val badgeRes = verifiedBadgeForRole(UserSessionManager.ROLE_ADMIN)

        SettingsHeroHeader(
          displayName = adminName,
          subtitleText = adminEmail.ifBlank { "Peter Chapati Admin" },
          photoUrl = adminPhotoUrl,
          verifiedBadgeRes = badgeRes,
          showVerifiedBadge = true,
          showBackButton = true,
          onBack = onBackToHome,
          onOpenModePicker = onOpenModePicker,
          trailingRolePill = {
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = CartInkPrimary,
              modifier = Modifier.testTag("admin_settings_role_badge")
            ) {
              Text(
                text = "Admin",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = SurfacePure,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
              )
            }
          },
          heroCardTestTag = "admin_account_card",
          backButtonTestTag = "admin_settings_hub_back_button",
          avatarTestTag = "admin_settings_user_icon",
          nameTestTag = "admin_settings_username",
          subtitleTestTag = "admin_settings_email",
          badgeTestTag = "admin_settings_verified_badge",
          modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "admin_settings_hub")
        )

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          InviteFriendsBannerCard(
            onClick = { activeSection = AdminSettingsSection.INVITE_FRIENDS },
            testTag = "admin_settings_invite_friends",
            modifier = Modifier.staggeredEntrance(index = 1, triggerKey = "admin_settings_hub")
          )

          // Group 1: Catalog, Banners & Delivery
          SettingsGroupedCard(
            modifier = Modifier.staggeredEntrance(index = 2, triggerKey = "admin_settings_hub")
          ) {
            SettingsNavRow(
              icon = Icons.Outlined.RestaurantMenu,
              title = "Menus & Products",
              subtitle = "Add or update items & prices",
              badgeText = "${menuItems.size} items",
              onClick = { activeSection = AdminSettingsSection.PRODUCTS },
              testTag = "admin_settings_item_products"
            )
            HorizontalDivider(color = CartDividerSubtle)
            SettingsNavRow(
              icon = Icons.Outlined.ViewCarousel,
              title = "Storefront Banners",
              subtitle = "Manage promo banners & imagery",
              badgeText = "${banners.size} banners",
              onClick = { activeSection = AdminSettingsSection.BANNERS },
              testTag = "admin_settings_item_banners"
            )
            HorizontalDivider(color = CartDividerSubtle)
            SettingsNavRow(
              icon = Icons.Outlined.DeliveryDining,
              title = "Delivery Settings",
              subtitle = "Set delivery fee prices",
              badgeText = if (currentDeliveryFee == 0) "Free" else "TZS $currentDeliveryFee",
              onClick = { activeSection = AdminSettingsSection.DELIVERY },
              testTag = "admin_settings_item_delivery"
            )
          }

          // Group 2: Team, Notifications, Database, FAQ & Bug Report
          SettingsGroupedCard(
            modifier = Modifier.staggeredEntrance(index = 3, triggerKey = "admin_settings_hub")
          ) {
            SettingsNavRow(
              icon = Icons.Outlined.ManageAccounts,
              title = "Team & Roles",
              subtitle = "Add or remove Admin accounts",
              badgeText = "Manage",
              onClick = { activeSection = AdminSettingsSection.TEAM_ROLES },
              testTag = "admin_settings_item_roles"
            )
            HorizontalDivider(color = CartDividerSubtle)
            SettingsNavRow(
              icon = Icons.Outlined.NotificationsActive,
              title = "Notification Settings",
              subtitle = "Post pop-up notifications to customers",
              badgeText = if (isAnnouncementLive) "Live" else "Ready",
              badgeHighlight = isAnnouncementLive,
              onClick = { activeSection = AdminSettingsSection.NOTIFICATIONS },
              testTag = "admin_settings_item_notifications"
            )
            HorizontalDivider(color = CartDividerSubtle)
            SettingsNavRow(
              icon = Icons.Outlined.SupportAgent,
              title = "Contact & Help Desk",
              subtitle = "Update help desk email & phone",
              badgeText = "Edit",
              onClick = { activeSection = AdminSettingsSection.CONTACT_HELPDESK },
              testTag = "admin_settings_item_contact_helpdesk"
            )
            HorizontalDivider(color = CartDividerSubtle)
            SettingsNavRow(
              icon = Icons.Outlined.DeleteSweep,
              title = "Order Database",
              subtitle = "Clear old orders from database",
              badgeText = "Reset",
              onClick = { activeSection = AdminSettingsSection.ORDER_DATABASE },
              testTag = "admin_settings_item_order_database"
            )
          }

          OutlinedButton(
            onClick = {
              AuthRepository.signOut(context)
              onSignOut()
            },
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = SurfacePure,
              contentColor = ErrorRed
            ),
            border = BorderStroke(1.dp, CartDividerSubtle),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = 4, triggerKey = "admin_settings_hub")
              .height(48.dp)
              .testTag("admin_sign_out_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Logout,
              contentDescription = "Sign Out",
              tint = ErrorRed,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Sign Out",
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              color = ErrorRed
            )
          }

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 4.dp),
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
              text = "Version ${com.example.BuildConfig.VERSION_NAME}",
              fontSize = 11.sp,
              color = CartMutedLabel,
              modifier = Modifier.padding(top = 2.dp)
            )
          }
        }
      }
    } else {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .background(SurfacePure)
          .then(viewportModifier)
          .verticalScroll(settingsScrollState)
          .padding(horizontal = 20.dp, vertical = 14.dp)
          .testTag("admin_settings_tab"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        when (activeSection) {
          AdminSettingsSection.PRODUCTS -> {
            AdminSettingsSubHeader(
              title = "Menus & Products",
              subtitle = "Add or update menu items, pricing, descriptions, and product photos",
              onBack = { activeSection = null }
            )
            AdminProductSettingsSection()
          }

          AdminSettingsSection.BANNERS -> {
            AdminSettingsSubHeader(
              title = "Storefront Banners",
              subtitle = "Add or edit featured promotional banners and banner photos",
              onBack = { activeSection = null }
            )
            AdminBannerSettingsSection()
          }

          AdminSettingsSection.TEAM_ROLES -> {
            AdminSettingsSubHeader(
              title = "Team & Roles",
              subtitle = "Assign Admin access by verified email",
              onBack = { activeSection = null }
            )
            DeveloperTeamRolesSection(skipRepositoryInitForTest = skipRepositoryInitForTest)
          }

          AdminSettingsSection.NOTIFICATIONS -> {
            AdminSettingsSubHeader(
              title = "Notification Settings",
              subtitle = "Post pop-up alerts that appear in front of customers",
              onBack = { activeSection = null }
            )
            AdminNotificationSettingsSection()
          }

          AdminSettingsSection.DELIVERY -> {
            AdminSettingsSubHeader(
              title = "Delivery Settings",
              subtitle = "Configure delivery fee prices for customer orders",
              onBack = { activeSection = null }
            )
            AdminDeliverySettingsSection(
              currentDeliveryFee = currentDeliveryFee,
              onDeliveryFeeUpdated = { updated -> currentDeliveryFee = updated }
            )
          }

          AdminSettingsSection.CONTACT_HELPDESK -> {
            AdminSettingsSubHeader(
              title = "Contact & Help Desk",
              subtitle = "Set the email and phone number customers use for support",
              onBack = { activeSection = null }
            )
            AdminContactHelpDeskSection()
          }

          AdminSettingsSection.ORDER_DATABASE -> {
            AdminSettingsSubHeader(
              title = "Order Database",
              subtitle = "Remove all existing orders from the database",
              onBack = { activeSection = null }
            )
            AdminOrderDatabaseSection(skipRepositoryInitForTest = skipRepositoryInitForTest)
          }

          else -> Unit
        }
      }
    }
  }
}

@Composable
private fun AdminSettingsSubHeader(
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
        .testTag("admin_settings_back_button")
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
        contentDescription = "Back to Admin Settings",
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
internal fun AdminDeliverySettingsSection(
  currentDeliveryFee: Int,
  onDeliveryFeeUpdated: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  var customFeeInput by remember(currentDeliveryFee) { mutableStateOf(currentDeliveryFee.toString()) }
  var feeSavedConfirmation by remember { mutableStateOf(false) }

  LaunchedEffect(feeSavedConfirmation) {
    if (feeSavedConfirmation) {
      delay(2500L)
      feeSavedConfirmation = false
    }
  }

  fun applyDeliveryFee(feeTzs: Int) {
    val sanitized = if (feeTzs < 0) 0 else feeTzs
    onDeliveryFeeUpdated(sanitized)
    customFeeInput = sanitized.toString()
    OrderRepository.setFixedDeliveryFee(context, sanitized)
    feeSavedConfirmation = true
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, CartDividerSubtle),
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_delivery_pricing_card")
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(Icons.Default.DeliveryDining, contentDescription = null, tint = CartInkPrimary, modifier = Modifier.size(22.dp))
          Text(
            text = "Fixed Delivery Fee",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary
          )
        }

        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = SecondaryContainer
        ) {
          Text(
            text = if (currentDeliveryFee == 0) "0 TZS (Free)" else "TZS $currentDeliveryFee",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        listOf(0, 1000, 1500, 2000).forEach { fee ->
          val isSelected = currentDeliveryFee == fee
          Surface(
            onClick = { applyDeliveryFee(fee) },
            shape = RoundedCornerShape(9999.dp),
            color = if (isSelected) CartInkPrimary else SecondaryContainer,
            modifier = Modifier.weight(1f)
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(vertical = 8.dp)
            ) {
              Text(
                text = if (fee == 0) "Free" else "${fee / 1000}k",
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) SurfacePure else CartInkPrimary
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = customFeeInput,
          onValueChange = { input ->
            if (input.all { it.isDigit() }) {
              customFeeInput = input
            }
          },
          placeholder = { Text("0 TZS", fontSize = 13.sp) },
          prefix = { Text("TZS ", fontSize = 13.sp, fontWeight = FontWeight.Bold) },
          singleLine = true,
          modifier = Modifier
            .weight(1f)
            .testTag("custom_delivery_fee_input"),
          shape = RoundedCornerShape(10.dp)
        )

        Button(
          onClick = { applyDeliveryFee(customFeeInput.toIntOrNull() ?: 0) },
          colors = ButtonDefaults.buttonColors(containerColor = CartInkPrimary),
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("save_delivery_fee_button")
        ) {
          Text("Save", fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
      }

      if (feeSavedConfirmation) {
        Text(
          text = "Delivery fee saved",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = CartInkPrimary,
          modifier = Modifier.testTag("delivery_fee_saved_confirmation")
        )
      }
    }
  }
}

@Composable
internal fun AdminOrderDatabaseSection(
  skipRepositoryInitForTest: Boolean = false,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val activeOrders by OrderRepository.activeOrdersFlow.collectAsState()
  val pastOrders by OrderRepository.pastOrdersFlow.collectAsState()
  val cancelledOrders by OrderRepository.cancelledOrdersFlow.collectAsState()
  val totalStoredCount = activeOrders.size + pastOrders.size + cancelledOrders.size

  var showConfirmDialog by remember { mutableStateOf(false) }
  var isClearing by remember { mutableStateOf(false) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, CartDividerSubtle),
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_order_database_card")
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(
          imageVector = Icons.Default.DeleteSweep,
          contentDescription = null,
          tint = CartInkPrimary,
          modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Clear All Existing Orders",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = "Deletes all stored orders (including legacy ORDC orders) so only new sequential #0001+ orders appear.",
            fontSize = 12.sp,
            color = TextSubdued,
            lineHeight = 16.sp
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = SecondaryContainer,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Loaded Orders in Database",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextOnSurface
          )
          Text(
            text = "$totalStoredCount orders",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = BrandBlue,
            modifier = Modifier.testTag("admin_order_database_count")
          )
        }
      }

      Button(
        onClick = { showConfirmDialog = true },
        enabled = !isClearing,
        colors = ButtonDefaults.buttonColors(containerColor = CartInkPrimary),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("admin_clear_all_orders_button")
      ) {
        if (isClearing) {
          CircularProgressIndicator(
            color = Color.White,
            strokeWidth = 2.dp,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Clearing Orders...", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
        } else {
          Icon(
            imageVector = Icons.Default.DeleteSweep,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text("Clear All Orders", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
      }

      if (statusMessage != null) {
        Text(
          text = statusMessage!!,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = CartInkPrimary,
          modifier = Modifier.testTag("admin_clear_orders_confirmation")
        )
      }

      if (errorMessage != null) {
        Text(
          text = errorMessage!!,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFF4B5563),
          modifier = Modifier.testTag("admin_clear_orders_error")
        )
      }
    }
  }

  if (showConfirmDialog) {
    AlertDialog(
      onDismissRequest = { if (!isClearing) showConfirmDialog = false },
      title = {
        Text(
          text = "Clear All Orders?",
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )
      },
      text = {
        Text(
          text = "This will permanently delete all existing orders from Cloud Firestore so only new sequential orders (#0002, #0003, ...) appear.",
          fontSize = 13.5.sp,
          color = TextSubdued
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showConfirmDialog = false
            isClearing = true
            statusMessage = null
            errorMessage = null
            scope.launch {
              val result = OrderRepository.clearAllOrdersAsAdmin(
                context = context,
                skipFirestoreForTest = skipRepositoryInitForTest
              )
              isClearing = false
              result.onSuccess { count ->
                statusMessage = if (count > 0) {
                  "Cleared $count order(s) from the database."
                } else {
                  "All orders cleared from the database."
                }
              }.onFailure { err ->
                errorMessage = err.message ?: "Failed to clear orders from the database."
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = CartInkPrimary),
          modifier = Modifier.testTag("confirm_clear_all_orders_button")
        ) {
          Text("Delete All Orders", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = { showConfirmDialog = false },
          modifier = Modifier.testTag("cancel_clear_all_orders_button")
        ) {
          Text("Cancel", color = TextOnSurface)
        }
      },
      modifier = Modifier.testTag("clear_all_orders_confirm_dialog")
    )
  }
}

@Composable
internal fun AdminContactHelpDeskSection(
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val liveContact by StorefrontConfigRepository.contactInfoFlow.collectAsState()

  var emailInput by remember(liveContact.supportEmail) { mutableStateOf(liveContact.supportEmail) }
  var phoneInput by remember(liveContact.supportPhone) { mutableStateOf(liveContact.supportPhone) }
  var isSaving by remember { mutableStateOf(false) }
  var savedConfirmation by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(savedConfirmation) {
    if (savedConfirmation) {
      delay(2500L)
      savedConfirmation = false
    }
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = 0.dp,
    border = BorderStroke(1.dp, CartDividerSubtle),
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_contact_helpdesk_card")
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.SupportAgent,
          contentDescription = null,
          tint = CartInkPrimary,
          modifier = Modifier.size(22.dp)
        )
        Text(
          text = "Customer Support Contact",
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary
        )
      }

      OutlinedTextField(
        value = emailInput,
        onValueChange = {
          emailInput = it
          errorText = null
          savedConfirmation = false
        },
        label = { Text("Help Desk Email") },
        placeholder = { Text("support@peterchapati.co.tz") },
        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = TextSubdued) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = CartInkPrimary,
          unfocusedBorderColor = CartDividerSubtle
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("admin_contact_email_input")
      )

      OutlinedTextField(
        value = phoneInput,
        onValueChange = {
          phoneInput = it
          errorText = null
          savedConfirmation = false
        },
        label = { Text("Help Desk Phone") },
        placeholder = { Text("+255 754 000 111") },
        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = TextSubdued) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = CartInkPrimary,
          unfocusedBorderColor = CartDividerSubtle
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("admin_contact_phone_input")
      )

      if (!errorText.isNullOrBlank()) {
        Text(
          text = errorText!!,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = ErrorRed,
          modifier = Modifier.testTag("admin_contact_error")
        )
      }

      if (savedConfirmation) {
        Text(
          text = "Contact details saved",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = CartInkPrimary,
          modifier = Modifier.testTag("admin_contact_saved_confirmation")
        )
      }

      Button(
        enabled = !isSaving,
        onClick = {
          isSaving = true
          errorText = null
          savedConfirmation = false
          scope.launch {
            val result = StorefrontConfigRepository.saveContactInfo(
              context = context,
              supportEmail = emailInput,
              supportPhone = phoneInput
            )
            isSaving = false
            result.onSuccess { updated ->
              emailInput = updated.supportEmail
              phoneInput = updated.supportPhone
              savedConfirmation = true
            }.onFailure { err ->
              errorText = err.message
                ?: AppErrorMapper.fromThrowable(err, ErrorContext.GENERAL).message
            }
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = CartInkPrimary),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("save_admin_contact_button")
      ) {
        if (isSaving) {
          CircularProgressIndicator(
            color = Color.White,
            strokeWidth = 2.dp,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
          text = if (isSaving) "Saving..." else "Save Contact Details",
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }
    }
  }
}
