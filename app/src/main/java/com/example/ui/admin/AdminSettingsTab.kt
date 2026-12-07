package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.OrderRepository
import com.example.data.UserSessionManager
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.delay

/**
 * Clean Staff Settings screen:
 * Shows staff account card, Switch to Customer Mode option (to order food),
 * Sign Out button, and app version footer—without permissions checklists or developer controls.
 */
@Composable
fun AdminSettingsTab(
  onSignOut: () -> Unit,
  onSwitchToCustomer: () -> Unit = {},
  canSwitchToDeveloper: Boolean = false,
  onSwitchToDeveloper: () -> Unit = {},
  @Suppress("UNUSED_PARAMETER") skipRepositoryInitForTest: Boolean = false
) {
  val context = LocalContext.current
  val currentUser = remember {
    try {
      AuthRepository.getCurrentUser()
    } catch (_: Exception) {
      null
    }
  }
  val staffName = remember(currentUser) {
    UserSessionManager.getCustomerName(context, "")
      .takeIf { it.isNotBlank() && it != "Valued Customer" }
      ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
      ?: "Staff Member"
  }
  val staffEmail = remember(currentUser) {
    UserSessionManager.getCustomerEmail(context, "")
      .takeIf { it.isNotBlank() }
      ?: currentUser?.email.orEmpty()
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 14.dp)
      .testTag("staff_settings_tab"),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Text(
      text = "Settings",
      fontSize = 18.sp,
      fontWeight = FontWeight.Bold,
      color = TextOnSurface,
      modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "staff_settings")
    )
    Text(
      text = "Manage your account and app preferences.",
      fontSize = 12.5.sp,
      color = TextSubdued,
      modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "staff_settings")
    )

    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 1, triggerKey = "staff_settings")
        .testTag("staff_account_card")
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
          Column {
            Text(
              text = staffName,
              fontSize = 15.5.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            if (staffEmail.isNotBlank()) {
              Text(
                text = staffEmail,
                fontSize = 12.sp,
                color = TextSubdued
              )
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = Color(0xFFDCFCE7)
        ) {
          Text(
            text = "Staff",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF047857),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          )
        }
      }
    }

    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 2, triggerKey = "staff_settings")
        .testTag("staff_settings_menu_card")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable(onClick = onSwitchToCustomer)
          .padding(horizontal = 16.dp, vertical = 14.dp)
          .testTag("staff_switch_to_customer_button"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          modifier = Modifier.weight(1f)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(44.dp)
              .background(BrandBlue.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
          ) {
            Icon(
              imageVector = Icons.Default.SwapHoriz,
              contentDescription = "Switch to Customer Mode",
              tint = BrandBlue,
              modifier = Modifier.size(22.dp)
            )
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "Switch to Customer Mode",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            Text(
              text = "Order food and track your own orders",
              fontSize = 12.sp,
              color = TextSubdued,
              lineHeight = 16.sp
            )
          }
        }

        Icon(
          imageVector = Icons.Default.ChevronRight,
          contentDescription = "Open Customer Mode",
          tint = TextSubdued,
          modifier = Modifier.size(20.dp)
        )
      }
    }

    if (canSwitchToDeveloper) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfacePure,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 2, triggerKey = "staff_settings")
          .testTag("staff_switch_to_developer_card")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSwitchToDeveloper)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("staff_switch_to_developer_button"),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.weight(1f)
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(44.dp)
                .background(Color(0xFFFEF3C7), RoundedCornerShape(12.dp))
            ) {
              Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = "Switch to Developer Mode",
                tint = Color(0xFFB45309),
                modifier = Modifier.size(22.dp)
              )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Switch to Developer Mode",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Text(
                text = "Return to analytics, menus, banners & team tools",
                fontSize = 12.sp,
                color = TextSubdued,
                lineHeight = 16.sp
              )
            }
          }

          Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = "Open Developer Mode",
            tint = TextSubdued,
            modifier = Modifier.size(20.dp)
          )
        }
      }
    }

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
        .staggeredEntrance(index = 3, triggerKey = "staff_settings")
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
