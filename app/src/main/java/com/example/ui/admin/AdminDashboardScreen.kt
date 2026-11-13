package com.example.ui.admin

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import com.example.util.NotificationHelper
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AuthRepository
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.UserSessionManager
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Navigation tabs for Admin App (Orders pipeline, Registered Customers, Scan & Lookup, Settings)
enum class AdminNavTab(val label: String, val icon: ImageVector) {
  ORDERS("Orders", Icons.Outlined.CheckCircle),
  CUSTOMERS("Customers", Icons.Outlined.People),
  SCAN("Scan", Icons.Outlined.QrCodeScanner),
  SETTINGS("Settings", Icons.Outlined.Settings)
}

/**
 * Minimalist, clean Admin Dashboard matching the customer app palette:
 * BackgroundCream, SurfacePure, BrandBlue, clean borders and floating bottom navigation bar.
 * Reads 100% REAL live customer order data with zero mock records.
 */
@Composable
fun AdminDashboardScreen(
  onSwitchToCustomerApp: () -> Unit,
  onSignOut: () -> Unit = onSwitchToCustomerApp,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  var selectedTab by remember { mutableStateOf(AdminNavTab.ORDERS) }
  val liveOrders by OrderRepository.activeOrdersFlow.collectAsState()
  var toastMessage by remember { mutableStateOf<String?>(null) }

  // Load real customer orders and purge any lingering mock items
  LaunchedEffect(Unit) {
    OrderRepository.initIfNeeded(context)
    OrderRepository.purgeMockSampleOrders(context)
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .testTag("admin_dashboard_root")
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(bottom = 80.dp) // Clearance for floating bottom navigation bar
    ) {
      // 1. Clean Top Header
      AdminTopHeader(
        orderCount = liveOrders.size,
        onSwitchToCustomerApp = onSwitchToCustomerApp,
        onRefresh = { OrderRepository.syncFromStorage(context) }
      )

      // 2. Tab Content View
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
      ) {
        when (selectedTab) {
          AdminNavTab.ORDERS -> {
            AdminOrdersPipelineTab(
              allOrders = liveOrders,
              onAcceptOrder = { order ->
                OrderRepository.updateOrderStatus(
                  context = context,
                  orderNumber = order.orderNumber,
                  newStatus = "ACCEPTED",
                  newPaymentStatus = "VERIFIED"
                )
                NotificationHelper.notifyOrderAccepted(
                  context = context,
                  orderNumber = order.orderNumber,
                  customerName = order.senderName ?: "Customer"
                )
                toastMessage = "Order ${order.orderNumber} accepted! Moved to Accepted tab."
              },
              onRejectOrder = { order ->
                OrderRepository.updateOrderStatus(
                  context = context,
                  orderNumber = order.orderNumber,
                  newStatus = "REJECTED",
                  newPaymentStatus = "REJECTED",
                  rejectionReason = "Payment mismatch / Declined by Owner"
                )
                toastMessage = "Order ${order.orderNumber} rejected."
              },
              onAdvanceToCooking = { order ->
                OrderRepository.updateOrderStatus(
                  context = context,
                  orderNumber = order.orderNumber,
                  newStatus = "PREPARING"
                )
                NotificationHelper.notifyOrderCooking(context, order.orderNumber)
                toastMessage = "Order ${order.orderNumber} moved to Cooking queue!"
              },
              onMarkReady = { order ->
                OrderRepository.updateOrderStatus(
                  context = context,
                  orderNumber = order.orderNumber,
                  newStatus = "READY"
                )
                NotificationHelper.notifyOrderReady(context, order.orderNumber, order.senderName)
                toastMessage = "Order ${order.orderNumber} is READY! Customer notified."
              },
              onCompleteOrder = { order ->
                OrderRepository.updateOrderStatus(
                  context = context,
                  orderNumber = order.orderNumber,
                  newStatus = "COMPLETED"
                )
                NotificationHelper.notifyOrderCompleted(context, order.orderNumber)
                toastMessage = "Order ${order.orderNumber} handed over & completed!"
              }
            )
          }

          AdminNavTab.CUSTOMERS -> {
            AdminCustomersTab()
          }

          AdminNavTab.SCAN -> {
            AdminScanCustomerTab(
              allOrders = liveOrders,
              onMarkReady = { order ->
                OrderRepository.updateOrderStatus(
                  context = context,
                  orderNumber = order.orderNumber,
                  newStatus = "READY"
                )
                NotificationHelper.notifyOrderReady(context, order.orderNumber, order.senderName)
                toastMessage = "Order ${order.orderNumber} marked READY! Customer notified."
              },
              onMarkCompleted = { order ->
                OrderRepository.updateOrderStatus(
                  context = context,
                  orderNumber = order.orderNumber,
                  newStatus = "COMPLETED"
                )
                NotificationHelper.notifyOrderCompleted(context, order.orderNumber)
                toastMessage = "Order ${order.orderNumber} completed!"
              }
            )
          }

          AdminNavTab.SETTINGS -> {
            AdminSettingsTab(
              onSwitchToCustomerApp = onSwitchToCustomerApp,
              onSignOut = onSignOut
            )
          }
        }
      }
    }

    // 3. Floating Bottom Navigation Bar (Matching Customer App style)
    AdminFloatingBottomBar(
      selectedTab = selectedTab,
      onSelectTab = { selectedTab = it },
      pendingCount = liveOrders.count {
        it.paymentStatus == "PENDING_VERIFICATION" || it.status in listOf("PENDING_PAYMENT", "PAYMENT_SUBMITTED")
      },
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 12.dp)
    )

    // Quick Toast Notification
    if (toastMessage != null) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = TextOnSurface,
        shadowElevation = 8.dp,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .statusBarsPadding()
          .padding(top = 12.dp)
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
          Text(
            text = toastMessage ?: "",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }
    }
  }
}

@Composable
private fun AdminTopHeader(
  orderCount: Int,
  onSwitchToCustomerApp: () -> Unit,
  onRefresh: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Surface(
        shape = CircleShape,
        color = SurfacePure,
        shadowElevation = 2.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier.size(42.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Image(
            painter = painterResource(id = R.drawable.splash_logo),
            contentDescription = "Logo",
            modifier = Modifier.size(28.dp)
          )
        }
      }

      Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Peter Chapati",
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = TextOnSurface
          )
          Surface(
            shape = RoundedCornerShape(4.dp),
            color = BrandBlue.copy(alpha = 0.12f)
          ) {
            Text(
              text = "ADMIN",
              fontSize = 9.5.sp,
              fontWeight = FontWeight.Black,
              color = BrandBlue,
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
            )
          }
        }
        Text(
          text = "Operations & Kitchen Portal",
          fontSize = 11.5.sp,
          color = TextSubdued
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Surface(
        shape = CircleShape,
        color = SurfacePure,
        shadowElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier.size(38.dp)
      ) {
        IconButton(onClick = onRefresh, modifier = Modifier.fillMaxSize()) {
          Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = "Refresh",
            tint = TextOnSurface,
            modifier = Modifier.size(18.dp)
          )
        }
      }

      Button(
        onClick = onSwitchToCustomerApp,
        colors = ButtonDefaults.buttonColors(
          containerColor = SurfacePure,
          contentColor = TextOnSurface
        ),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier
          .height(38.dp)
          .testTag("admin_switch_to_customer_button")
      ) {
        Icon(
          imageVector = Icons.Default.SwapHoriz,
          contentDescription = null,
          tint = BrandBlue,
          modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Customer App",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )
      }
    }
  }
}

// ==========================================
// FLOATING BOTTOM NAVIGATION BAR
// ==========================================
@Composable
private fun AdminFloatingBottomBar(
  selectedTab: AdminNavTab,
  onSelectTab: (AdminNavTab) -> Unit,
  pendingCount: Int,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(9999.dp),
    color = SurfacePure.copy(alpha = 0.98f),
    shadowElevation = 10.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, Color.Black.copy(alpha = 0.06f)),
    modifier = modifier
      .fillMaxWidth()
      .height(64.dp)
      .testTag("admin_floating_bottom_bar")
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 6.dp),
      horizontalArrangement = Arrangement.SpaceAround,
      verticalAlignment = Alignment.CenterVertically
    ) {
      AdminNavTab.entries.forEach { tab ->
        val isSelected = selectedTab == tab
        val badge = if (tab == AdminNavTab.ORDERS) pendingCount else 0

        if (isSelected) {
          Surface(
            onClick = { onSelectTab(tab) },
            shape = RoundedCornerShape(9999.dp),
            color = BrandBlue,
            shadowElevation = 3.dp,
            modifier = Modifier.testTag("admin_nav_${tab.name.lowercase()}_active")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = tab.icon,
                  contentDescription = tab.label,
                  tint = SurfacePure,
                  modifier = Modifier.size(18.dp)
                )
                if (badge > 0) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .offset(x = 8.dp, y = (-6).dp)
                      .clip(CircleShape)
                      .background(Color(0xFFEF4444))
                      .size(14.dp)
                  ) {
                    Text(text = "$badge", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.White)
                  }
                }
              }
              Text(
                text = tab.label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = SurfacePure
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
              .testTag("admin_nav_${tab.name.lowercase()}")
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = TextSubdued,
                modifier = Modifier.size(20.dp)
              )
              if (badge > 0) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .offset(x = 8.dp, y = (-6).dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEF4444))
                    .size(14.dp)
                ) {
                  Text(text = "$badge", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
              }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = tab.label,
              fontSize = 10.sp,
              fontWeight = FontWeight.Medium,
              color = TextSubdued
            )
          }
        }
      }
    }
  }
}

// ==========================================
// 1. ORDERS PIPELINE TAB (Pending, Accepted, Cooking + Ready Section)
// ==========================================
enum class AdminPipelineStage(val label: String) {
  PENDING("Pending"),
  ACCEPTED("Accepted"),
  COOKING("Cooking"),
  READY("Ready")
}

private fun getAdminCustomerId(order: ActiveOrder): String {
  return when {
    order.orderId.isNotBlank() && !order.orderId.startsWith("pc_ord_") -> "CID-${order.orderId.takeLast(6).uppercase()}"
    !order.senderPhone.isNullOrBlank() -> "CID-${order.senderPhone.filter { it.isDigit() }.takeLast(4).padStart(4, '0')}"
    else -> "CID-${order.orderNumber.filter { it.isDigit() }.ifEmpty { "1001" }}"
  }
}

@Composable
private fun AdminOrdersPipelineTab(
  allOrders: List<ActiveOrder>,
  onAcceptOrder: (ActiveOrder) -> Unit,
  onRejectOrder: (ActiveOrder) -> Unit,
  onAdvanceToCooking: (ActiveOrder) -> Unit,
  onMarkReady: (ActiveOrder) -> Unit,
  onCompleteOrder: (ActiveOrder) -> Unit
) {
  var selectedStage by remember { mutableStateOf(AdminPipelineStage.PENDING) }

  val pendingOrders = remember(allOrders) {
    allOrders.filter {
      it.paymentStatus == "PENDING_VERIFICATION" || it.status in listOf("PENDING_PAYMENT", "PAYMENT_SUBMITTED")
    }
  }

  val acceptedOrders = remember(allOrders) {
    allOrders.filter {
      (it.status == "ACCEPTED" || it.paymentStatus == "VERIFIED") &&
        it.status !in listOf("PREPARING", "READY", "OUT_FOR_DELIVERY", "COMPLETED", "REJECTED")
    }
  }

  val cookingOrders = remember(allOrders) {
    allOrders.filter { it.status == "PREPARING" }
  }

  val readyOrders = remember(allOrders) {
    allOrders.filter { it.status in listOf("READY", "OUT_FOR_DELIVERY") }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 20.dp, vertical = 8.dp)
  ) {
    // Top Section Header
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column {
        Text(
          text = "Orders Management",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )
        Text(
          text = "Real-time order pipeline & customer updates",
          fontSize = 11.5.sp,
          color = TextSubdued
        )
      }
      Surface(
        shape = RoundedCornerShape(9999.dp),
        color = BrandBlue.copy(alpha = 0.1f)
      ) {
        Text(
          text = "${allOrders.size} Live",
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = BrandBlue,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 1. Exact 3-Option Segmented Bar: Pending | Accepted | Cooking
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(46.dp)
        .clip(RoundedCornerShape(9999.dp))
        .background(SecondaryContainer)
        .padding(4.dp)
        .testTag("admin_orders_pipeline_bar")
    ) {
      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        listOf(
          AdminPipelineStage.PENDING to pendingOrders.size,
          AdminPipelineStage.ACCEPTED to acceptedOrders.size,
          AdminPipelineStage.COOKING to cookingOrders.size
        ).forEach { (stage, count) ->
          val isSelected = selectedStage == stage
          Surface(
            onClick = { selectedStage = stage },
            shape = RoundedCornerShape(9999.dp),
            color = if (isSelected) SurfacePure else Color.Transparent,
            shadowElevation = if (isSelected) 2.dp else 0.dp,
            modifier = Modifier
              .weight(1f)
              .fillMaxSize()
              .testTag("pipeline_tab_${stage.name.lowercase()}")
          ) {
            Row(
              modifier = Modifier.fillMaxSize(),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = stage.label,
                fontSize = 12.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) TextOnSurface else TextSubdued
              )
              if (count > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                  modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) BrandBlue else Color.Black.copy(alpha = 0.08f))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                  Text(
                    text = "$count",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) SurfacePure else TextSubdued
                  )
                }
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // 2. READY Section Bar / Quick Access
    Surface(
      onClick = { selectedStage = AdminPipelineStage.READY },
      shape = RoundedCornerShape(12.dp),
      color = if (selectedStage == AdminPipelineStage.READY) Color(0xFF10B981) else SurfacePure,
      shadowElevation = if (selectedStage == AdminPipelineStage.READY) 2.dp else 0.dp,
      border = androidx.compose.foundation.BorderStroke(
        1.dp,
        if (selectedStage == AdminPipelineStage.READY) Color(0xFF10B981) else BorderMuted.copy(alpha = 0.6f)
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("admin_ready_section_button")
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = if (selectedStage == AdminPipelineStage.READY) Color.White else Color(0xFF10B981),
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = "READY Section (Food Done & Awaiting Handover)",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (selectedStage == AdminPipelineStage.READY) Color.White else TextOnSurface
          )
        }
        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = if (selectedStage == AdminPipelineStage.READY) Color.White.copy(alpha = 0.2f) else Color(0xFF10B981).copy(alpha = 0.12f)
        ) {
          Text(
            text = "${readyOrders.size} Ready",
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (selectedStage == AdminPipelineStage.READY) Color.White else Color(0xFF10B981),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 3. Stage Content
    Box(modifier = Modifier.weight(1f)) {
      when (selectedStage) {
        AdminPipelineStage.PENDING -> {
          AdminPendingStageList(
            orders = pendingOrders,
            onAccept = onAcceptOrder,
            onReject = onRejectOrder
          )
        }
        AdminPipelineStage.ACCEPTED -> {
          AdminAcceptedStageList(
            orders = acceptedOrders,
            onSendToCooking = onAdvanceToCooking
          )
        }
        AdminPipelineStage.COOKING -> {
          AdminCookingStageList(
            orders = cookingOrders,
            onMarkReady = onMarkReady
          )
        }
        AdminPipelineStage.READY -> {
          AdminReadyStageList(
            orders = readyOrders,
            onComplete = onCompleteOrder
          )
        }
      }
    }
  }
}

// ==========================================
// A. PENDING ORDERS (Grouped/Listed Per Customer with Customer ID)
// ==========================================
@Composable
private fun AdminPendingStageList(
  orders: List<ActiveOrder>,
  onAccept: (ActiveOrder) -> Unit,
  onReject: (ActiveOrder) -> Unit
) {
  if (orders.isEmpty()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(24.dp),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Color(0xFF10B981),
            modifier = Modifier.size(44.dp)
          )
          Text(
            text = "No Pending Orders",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = "All customer orders have been reviewed. When a customer places an order, it will appear here under their Customer ID for approval.",
            fontSize = 12.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp
          )
        }
      }
    }
  } else {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      items(orders, key = { it.orderNumber }) { order ->
        AdminPendingCustomerCard(
          order = order,
          onAccept = { onAccept(order) },
          onReject = { onReject(order) }
        )
      }
    }
  }
}

@Composable
private fun AdminPendingCustomerCard(
  order: ActiveOrder,
  onAccept: () -> Unit,
  onReject: () -> Unit
) {
  var isExpanded by remember { mutableStateOf(false) }
  val customerId = getAdminCustomerId(order)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("pending_card_${order.orderNumber}")
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      // 1. Customer ID & Order Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            // Customer ID Pill
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = BrandBlue.copy(alpha = 0.12f)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.Person,
                  contentDescription = null,
                  tint = BrandBlue,
                  modifier = Modifier.size(12.dp)
                )
                Text(
                  text = customerId,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = BrandBlue
                )
              }
            }

            Text(
              text = order.orderNumber,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
          }

          Spacer(modifier = Modifier.height(2.dp))

          Text(
            text = "${order.senderName ?: "Guest Customer"} • ${order.senderPhone ?: "No phone"}",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface
          )
          Text(
            text = "Ordered at ${order.orderedTime}",
            fontSize = 11.sp,
            color = TextSubdued
          )
        }

        // Total Price Pill
        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = BrandBlue.copy(alpha = 0.1f)
        ) {
          Text(
            text = "TZS ${NumberFormat.getNumberInstance(Locale.US).format(order.totalSpent)}",
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = BrandBlue,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 2. Click to Expand / Inspect Full Order Section
      Surface(
        onClick = { isExpanded = !isExpanded },
        shape = RoundedCornerShape(10.dp),
        color = BackgroundCream,
        modifier = Modifier.fillMaxWidth().testTag("pending_inspect_${order.orderNumber}")
      ) {
        Column(modifier = Modifier.padding(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Default.Restaurant,
                contentDescription = null,
                tint = BrandBlue,
                modifier = Modifier.size(14.dp)
              )
              Text(
                text = "${order.items.sumOf { it.quantity }} items: " + order.items.joinToString(", ") { "${it.name} x${it.quantity}" },
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = TextOnSurface,
                maxLines = if (isExpanded) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Icon(
              imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
              contentDescription = if (isExpanded) "Collapse" else "Expand to inspect",
              tint = TextSubdued,
              modifier = Modifier.size(18.dp)
            )
          }

          if (isExpanded) {
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = BorderMuted.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))

            // Full Item Breakdown
            order.items.forEach { item ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column {
                  Text(
                    text = "• ${item.name} x${item.quantity}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextOnSurface
                  )
                  if (!item.selectedOption.isNullOrBlank()) {
                    Text(
                      text = "  Option: ${item.selectedOption}",
                      fontSize = 10.5.sp,
                      color = BrandBlue
                    )
                  }
                }
                Text(
                  text = "TZS ${NumberFormat.getNumberInstance(Locale.US).format(item.totalPrice)}",
                  fontSize = 11.5.sp,
                  color = TextSubdued
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Fulfillment details
            if (order.isDineIn) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(Icons.Default.TableRestaurant, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(14.dp))
                Text(
                  text = "Dine-In: Table for ${order.partySize ?: 1} guests (${order.reservationTime ?: "ASAP"})",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = BrandBlue
                )
              }
            } else if (!order.deliveryAddress.isNullOrBlank()) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(Icons.Default.DeliveryDining, contentDescription = null, tint = TextSubdued, modifier = Modifier.size(14.dp))
                Text(
                  text = "Delivery to: Current Location",
                  fontSize = 11.5.sp,
                  color = TextSubdued
                )
              }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Payment verification details
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = "Payment: ${order.paymentProvider ?: "Mobile Money"} (${order.paymentStatus})",
                fontSize = 11.sp,
                color = TextSubdued
              )
              if (!order.refNumber.isNullOrBlank()) {
                Text(
                  text = "Ref: ${order.refNumber}",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFF10B981)
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // 3. Approval Actions
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onReject,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
          border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.5f)),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.weight(1f).height(42.dp).testTag("reject_button_${order.orderNumber}")
        ) {
          Text(text = "Reject", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        Button(
          onClick = onAccept,
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.weight(2f).height(42.dp).testTag("accept_button_${order.orderNumber}")
        ) {
          Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Accept Order",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }
    }
  }
}

// ==========================================
// B. ACCEPTED ORDERS (Ready for Kitchen Cooking)
// ==========================================
@Composable
private fun AdminAcceptedStageList(
  orders: List<ActiveOrder>,
  onSendToCooking: (ActiveOrder) -> Unit
) {
  if (orders.isEmpty()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(24.dp),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = BrandBlue,
            modifier = Modifier.size(44.dp)
          )
          Text(
            text = "No Orders in Accepted Tab",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = "When you accept an order from the Pending tab, it moves here. Tapping 'Start Cooking' will advance it to Cooking.",
            fontSize = 12.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp
          )
        }
      }
    }
  } else {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      items(orders, key = { it.orderNumber }) { order ->
        val customerId = getAdminCustomerId(order)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth().testTag("accepted_card_${order.orderNumber}")
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = BrandBlue.copy(alpha = 0.12f)
                ) {
                  Text(
                    text = customerId,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = BrandBlue,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
                Text(text = order.orderNumber, fontSize = 14.sp, fontWeight = FontWeight.Bold)
              }
              Surface(
                shape = RoundedCornerShape(9999.dp),
                color = Color(0xFF10B981).copy(alpha = 0.12f)
              ) {
                Text(
                  text = "ACCEPTED",
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFF10B981),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
              }
            }

            Text(
              text = "Customer: ${order.senderName ?: "Guest"} (${order.senderPhone ?: "No phone"})",
              fontSize = 12.sp,
              color = TextSubdued
            )

            // Items breakdown
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundCream, RoundedCornerShape(10.dp))
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              order.items.forEach { item ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(
                    text = "• ${item.name}" + if (!item.selectedOption.isNullOrBlank()) " (${item.selectedOption})" else "",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                  )
                  Text(text = "x${item.quantity}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandBlue)
                }
              }
            }

            Button(
              onClick = { onSendToCooking(order) },
              colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .testTag("send_to_cooking_${order.orderNumber}")
            ) {
              Icon(Icons.Default.Restaurant, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = "Approve to Cooking", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }
      }
    }
  }
}

// ==========================================
// C. COOKING STAGE LIST (In-Kitchen Queue)
// ==========================================
@Composable
private fun AdminCookingStageList(
  orders: List<ActiveOrder>,
  onMarkReady: (ActiveOrder) -> Unit
) {
  if (orders.isEmpty()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(24.dp),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.Restaurant,
            contentDescription = null,
            tint = BrandBlue,
            modifier = Modifier.size(44.dp)
          )
          Text(
            text = "Kitchen Queue is Clear",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = "No orders currently cooking. Advance orders from the Accepted tab to show them here.",
            fontSize = 12.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp
          )
        }
      }
    }
  } else {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      items(orders, key = { it.orderNumber }) { order ->
        val customerId = getAdminCustomerId(order)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth().testTag("cooking_card_${order.orderNumber}")
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = BrandBlue.copy(alpha = 0.12f)
                ) {
                  Text(
                    text = customerId,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = BrandBlue,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
                Text(text = order.orderNumber, fontSize = 14.sp, fontWeight = FontWeight.Bold)
              }
              Surface(
                shape = RoundedCornerShape(9999.dp),
                color = BrandBlue.copy(alpha = 0.12f)
              ) {
                Text(
                  text = "COOKING",
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  color = BrandBlue,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
              }
            }

            Text(
              text = "Customer: ${order.senderName ?: "Guest"} (${order.senderPhone ?: "No phone"})",
              fontSize = 12.sp,
              color = TextSubdued
            )

            // Items to cook
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .background(BackgroundCream, RoundedCornerShape(10.dp))
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              order.items.forEach { item ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(
                    text = "🍳 ${item.name}" + if (!item.selectedOption.isNullOrBlank()) " (${item.selectedOption})" else "",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                  )
                  Text(text = "x${item.quantity}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BrandBlue)
                }
              }
            }

            Button(
              onClick = { onMarkReady(order) },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .testTag("mark_ready_button_${order.orderNumber}")
            ) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = "Food is Done (Move to READY)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }
      }
    }
  }
}

// ==========================================
// D. READY SECTION (Food Done & Notification Sent)
// ==========================================
@Composable
private fun AdminReadyStageList(
  orders: List<ActiveOrder>,
  onComplete: (ActiveOrder) -> Unit
) {
  if (orders.isEmpty()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(24.dp),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Color(0xFF10B981),
            modifier = Modifier.size(44.dp)
          )
          Text(
            text = "No Orders in READY Section",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = "When an order in Cooking is marked done, it moves here and automatically sends a notification to the customer.",
            fontSize = 12.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp
          )
        }
      }
    }
  } else {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      items(orders, key = { it.orderNumber }) { order ->
        val customerId = getAdminCustomerId(order)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth().testTag("ready_card_${order.orderNumber}")
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = BrandBlue.copy(alpha = 0.12f)
                ) {
                  Text(
                    text = customerId,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = BrandBlue,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
                Text(text = order.orderNumber, fontSize = 14.sp, fontWeight = FontWeight.Bold)
              }

              Surface(
                shape = RoundedCornerShape(9999.dp),
                color = Color(0xFF10B981).copy(alpha = 0.12f)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(Icons.Default.Notifications, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(12.dp))
                  Text(
                    text = "CUSTOMER NOTIFIED",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF10B981)
                  )
                }
              }
            }

            Text(
              text = "Customer: ${order.senderName ?: "Guest"} (${order.senderPhone ?: "No phone"})",
              fontSize = 12.sp,
              color = TextSubdued
            )

            // Items Summary
            Text(
              text = "Ready: " + order.items.joinToString(", ") { "${it.name} x${it.quantity}" },
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface
            )

            // Fulfillment details
            if (order.isDineIn) {
              Text(
                text = "Dine-In: Ready to serve at table (${order.partySize ?: 1} guests)",
                fontSize = 11.5.sp,
                color = BrandBlue,
                fontWeight = FontWeight.SemiBold
              )
            } else if (!order.deliveryAddress.isNullOrBlank()) {
              Text(
                text = "Delivery: Current Location",
                fontSize = 11.5.sp,
                color = TextSubdued
              )
            }

            Button(
              onClick = { onComplete(order) },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .testTag("complete_handover_button_${order.orderNumber}")
            ) {
              Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = "Hand Over & Complete Order", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }
      }
    }
  }
}

// ==========================================
// 2. SCAN & LOOKUP TAB
// ==========================================
@Composable
private fun AdminScanCustomerTab(
  allOrders: List<ActiveOrder>,
  onMarkReady: (ActiveOrder) -> Unit,
  onMarkCompleted: (ActiveOrder) -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }

  val filteredOrders = remember(searchQuery, allOrders) {
    val q = searchQuery.trim().lowercase()
    if (q.isBlank()) allOrders
    else allOrders.filter {
      it.orderNumber.lowercase().contains(q) ||
      it.refNumber.lowercase().contains(q) ||
      (it.senderPhone != null && it.senderPhone.contains(q)) ||
      (it.senderName != null && it.senderName.lowercase().contains(q))
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 20.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Text(
      text = "Customer Slip Scanner & Order Lookup",
      fontSize = 16.sp,
      fontWeight = FontWeight.Bold,
      color = TextOnSurface
    )

    // Search Input
    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      label = { Text("Search by Order #, Ref, or Phone") },
      leadingIcon = {
        Icon(Icons.Default.Search, contentDescription = null, tint = BrandBlue)
      },
      trailingIcon = {
        if (searchQuery.isNotBlank()) {
          IconButton(onClick = { searchQuery = "" }) {
            Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSubdued)
          }
        }
      },
      shape = RoundedCornerShape(12.dp),
      colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BrandBlue,
        unfocusedBorderColor = BorderMuted
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("scan_search_input")
    )

    // Scanner Viewfinder Card
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = SurfacePure,
      shadowElevation = 1.dp,
      border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(120.dp)
            .border(2.dp, BrandBlue, RoundedCornerShape(14.dp))
            .background(BackgroundCream),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Default.QrCodeScanner,
            contentDescription = "Scanner",
            tint = BrandBlue,
            modifier = Modifier.size(54.dp)
          )
        }

        Text(
          text = "Point camera at Customer Order QR / Slip",
          fontSize = 12.sp,
          color = TextSubdued,
          textAlign = TextAlign.Center
        )

        Button(
          onClick = {
            val target = allOrders.firstOrNull()
            if (target != null) {
              searchQuery = target.orderNumber
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .testTag("simulate_scan_button")
        ) {
          Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Scan Most Recent Customer Order",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }
    }

    // Results Header
    Text(
      text = "Live Matched Orders (${filteredOrders.size})",
      fontSize = 13.sp,
      fontWeight = FontWeight.Bold,
      color = TextOnSurface
    )

    // Orders List
    LazyColumn(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      if (filteredOrders.isEmpty()) {
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = if (searchQuery.isBlank()) "No orders found." else "No orders matching '$searchQuery'",
              fontSize = 12.5.sp,
              color = TextSubdued
            )
          }
        }
      } else {
        items(filteredOrders, key = { it.orderNumber }) { order ->
          CleanLookupResultCard(
            order = order,
            onMarkReady = { onMarkReady(order) },
            onMarkCompleted = { onMarkCompleted(order) }
          )
        }
      }
    }
  }
}

@Composable
private fun CleanLookupResultCard(
  order: ActiveOrder,
  onMarkReady: () -> Unit,
  onMarkCompleted: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
    modifier = Modifier.fillMaxWidth().testTag("lookup_result_${order.orderNumber}")
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(text = order.orderNumber, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextOnSurface)
          Text(
            text = "Customer: ${order.senderName ?: "Guest"} (${order.senderPhone ?: "No phone"})",
            fontSize = 11.5.sp,
            color = BrandBlue
          )
        }

        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = when (order.status) {
            "READY" -> Color(0xFF10B981).copy(alpha = 0.12f)
            "PREPARING", "ACCEPTED" -> BrandBlue.copy(alpha = 0.12f)
            else -> BackgroundCream
          }
        ) {
          Text(
            text = order.status,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = when (order.status) {
              "READY" -> Color(0xFF10B981)
              "PREPARING", "ACCEPTED" -> BrandBlue
              else -> TextSubdued
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
          )
        }
      }

      Text(
        text = order.items.joinToString(", ") { "${it.name} x${it.quantity}" },
        fontSize = 12.sp,
        color = TextSubdued
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (order.status != "READY" && order.status != "COMPLETED") {
          Button(
            onClick = onMarkReady,
            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.weight(1f).height(40.dp)
          ) {
            Text("Mark Ready", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
          }
        }

        Button(
          onClick = onMarkCompleted,
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.weight(1f).height(40.dp)
        ) {
          Text("Hand Over & Complete", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    }
  }
}

// ==========================================
// 4. SETTINGS TAB (With Sign Out Button)
// ==========================================
@Composable
private fun AdminSettingsTab(
  onSwitchToCustomerApp: () -> Unit,
  onSignOut: () -> Unit
) {
  val context = LocalContext.current
  val currentEmail = UserSessionManager.getCustomerEmail(context, "admin@peterchapati.tz")
  val currentName = UserSessionManager.getCustomerName(context, "Peter Chapati Staff")

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 20.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    Text(
      text = "Staff & Admin Settings",
      fontSize = 18.sp,
      fontWeight = FontWeight.Bold,
      color = TextOnSurface
    )

    // Profile Card
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Surface(
          shape = CircleShape,
          color = BrandBlue.copy(alpha = 0.12f),
          modifier = Modifier.size(52.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Settings, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(26.dp))
          }
        }

        Column {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = currentName,
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            Surface(shape = RoundedCornerShape(4.dp), color = BrandBlue.copy(alpha = 0.15f)) {
              Text("ADMIN", fontSize = 9.sp, fontWeight = FontWeight.Black, color = BrandBlue, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
            }
          }
          Text(text = currentEmail, fontSize = 12.sp, color = TextSubdued)
          Text(text = "Whitelisted Staff Privileges Active", fontSize = 11.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Medium)
        }
      }
    }

    // Delivery Fee Configuration Card (Fixed delivery fee, default 0 TZS)
    var currentDeliveryFee by remember { mutableIntStateOf(OrderRepository.getFixedDeliveryFee(context)) }
    var customFeeInput by remember { mutableStateOf(currentDeliveryFee.toString()) }
    var feeSavedToast by remember { mutableStateOf<String?>(null) }

    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
      modifier = Modifier.fillMaxWidth().testTag("admin_delivery_pricing_card")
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
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        Text(
          text = "Delivery fee is 0 TZS by default unless you configure it as any fixed amount below:",
          fontSize = 12.sp,
          color = TextSubdued,
          lineHeight = 17.sp
        )

        // Quick Preset Chips (0 TZS, 1,000 TZS, 1,500 TZS, 2,000 TZS)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          listOf(0, 1000, 1500, 2000).forEach { fee ->
            val isSelected = currentDeliveryFee == fee
            Surface(
              onClick = {
                currentDeliveryFee = fee
                customFeeInput = fee.toString()
                OrderRepository.setFixedDeliveryFee(context, fee)
                feeSavedToast = "Delivery fee set to TZS $fee"
              },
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

        // Custom Fee Input & Save Button
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          androidx.compose.material3.OutlinedTextField(
            value = customFeeInput,
            onValueChange = { input ->
              if (input.all { it.isDigit() }) {
                customFeeInput = input
              }
            },
            placeholder = { Text("0 TZS", fontSize = 13.sp) },
            prefix = { Text("TZS ", fontSize = 13.sp, fontWeight = FontWeight.Bold) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("custom_delivery_fee_input"),
            shape = RoundedCornerShape(10.dp)
          )

          Button(
            onClick = {
              val parsed = customFeeInput.toIntOrNull() ?: 0
              currentDeliveryFee = parsed
              OrderRepository.setFixedDeliveryFee(context, parsed)
              feeSavedToast = "Delivery fee updated to TZS $parsed"
            },
            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
          ) {
            Text("Save", fontSize = 13.sp, fontWeight = FontWeight.Bold)
          }
        }

        if (feeSavedToast != null) {
          Text(
            text = "✓ ${feeSavedToast!!}",
            fontSize = 12.sp,
            color = Color(0xFF047857),
            fontWeight = FontWeight.SemiBold
          )
        }
      }
    }

    // Switch Portal Option
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = SurfacePure,
      shadowElevation = 1.dp,
      border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
      modifier = Modifier
        .fillMaxWidth()
        .clickable { onSwitchToCustomerApp() }
    ) {
      Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(22.dp))
          Column {
            Text(text = "Switch to Customer App", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextOnSurface)
            Text(text = "Open customer browsing and ordering mode", fontSize = 11.5.sp, color = TextSubdued)
          }
        }
        Text(text = "Switch", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = BrandBlue)
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Dedicated Sign Out Button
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
        text = "Sign Out of Admin Portal",
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White
      )
    }
  }
}
