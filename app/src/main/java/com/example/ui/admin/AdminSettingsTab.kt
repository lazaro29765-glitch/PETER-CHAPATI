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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.ui.components.RevolvingModeChangeButton
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.components.verifiedBadgeContentDescription
import com.example.ui.components.verifiedBadgeForRole
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AdminSettingsSection {
  PRODUCTS,
  BANNERS,
  TEAM_ROLES,
  NOTIFICATIONS,
  DELIVERY,
  ORDER_DATABASE
}

/**
 * Unified Admin Settings & Store Management Hub:
 * Combines account controls & mode switching (Admin / Customer) with
 * Menus & Products, Storefront Banners, Team & Roles, Customer Pop-up Notifications,
 * and Delivery Fee pricing.
 */
@Composable
fun AdminSettingsTab(
  onSignOut: () -> Unit,
  onOpenModePicker: () -> Unit = {},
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

  val settingsScrollState = rememberScrollState()
  ScrollRevealContainer(scrollState = settingsScrollState) { viewportModifier ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .then(viewportModifier)
        .verticalScroll(settingsScrollState)
        .padding(horizontal = 20.dp, vertical = 14.dp)
        .testTag("admin_settings_tab"),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      when (activeSection) {
        null -> {
          Text(
            text = "Admin Settings",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "admin_settings_hub")
          )
          Text(
            text = "Manage store menus, banners, team access, alerts, and delivery fees.",
            fontSize = 12.5.sp,
            color = TextSubdued,
            modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "admin_settings_hub")
          )

          val badgeRes = verifiedBadgeForRole(UserSessionManager.ROLE_ADMIN)

          Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurfacePure,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = 1, triggerKey = "admin_settings_hub")
              .testTag("admin_account_card")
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
                      text = adminName,
                      fontSize = 15.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = TextOnSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier
                        .weight(1f, fill = false)
                        .testTag("admin_settings_username")
                    )
                    Image(
                      painter = painterResource(id = badgeRes),
                      contentDescription = verifiedBadgeContentDescription(badgeRes),
                      contentScale = ContentScale.Fit,
                      modifier = Modifier
                        .size(17.dp)
                        .testTag("admin_settings_verified_badge")
                    )
                    RevolvingModeChangeButton(
                      onClick = onOpenModePicker
                    )
                  }
                  if (adminEmail.isNotBlank()) {
                    Text(
                      text = adminEmail,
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
                color = Color(0xFFFEF3C7),
                modifier = Modifier.testTag("admin_settings_role_badge")
              ) {
                Text(
                  text = "Admin",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFFB45309),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
              }
            }
          }

          AdminSettingsMenuRow(
            icon = Icons.Default.RestaurantMenu,
            title = "Menus & Products",
            subtitle = "Add or update items, prices & product photos",
            badgeText = "${menuItems.size} items",
            onClick = { activeSection = AdminSettingsSection.PRODUCTS },
            testTag = "admin_settings_item_products",
            modifier = Modifier.staggeredEntrance(index = 2, triggerKey = "admin_settings_hub")
          )

          AdminSettingsMenuRow(
            icon = Icons.Default.ViewCarousel,
            title = "Storefront Banners",
            subtitle = "Manage promo banners & featured imagery",
            badgeText = "${banners.size} banners",
            onClick = { activeSection = AdminSettingsSection.BANNERS },
            testTag = "admin_settings_item_banners",
            modifier = Modifier.staggeredEntrance(index = 3, triggerKey = "admin_settings_hub")
          )

          AdminSettingsMenuRow(
            icon = Icons.Default.ManageAccounts,
            title = "Team & Roles",
            subtitle = "Add or remove Admin accounts",
            badgeText = "Manage",
            onClick = { activeSection = AdminSettingsSection.TEAM_ROLES },
            testTag = "admin_settings_item_roles",
            modifier = Modifier.staggeredEntrance(index = 4, triggerKey = "admin_settings_hub")
          )

          AdminSettingsMenuRow(
            icon = Icons.Default.NotificationsActive,
            title = "Notification Settings",
            subtitle = "Post pop-up notifications to customers",
            badgeText = if (isAnnouncementLive) "Live" else "Ready",
            badgeHighlight = isAnnouncementLive,
            onClick = { activeSection = AdminSettingsSection.NOTIFICATIONS },
            testTag = "admin_settings_item_notifications",
            modifier = Modifier.staggeredEntrance(index = 5, triggerKey = "admin_settings_hub")
          )

          AdminSettingsMenuRow(
            icon = Icons.Default.DeliveryDining,
            title = "Delivery Settings",
            subtitle = "Set prices for delivery fees",
            badgeText = if (currentDeliveryFee == 0) "Free" else "TZS $currentDeliveryFee",
            onClick = { activeSection = AdminSettingsSection.DELIVERY },
            testTag = "admin_settings_item_delivery",
            modifier = Modifier.staggeredEntrance(index = 6, triggerKey = "admin_settings_hub")
          )

          AdminSettingsMenuRow(
            icon = Icons.Default.DeleteSweep,
            title = "Order Database",
            subtitle = "Clear old or legacy orders from database",
            badgeText = "Reset",
            onClick = { activeSection = AdminSettingsSection.ORDER_DATABASE },
            testTag = "admin_settings_item_order_database",
            modifier = Modifier.staggeredEntrance(index = 7, triggerKey = "admin_settings_hub")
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
              .staggeredEntrance(index = 7, triggerKey = "admin_settings_hub")
              .height(48.dp)
              .testTag("admin_sign_out_button")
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

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Text(
              text = "Peter Chapati",
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF047857),
              letterSpacing = 1.sp
            )
            Text(
              text = "Version 1.0.0",
              fontSize = 11.sp,
              color = TextSubdued,
              modifier = Modifier.padding(top = 2.dp)
            )
          }
        }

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

        AdminSettingsSection.ORDER_DATABASE -> {
          AdminSettingsSubHeader(
            title = "Order Database",
            subtitle = "Remove all existing orders from the database",
            onBack = { activeSection = null }
          )
          AdminOrderDatabaseSection(skipRepositoryInitForTest = skipRepositoryInitForTest)
        }
      }
    }
  }
}

@Composable
private fun AdminSettingsMenuRow(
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
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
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
          Icon(Icons.Default.DeliveryDining, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(22.dp))
          Text(
            text = "Fixed Delivery Fee",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = if (currentDeliveryFee == 0) Color(0xFFECFDF5) else BrandBlue.copy(alpha = 0.1f)
        ) {
          Text(
            text = if (currentDeliveryFee == 0) "0 TZS (Free)" else "TZS $currentDeliveryFee",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (currentDeliveryFee == 0) Color(0xFF047857) else BrandBlue,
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
            color = if (isSelected) BrandBlue else SecondaryContainer,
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
                color = if (isSelected) SurfacePure else TextOnSurface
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
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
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
          color = Color(0xFF047857),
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
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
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
          tint = Color(0xFFDC2626),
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
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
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
          color = Color(0xFF047857),
          modifier = Modifier.testTag("admin_clear_orders_confirmation")
        )
      }

      if (errorMessage != null) {
        Text(
          text = errorMessage!!,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFFDC2626),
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
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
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
