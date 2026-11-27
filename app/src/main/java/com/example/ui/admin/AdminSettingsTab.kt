package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.StorefrontConfigRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.BusinessSettingsRepository
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.delay

enum class AdminSettingsSection {
  PRODUCTS,
  DELIVERY,
  BANNERS,
  NOTIFICATIONS
}

@Composable
fun AdminSettingsTab(
  onSignOut: () -> Unit,
  skipRepositoryInitForTest: Boolean = false
) {
  val context = LocalContext.current
  val menuItems by MenuRepository.menuItemsFlow.collectAsState()
  val banners by StorefrontConfigRepository.promoBannersFlow.collectAsState()
  val activeAnnouncement by StorefrontConfigRepository.activeAnnouncementFlow.collectAsState()

  var activeSection by remember { mutableStateOf<AdminSettingsSection?>(null) }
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
      // Retain cached local delivery fee if Firestore is offline or uninitialized in tests
    }
  }

  if (activeSection != null) {
    BackHandler {
      activeSection = null
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    when (activeSection) {
      null -> {
        Text(
          text = "Settings",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface,
          modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "settings_hub")
        )
        Text(
          text = "Manage products, delivery fees, customer banners, and pop-up notifications.",
          fontSize = 12.5.sp,
          color = TextSubdued,
          modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "settings_hub")
        )

        AdminSettingsMenuRow(
          icon = Icons.Default.RestaurantMenu,
          title = "Product Settings",
          subtitle = "Set product images, names & prices",
          badgeText = "${menuItems.size} items",
          onClick = { activeSection = AdminSettingsSection.PRODUCTS },
          testTag = "admin_settings_item_products",
          modifier = Modifier.staggeredEntrance(index = 1, triggerKey = "settings_hub")
        )

        AdminSettingsMenuRow(
          icon = Icons.Default.DeliveryDining,
          title = "Delivery Settings",
          subtitle = "Set prices for delivery fees",
          badgeText = if (currentDeliveryFee == 0) "Free" else "TZS $currentDeliveryFee",
          onClick = { activeSection = AdminSettingsSection.DELIVERY },
          testTag = "admin_settings_item_delivery",
          modifier = Modifier.staggeredEntrance(index = 2, triggerKey = "settings_hub")
        )

        AdminSettingsMenuRow(
          icon = Icons.Default.ViewCarousel,
          title = "Banner Settings",
          subtitle = "Customize featured banners in customer app",
          badgeText = "${banners.size} banners",
          onClick = { activeSection = AdminSettingsSection.BANNERS },
          testTag = "admin_settings_item_banners",
          modifier = Modifier.staggeredEntrance(index = 3, triggerKey = "settings_hub")
        )

        AdminSettingsMenuRow(
          icon = Icons.Default.NotificationsActive,
          title = "Notification Settings",
          subtitle = "Post pop-up notifications to customers",
          badgeText = if (activeAnnouncement?.isActive == true) "Live" else "Ready",
          badgeHighlight = activeAnnouncement?.isActive == true,
          onClick = { activeSection = AdminSettingsSection.NOTIFICATIONS },
          testTag = "admin_settings_item_notifications",
          modifier = Modifier.staggeredEntrance(index = 4, triggerKey = "settings_hub")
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
            .staggeredEntrance(index = 5, triggerKey = "settings_hub")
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
      }

      AdminSettingsSection.PRODUCTS -> {
        AdminSettingsSubScreenHeader(
          title = "Product Settings",
          subtitle = "Set product images, names, descriptions, and prices",
          onBack = { activeSection = null },
          modifier = Modifier.staggeredEntrance(index = 0, triggerKey = AdminSettingsSection.PRODUCTS)
        )
        AdminProductSettingsSection()
      }

      AdminSettingsSection.DELIVERY -> {
        AdminSettingsSubScreenHeader(
          title = "Delivery Settings",
          subtitle = "Configure delivery fee prices for customer orders",
          onBack = { activeSection = null },
          modifier = Modifier.staggeredEntrance(index = 0, triggerKey = AdminSettingsSection.DELIVERY)
        )
        AdminDeliverySettingsSection(
          currentDeliveryFee = currentDeliveryFee,
          onDeliveryFeeUpdated = { updated ->
            currentDeliveryFee = updated
          },
          modifier = Modifier.staggeredEntrance(index = 1, triggerKey = AdminSettingsSection.DELIVERY)
        )
      }

      AdminSettingsSection.BANNERS -> {
        AdminSettingsSubScreenHeader(
          title = "Banner Settings",
          subtitle = "Modify or add promotional banners in the customer app",
          onBack = { activeSection = null },
          modifier = Modifier.staggeredEntrance(index = 0, triggerKey = AdminSettingsSection.BANNERS)
        )
        AdminBannerSettingsSection()
      }

      AdminSettingsSection.NOTIFICATIONS -> {
        AdminSettingsSubScreenHeader(
          title = "Notification Settings",
          subtitle = "Post pop-up alerts that appear in front of customers",
          onBack = { activeSection = null },
          modifier = Modifier.staggeredEntrance(index = 0, triggerKey = AdminSettingsSection.NOTIFICATIONS)
        )
        AdminNotificationSettingsSection()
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
private fun AdminSettingsSubScreenHeader(
  title: String,
  subtitle: String,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier.fillMaxWidth(),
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
        contentDescription = "Back to Settings",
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
private fun AdminDeliverySettingsSection(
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
