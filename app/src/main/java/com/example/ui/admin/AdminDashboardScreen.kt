package com.example.ui.admin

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.StorefrontConfigRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.BusinessSettingsRepository
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.QrVerificationOutcome
import com.example.data.firebase.QrVerificationRepository
import com.example.data.firebase.UiState
import com.example.model.ActiveOrder
import com.example.ui.components.AppErrorCard
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.AppPullToRefreshBox
import com.example.ui.components.BrandedWelcomeHeader
import com.example.ui.components.ModeSwitchBlurOverlay
import com.example.ui.components.NavCountBadge
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.components.verifiedBadgeForRole
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils
import com.example.util.NetworkConnectivityObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Navigation tabs for Admin App (Home analytics, Orders pipeline, Registered Customers, Scan & Lookup, Settings)
enum class AdminNavTab(val label: String, val icon: ImageVector) {
  HOME("Home", Icons.Outlined.Home),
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
  onSignOut: () -> Unit = {},
  onSwitchToCustomer: () -> Unit = {},
  verifyQrTokenAction: (suspend (String) -> QrVerificationOutcome)? = null,
  skipCameraPreviewForTest: Boolean = false,
  skipRepositoryInitForTest: Boolean = false,
  initialTab: AdminNavTab = AdminNavTab.HOME,
  initialSettingsSection: AdminSettingsSection? = null,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
  var showQrScanner by remember { mutableStateOf(false) }
  var showModePicker by remember { mutableStateOf(false) }
  var isRefreshing by remember { mutableStateOf(false) }
  var customerRefreshTrigger by remember { mutableIntStateOf(0) }
  val liveOrders by OrderRepository.activeOrdersFlow.collectAsState()
  val pastOrders by OrderRepository.pastOrdersFlow.collectAsState()
  val ordersUiState by OrderRepository.ordersUiState.collectAsState()
  val ordersAppError by OrderRepository.ordersAppError.collectAsState()
  val isInternetAvailable by NetworkConnectivityObserver.rememberIsInternetAvailable()
  var actionError by remember { mutableStateOf<AppError?>(null) }

  LaunchedEffect(isInternetAvailable) {
    if (isInternetAvailable && actionError?.category == ErrorCategory.NETWORK) {
      actionError = null
    }
  }
  val modePickerBlurRadius by animateDpAsState(
    targetValue = if (showModePicker) 20.dp else 0.dp,
    animationSpec = tween(durationMillis = 200),
    label = "admin_mode_blur"
  )

  // Load real customer orders and sync live menu & storefront config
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

  // Ensure opaque verification QR tokens exist for all approved/payment-verified orders
  LaunchedEffect(liveOrders) {
    val approvedOrders = liveOrders.filter {
      com.example.data.firebase.OrderQrEligibility.isEligibleForAdminVerification(
        it.status,
        it.paymentStatus
      ) && it.userId.isNotBlank()
    }
    if (approvedOrders.isNotEmpty()) {
      val qrRepo = QrVerificationRepository(context)
      for (order in approvedOrders) {
        qrRepo.ensureOrderQrTokenAsAdmin(order)
      }
    }
  }

  fun performOrderUpdate(
    order: ActiveOrder,
    newStatus: String,
    newPaymentStatus: String? = null,
    rejectionReason: String? = null,
    onSuccessFeedback: () -> Unit
  ) {
    actionError = null
    if (!NetworkConnectivityObserver.isNetworkAvailable(context)) {
      actionError = AppError(
        title = "No Internet Connection",
        message = "Connect to the internet to confirm or update customer orders.",
        category = ErrorCategory.NETWORK,
        actionLabel = "Dismiss",
        canRetry = false
      )
      return
    }
    coroutineScope.launch {
      val result = OrderRepository.updateOrderStatusWithResult(
        context = context,
        orderNumber = order.orderId.ifBlank { order.orderNumber },
        newStatus = newStatus,
        newPaymentStatus = newPaymentStatus,
        rejectionReason = rejectionReason
      )
      result.onSuccess {
        onSuccessFeedback()
      }.onFailure { throwable ->
        actionError = AppErrorMapper.fromThrowable(throwable, ErrorContext.ADMIN_ORDERS)
      }
    }
  }

  if (showQrScanner) {
    AdminQrScannerScreen(
      onBack = { showQrScanner = false },
      verifyTokenAction = verifyQrTokenAction,
      skipCameraPreviewForTest = skipCameraPreviewForTest,
      modifier = modifier
    )
    return
  }

  fun triggerAdminRefresh() {
    if (isRefreshing) return
    isRefreshing = true
    coroutineScope.launch {
      val startMs = System.currentTimeMillis()
      try {
        when (selectedTab) {
          AdminNavTab.HOME, AdminNavTab.ORDERS, AdminNavTab.SCAN -> {
            if (!skipRepositoryInitForTest) {
              OrderRepository.refreshFromServer(context)
            }
          }
          AdminNavTab.CUSTOMERS -> {
            customerRefreshTrigger++
            if (!skipRepositoryInitForTest) {
              OrderRepository.refreshFromServer(context)
            }
          }
          AdminNavTab.SETTINGS -> {
            if (!skipRepositoryInitForTest) {
              MenuRepository.refreshMenuFromFirestore(context, force = true)
              StorefrontConfigRepository.refreshFromServer(context)
              BusinessSettingsRepository(context).getBusinessSettings(forceRefresh = true)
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
      .background(if (selectedTab == AdminNavTab.SETTINGS) SurfacePure else BackgroundCream)
      .testTag("admin_dashboard_root")
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .then(if (modePickerBlurRadius > 0.dp) Modifier.blur(modePickerBlurRadius) else Modifier)
        .testTag("admin_blur_container")
    ) {
    AppPullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = ::triggerAdminRefresh,
      testTag = "admin_pull_to_refresh",
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(bottom = 80.dp) // Clearance for floating bottom navigation bar
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // 1. Branded Welcome Top Header (hidden on Settings tab so Settings hero header fills top cleanly)
        if (selectedTab != AdminNavTab.SETTINGS) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
          ) {
            AdminTopHeader(
              onProfileClick = { selectedTab = AdminNavTab.SETTINGS }
            )
          }
        }

        if (actionError != null) {
          AppInlineErrorBanner(
            title = actionError!!.title,
            message = actionError!!.message,
            isNetworkError = actionError!!.category == ErrorCategory.NETWORK,
            onDismiss = { actionError = null },
            testTag = "admin_action_error_banner",
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
          )
        }

        // 2. Tab Content View
        val adminTabStateHolder = rememberSaveableStateHolder()
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
        ) {
          Crossfade(
            targetState = selectedTab,
            animationSpec = tween(150),
            label = "admin_tab_crossfade"
          ) { tab ->
            adminTabStateHolder.SaveableStateProvider(tab) {
              when (tab) {
                AdminNavTab.HOME -> {
                  AdminHomeSection(
                    activeOrders = liveOrders,
                    pastOrders = pastOrders
                  )
                }

                AdminNavTab.ORDERS -> {
                  AdminOrdersPipelineTab(
                    allOrders = liveOrders,
                    ordersUiState = ordersUiState,
                    ordersAppError = ordersAppError,
                    isInternetAvailable = isInternetAvailable,
                    onRetrySync = { OrderRepository.retrySync(context) },
                    onAcceptOrder = { order ->
                      performOrderUpdate(
                        order = order,
                        newStatus = "PREPARING",
                        newPaymentStatus = "VERIFIED"
                      ) { }
                    },
                    onRejectOrder = { order ->
                      performOrderUpdate(
                        order = order,
                        newStatus = "REJECTED",
                        newPaymentStatus = "REJECTED",
                        rejectionReason = "Payment mismatch / Declined by Admin"
                      ) { }
                    },
                    onMarkReady = { order ->
                      performOrderUpdate(
                        order = order,
                        newStatus = "READY"
                      ) { }
                    },
                    onCompleteOrder = { order ->
                      performOrderUpdate(
                        order = order,
                        newStatus = "COMPLETED"
                      ) { }
                    }
                  )
                }

                AdminNavTab.CUSTOMERS -> {
                  AdminCustomersTab(externalRefreshTrigger = customerRefreshTrigger)
                }

                AdminNavTab.SCAN -> {
                  AdminScanCustomerTab(
                    allOrders = liveOrders,
                    onOpenQrScanner = { showQrScanner = true },
                    onMarkReady = { order ->
                      performOrderUpdate(
                        order = order,
                        newStatus = "READY"
                      ) { }
                    },
                    onMarkCompleted = { order ->
                      performOrderUpdate(
                        order = order,
                        newStatus = "COMPLETED"
                      ) { }
                    }
                  )
                }

                AdminNavTab.SETTINGS -> {
                  AdminSettingsTab(
                    onSignOut = onSignOut,
                    onOpenModePicker = { showModePicker = true },
                    onBackToHome = { selectedTab = AdminNavTab.HOME },
                    initialSection = initialSettingsSection,
                    skipRepositoryInitForTest = skipRepositoryInitForTest
                  )
                }
              }
            }
          }
        }
      }
    }

    val pendingOrderCount = remember(liveOrders) {
      liveOrders.count {
        it.status !in listOf("READY", "OUT_FOR_DELIVERY", "COMPLETED", "REJECTED", "CANCELLED")
      }
    }

    // 3. Floating Bottom Navigation Bar (Matching Customer App style)
    AdminFloatingBottomBar(
      selectedTab = selectedTab,
      onSelectTab = { selectedTab = it },
      pendingCount = pendingOrderCount,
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
        authorizedRole = UserSessionManager.ROLE_ADMIN,
        currentActiveMode = UserSessionManager.ROLE_ADMIN,
        onSelectMode = { targetMode ->
          showModePicker = false
          if (targetMode == UserSessionManager.ROLE_CUSTOMER) {
            onSwitchToCustomer()
          }
        },
        onDismiss = { showModePicker = false }
      )
    }
  }
}

@Composable
private fun AdminTopHeader(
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
  val adminDisplayName = remember(currentUser) {
    UserSessionManager.getCustomerName(context, "")
      .takeIf { it.isNotBlank() && it != "Valued Customer" }
      ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
      ?: UserSessionManager.getCustomerEmail(context, "")
        .substringBefore("@")
        .takeIf { it.isNotBlank() }
      ?: "Admin"
  }
  val adminPhotoUrl = remember(currentUser) {
    UserSessionManager.getUserPhotoUrl(context)
      ?: currentUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
  }

  BrandedWelcomeHeader(
    userName = adminDisplayName,
    userPhotoUrl = adminPhotoUrl,
    onAvatarClick = onProfileClick,
    cardTestTag = "admin_profile_header",
    avatarTestTag = "admin_header_user_avatar",
    usernameTestTag = "admin_header_username",
    badgeTestTag = "admin_verified_badge",
    badgeDrawableRes = verifiedBadgeForRole(UserSessionManager.ROLE_ADMIN),
    trailingActions = {
      Surface(
        shape = RoundedCornerShape(9999.dp),
        color = Color(0xFFFEF3C7),
        modifier = Modifier.testTag("admin_role_badge")
      ) {
        Text(
          text = "Admin",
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
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Box(
                modifier = Modifier
                  .width(if (badge > 0) 30.dp else 18.dp)
                  .height(26.dp)
              ) {
                Icon(
                  imageVector = tab.icon,
                  contentDescription = tab.label,
                  tint = SurfacePure,
                  modifier = Modifier
                    .size(17.dp)
                    .align(if (badge > 0) Alignment.CenterStart else Alignment.Center)
                )
                if (badge > 0) {
                  NavCountBadge(
                    badgeCount = badge,
                    borderColor = BrandBlue,
                    testTag = "admin_orders_badge_active",
                    modifier = Modifier.align(Alignment.TopEnd)
                  )
                }
              }
              Text(
                text = tab.label,
                fontSize = 11.sp,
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
              .padding(horizontal = 4.dp, vertical = 4.dp)
              .testTag("admin_nav_${tab.name.lowercase()}")
          ) {
            Box(
              modifier = Modifier
                .width(32.dp)
                .height(26.dp)
            ) {
              Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = TextSubdued,
                modifier = Modifier
                  .size(19.dp)
                  .align(Alignment.Center)
              )
              if (badge > 0) {
                NavCountBadge(
                  badgeCount = badge,
                  borderColor = SurfacePure,
                  testTag = "admin_orders_badge_indicator",
                  modifier = Modifier.align(Alignment.TopEnd)
                )
              }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = tab.label,
              fontSize = 9.5.sp,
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

// ==========================================
// 1. ORDERS PIPELINE TAB (Pending & Ready)
// ==========================================
enum class AdminPipelineStage(val label: String) {
  PENDING("Pending"),
  READY("Ready")
}

private fun getAdminCustomerId(order: ActiveOrder): String? {
  return when {
    order.userId.isNotBlank() -> "CID-${order.userId.takeLast(6).uppercase()}"
    order.orderId.isNotBlank() -> "CID-${order.orderId.takeLast(6).uppercase()}"
    !order.senderPhone.isNullOrBlank() -> "CID-${order.senderPhone.filter { it.isDigit() }.takeLast(4).padStart(4, '0')}"
    order.orderNumber.any { it.isLetterOrDigit() } -> "CID-${order.orderNumber.filter { it.isLetterOrDigit() }.takeLast(6).uppercase()}"
    else -> null
  }
}

private fun formatAdminCustomerSummary(order: ActiveOrder, compact: Boolean = false): String? {
  val name = order.senderName?.trim()?.takeIf { it.isNotBlank() }
  val phone = order.senderPhone?.trim()?.takeIf { it.isNotBlank() }
  return when {
    name != null && phone != null -> if (compact) "$name ($phone)" else "$name • $phone"
    name != null -> name
    phone != null -> phone
    else -> null
  }
}

@Composable
private fun AdminOrdersPipelineTab(
  allOrders: List<ActiveOrder>,
  ordersUiState: UiState<List<ActiveOrder>>,
  ordersAppError: AppError?,
  isInternetAvailable: Boolean,
  onRetrySync: () -> Unit,
  onAcceptOrder: (ActiveOrder) -> Unit,
  onRejectOrder: (ActiveOrder) -> Unit,
  onMarkReady: (ActiveOrder) -> Unit,
  onCompleteOrder: (ActiveOrder) -> Unit
) {
  var selectedStage by remember { mutableStateOf(AdminPipelineStage.PENDING) }

  val pendingOrders = remember(allOrders) {
    allOrders.filter {
      it.status !in listOf("READY", "OUT_FOR_DELIVERY", "COMPLETED", "REJECTED", "CANCELLED")
    }
  }

  val readyOrders = remember(allOrders) {
    allOrders.filter { it.status in listOf("READY", "OUT_FOR_DELIVERY") }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 20.dp, vertical = 8.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
    ) {
      // Top Section Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 0),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Orders",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )
        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = BrandBlue.copy(alpha = 0.1f)
        ) {
          Text(
            text = "${pendingOrders.size + readyOrders.size} Active",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = BrandBlue,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Exact 2-Option Segmented Bar: Pending | Ready
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1)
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
            AdminPipelineStage.READY to readyOrders.size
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
                  fontSize = 13.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSelected) TextOnSurface else TextSubdued
                )
                if (count > 0) {
                  Spacer(modifier = Modifier.width(6.dp))
                  Box(
                    modifier = Modifier
                      .clip(CircleShape)
                      .background(
                        if (isSelected) {
                          if (stage == AdminPipelineStage.READY) Color(0xFF10B981) else BrandBlue
                        } else {
                          Color.Black.copy(alpha = 0.08f)
                        }
                      )
                      .padding(horizontal = 7.dp, vertical = 1.dp)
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

      Spacer(modifier = Modifier.height(12.dp))
    }

    // Stage Content
    Box(modifier = Modifier.weight(1f)) {
      if ((ordersUiState is UiState.Error || !isInternetAvailable) && allOrders.isEmpty()) {
        val offlineOrRepoError = if (!isInternetAvailable) {
          AppError(
            title = "No Internet Connection",
            message = "Connect to the internet to receive and confirm customer orders.",
            category = ErrorCategory.NETWORK,
            actionLabel = "Try Again",
            canRetry = true
          )
        } else {
          ordersAppError ?: AppErrorMapper.fromThrowable(null, ErrorContext.ADMIN_ORDERS)
        }
        Box(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
        ) {
          AppErrorCard(
            error = offlineOrRepoError,
            onPrimaryAction = onRetrySync,
            showSupportOption = false,
            cardTestTag = "admin_orders_error_card",
            primaryActionTestTag = "admin_orders_retry_button"
          )
        }
      } else {
        Column(modifier = Modifier.fillMaxSize()) {
          if (ordersUiState is UiState.Error || !isInternetAvailable) {
            val isNetworkIssue = !isInternetAvailable || ordersAppError?.category == ErrorCategory.NETWORK
            AppInlineErrorBanner(
              title = if (!isInternetAvailable) {
                "No Internet Connection"
              } else {
                ordersAppError?.title ?: "Sync Interrupted"
              },
              message = if (!isInternetAvailable) {
                "Connect to the internet to confirm or receive new orders."
              } else {
                ordersAppError?.message ?: "Couldn't refresh live orders. Showing recent records."
              },
              isNetworkError = isNetworkIssue,
              onRetry = onRetrySync,
              testTag = "admin_orders_inline_error_banner",
              modifier = Modifier.padding(bottom = 10.dp)
            )
          }
          Box(modifier = Modifier.weight(1f)) {
            when (selectedStage) {
              AdminPipelineStage.PENDING -> {
                AdminPendingStageList(
                  orders = pendingOrders,
                  onAccept = onAcceptOrder,
                  onReject = onRejectOrder,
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
    }
  }
}

// ==========================================
// A. PENDING ORDERS (Incoming & In-Progress Orders)
// ==========================================
@Composable
private fun AdminPendingStageList(
  orders: List<ActiveOrder>,
  onAccept: (ActiveOrder) -> Unit,
  onReject: (ActiveOrder) -> Unit,
  onMarkReady: (ActiveOrder) -> Unit
) {
  if (orders.isEmpty()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(24.dp),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1, triggerKey = "pending_empty")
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
            text = "All customer orders have been handled. New and in-progress orders appear here until marked Ready.",
            fontSize = 12.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp
          )
        }
      }
    }
  } else {
    val pendingListState = rememberLazyListState()
    ScrollRevealContainer(listState = pendingListState) { viewportModifier ->
      LazyColumn(
        state = pendingListState,
        modifier = Modifier
          .fillMaxSize()
          .then(viewportModifier),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        itemsIndexed(orders, key = { _, order -> order.orderNumber }, contentType = { _, _ -> "admin_pending_order" }) { idx, order ->
          AdminPendingCustomerCard(
            order = order,
            onAccept = { onAccept(order) },
            onReject = { onReject(order) },
            onMarkReady = { onMarkReady(order) },
            modifier = Modifier.staggeredEntrance(
              index = if (idx < 5) idx else 1,
              triggerKey = "pending_${order.orderNumber}"
            )
          )
        }
      }
    }
  }
}

@Composable
private fun AdminPendingCustomerCard(
  order: ActiveOrder,
  onAccept: () -> Unit,
  onReject: () -> Unit,
  onMarkReady: () -> Unit,
  modifier: Modifier = Modifier
) {
  var isExpanded by remember { mutableStateOf(false) }
  val customerId = getAdminCustomerId(order)
  val awaitingApproval = order.paymentStatus == "PENDING_VERIFICATION" ||
    order.status in listOf("PENDING_PAYMENT", "PAYMENT_SUBMITTED")

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
    modifier = modifier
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
            if (customerId != null) {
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
            }

            Text(
              text = order.orderNumber,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
          }

          val customerSummary = formatAdminCustomerSummary(order)
          if (customerSummary != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = customerSummary,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface
            )
          }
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
            text = FormatUtils.formatTzs(order.totalSpent),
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
              val itemsSummaryLine = remember(order.items) {
                "${order.items.sumOf { it.quantity }} items: " + order.items.joinToString(", ") { "${it.name} x${it.quantity}" }
              }
              Text(
                text = itemsSummaryLine,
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
                  text = FormatUtils.formatTzs(item.totalPrice),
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
                val partyText = order.partySize?.let { "Table for $it guests" } ?: "Reservation"
                Text(
                  text = "Dine-In: $partyText (${order.reservationTime ?: "ASAP"})",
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
                  text = "Delivery to: ${order.deliveryAddress}",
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
              val paymentText = if (!order.paymentProvider.isNullOrBlank()) {
                "Payment: ${order.paymentProvider} (${order.paymentStatus})"
              } else {
                "Payment: ${order.paymentStatus}"
              }
              Text(
                text = paymentText,
                fontSize = 11.sp,
                color = TextSubdued
              )
              if (!order.refNumber.isNullOrBlank() && order.refNumber != order.orderNumber) {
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

      // 3. Stage Actions (Accept/Reject when awaiting approval, or Mark Ready once verified/preparing)
      if (awaitingApproval) {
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
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            shape = RoundedCornerShape(9999.dp),
            color = BrandBlue.copy(alpha = 0.12f)
          ) {
            Text(
              text = if (order.status == "PREPARING") "VERIFIED • QR ACTIVE" else "VERIFIED",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = BrandBlue,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
          }

          Button(
            onClick = onMarkReady,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .height(42.dp)
              .testTag("mark_ready_button_${order.orderNumber}")
          ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Mark Ready",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White
            )
          }
        }
      }
    }
  }
}

// ==========================================
// B. READY SECTION (Order Done & Customer Notified)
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
        .verticalScroll(rememberScrollState())
        .padding(24.dp),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1, triggerKey = "ready_empty")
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
            text = "No Ready Orders",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = "When an accepted order is marked Ready, it moves here and automatically notifies the customer.",
            fontSize = 12.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp
          )
        }
      }
    }
  } else {
    val readyListState = rememberLazyListState()
    ScrollRevealContainer(listState = readyListState) { viewportModifier ->
      LazyColumn(
        state = readyListState,
        modifier = Modifier
          .fillMaxSize()
          .then(viewportModifier),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
      itemsIndexed(orders, key = { _, order -> order.orderNumber }, contentType = { _, _ -> "admin_ready_order" }) { idx, order ->
        val customerId = getAdminCustomerId(order)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
          modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(
              index = if (idx < 5) idx else 1,
              triggerKey = "ready_${order.orderNumber}"
            )
            .testTag("ready_card_${order.orderNumber}")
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
                if (customerId != null) {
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

            val readyCustomerInfo = formatAdminCustomerSummary(order, compact = true)
            if (readyCustomerInfo != null) {
              Text(
                text = "Customer: $readyCustomerInfo",
                fontSize = 12.sp,
                color = TextSubdued
              )
            }

            // Items Summary
            Text(
              text = "Ready: " + order.items.joinToString(", ") { "${it.name} x${it.quantity}" },
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface
            )

            // Fulfillment details
            if (order.isDineIn) {
              val partyText = order.partySize?.let { " ($it guests)" } ?: ""
              Text(
                text = "Dine-In: Ready to serve at table$partyText",
                fontSize = 11.5.sp,
                color = BrandBlue,
                fontWeight = FontWeight.SemiBold
              )
            } else if (!order.deliveryAddress.isNullOrBlank()) {
              Text(
                text = "Delivery: ${order.deliveryAddress}",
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
}

// ==========================================
// 2. SCAN & LOOKUP TAB
// ==========================================
@Composable
private fun AdminScanCustomerTab(
  allOrders: List<ActiveOrder>,
  onOpenQrScanner: () -> Unit,
  onMarkReady: (ActiveOrder) -> Unit,
  onMarkCompleted: (ActiveOrder) -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }

  val filteredOrders = remember(searchQuery, allOrders) {
    val q = searchQuery.trim().lowercase()
    if (q.isBlank()) allOrders
    else allOrders.filter {
      val cleanQ = q.removePrefix("#")
      it.orderNumber.lowercase().contains(q) ||
      (cleanQ.isNotBlank() && it.orderNumber.lowercase().removePrefix("#").contains(cleanQ)) ||
      it.orderId.lowercase().contains(q) ||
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
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Text(
        text = "Order QR Verification & Lookup",
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface,
        modifier = Modifier.staggeredEntrance(index = 0)
      )

      // Scanner Viewfinder Card
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        shadowElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1)
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Box(
            modifier = Modifier
              .size(104.dp)
              .border(2.dp, BrandBlue, RoundedCornerShape(14.dp))
              .background(BackgroundCream),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.QrCodeScanner,
              contentDescription = "Order QR Scanner",
              tint = BrandBlue,
              modifier = Modifier.size(48.dp)
            )
          }

          Text(
            text = "Scan order QR code to verify pickup.",
            fontSize = 12.5.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center
          )

          Button(
            onClick = onOpenQrScanner,
            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("admin_scan_order_qr_button")
          ) {
            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Scan Order QR",
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White
            )
          }
        }
      }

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
          .staggeredEntrance(index = 2)
          .testTag("scan_search_input")
      )

      // Results Header
      Text(
        text = "Orders (${filteredOrders.size})",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface,
        modifier = Modifier.staggeredEntrance(index = 3)
      )
    }

    // Orders List
    val lookupListState = rememberLazyListState()
    val lookupWeightModifier = Modifier.weight(1f)
    ScrollRevealContainer(listState = lookupListState) { viewportModifier ->
      LazyColumn(
        state = lookupListState,
        modifier = lookupWeightModifier.then(viewportModifier),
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
        itemsIndexed(filteredOrders, key = { _, order -> order.orderNumber }, contentType = { _, _ -> "admin_lookup_order" }) { idx, order ->
          CleanLookupResultCard(
            order = order,
            onMarkReady = { onMarkReady(order) },
            onMarkCompleted = { onMarkCompleted(order) },
            modifier = Modifier.staggeredEntrance(
              index = if (idx < 5) idx else 1,
              triggerKey = "lookup_${order.orderNumber}"
            )
          )
        }
      }
    }
    }
  }
}

@Composable
private fun CleanLookupResultCard(
  order: ActiveOrder,
  onMarkReady: () -> Unit,
  onMarkCompleted: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
    modifier = modifier.fillMaxWidth().testTag("lookup_result_${order.orderNumber}")
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(text = order.orderNumber, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextOnSurface)
          val lookupCustomerInfo = formatAdminCustomerSummary(order, compact = true)
          if (lookupCustomerInfo != null) {
            Text(
              text = "Customer: $lookupCustomerInfo",
              fontSize = 11.5.sp,
              color = BrandBlue
            )
          }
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
