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
import androidx.compose.material.icons.filled.QrCodeScanner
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
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.CartDividerSubtle
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.CartSoftControlBg
import com.example.ui.theme.CartSurfaceCanvas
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
      .background(if (selectedTab == AdminNavTab.SETTINGS) SurfacePure else CartSurfaceCanvas)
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
        color = CartSoftControlBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, CartDividerSubtle),
        modifier = Modifier.testTag("admin_role_badge")
      ) {
        Text(
          text = "Admin",
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          color = CartInkPrimary,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
            color = CartInkPrimary,
            shadowElevation = 2.dp,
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
                    borderColor = CartInkPrimary,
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

private fun formatAdminCustomerSummary(order: ActiveOrder, compact: Boolean = false): String? {
  val name = order.senderName?.trim()?.takeIf { it.isNotBlank() }
  val phone = order.senderPhone?.trim()?.takeIf { it.isNotBlank() }
  return when {
    name != null && phone != null -> if (compact) "$name ($phone)" else "$name · $phone"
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
      // Minimal Header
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
          color = CartInkPrimary
        )
        Text(
          text = "${pendingOrders.size + readyOrders.size} active",
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Medium,
          color = CartMutedLabel
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Exact 2-Option Segmented Bar: Pending | Ready
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1)
          .height(44.dp)
          .clip(RoundedCornerShape(9999.dp))
          .background(CartSoftControlBg)
          .padding(3.dp)
          .testTag("admin_orders_pipeline_bar")
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(3.dp)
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
              shadowElevation = if (isSelected) 0.5.dp else 0.dp,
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
                  fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                  color = if (isSelected) CartInkPrimary else CartMutedLabel
                )
                if (count > 0) {
                  Spacer(modifier = Modifier.width(6.dp))
                  Box(
                    modifier = Modifier
                      .clip(CircleShape)
                      .background(if (isSelected) CartInkPrimary else Color.Black.copy(alpha = 0.08f))
                      .padding(horizontal = 7.dp, vertical = 1.dp)
                  ) {
                    Text(
                      text = "$count",
                      fontSize = 10.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (isSelected) SurfacePure else CartMutedLabel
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
        border = androidx.compose.foundation.BorderStroke(1.dp, CartDividerSubtle),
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
            tint = CartInkPrimary,
            modifier = Modifier.size(36.dp)
          )
          Text(
            text = "No Pending Orders",
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CartInkPrimary
          )
          Text(
            text = "New incoming orders appear here for payment confirmation and preparation.",
            fontSize = 12.5.sp,
            color = CartMutedLabel,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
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
              index = idx,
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
  val awaitingApproval = order.paymentStatus == "PENDING_VERIFICATION" ||
    order.status in listOf("PENDING_PAYMENT", "PAYMENT_SUBMITTED")

  val paymentDetailsLine = remember(order) {
    listOfNotNull(
      order.senderName?.trim()?.takeIf { it.isNotBlank() },
      order.senderPhone?.trim()?.takeIf { it.isNotBlank() },
      order.paymentProvider?.trim()?.takeIf { it.isNotBlank() },
      order.refNumber.trim().takeIf { it.isNotBlank() && it != order.orderNumber }?.let { "Ref $it" }
    ).joinToString(" · ")
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = 0.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, CartDividerSubtle),
    modifier = modifier
      .fillMaxWidth()
      .testTag("pending_card_${order.orderNumber}")
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // 1. Minimal Order Header: Order Number + Time | Amount
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = order.orderNumber,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary
          )
          if (order.orderedTime.isNotBlank()) {
            Text(
              text = "· ${order.orderedTime}",
              fontSize = 12.sp,
              color = CartMutedLabel,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
          text = FormatUtils.formatTzs(order.totalSpent),
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary
        )
      }

      // Direct real payment & sender details for quick verification (zero fake placeholders)
      if (paymentDetailsLine.isNotEmpty()) {
        Text(
          text = paymentDetailsLine,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Medium,
          color = CartMutedLabel,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }

      // 2. Minimalist Expandable Items Summary
      Surface(
        onClick = { isExpanded = !isExpanded },
        shape = RoundedCornerShape(12.dp),
        color = CartSoftControlBg,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("pending_inspect_${order.orderNumber}")
      ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            val totalItemCount = remember(order.items) { order.items.sumOf { it.quantity } }
            val itemsSummaryLine = remember(order.items, totalItemCount) {
              "$totalItemCount item${if (totalItemCount == 1) "" else "s"} · " +
                order.items.joinToString(", ") { "${it.name} x${it.quantity}" }
            }
            Text(
              text = itemsSummaryLine,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Medium,
              color = CartInkPrimary,
              maxLines = if (isExpanded) Int.MAX_VALUE else 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
              imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
              contentDescription = if (isExpanded) "Collapse" else "Expand to inspect",
              tint = CartMutedLabel,
              modifier = Modifier.size(18.dp)
            )
          }

          if (isExpanded) {
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = CartDividerSubtle)
            Spacer(modifier = Modifier.height(8.dp))

            order.items.forEach { item ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${item.name} x${item.quantity}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = CartInkPrimary
                  )
                  if (!item.selectedOption.isNullOrBlank()) {
                    Text(
                      text = item.selectedOption,
                      fontSize = 11.sp,
                      color = CartMutedLabel
                    )
                  }
                }
                Text(
                  text = FormatUtils.formatTzs(item.totalPrice),
                  fontSize = 12.sp,
                  color = CartMutedLabel
                )
              }
            }

            if (order.isDineIn) {
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  Icons.Default.TableRestaurant,
                  contentDescription = null,
                  tint = CartInkPrimary,
                  modifier = Modifier.size(14.dp)
                )
                val partyText = order.partySize?.let { "$it guests" } ?: "Reservation"
                Text(
                  text = "Dine-In · $partyText (${order.reservationTime ?: "ASAP"})",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Medium,
                  color = CartInkPrimary
                )
              }
            } else if (!order.deliveryAddress.isNullOrBlank()) {
              Spacer(modifier = Modifier.height(6.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  Icons.Default.DeliveryDining,
                  contentDescription = null,
                  tint = CartMutedLabel,
                  modifier = Modifier.size(14.dp)
                )
                Text(
                  text = order.deliveryAddress,
                  fontSize = 11.5.sp,
                  color = CartMutedLabel
                )
              }
            }
          }
        }
      }

      // 3. Streamlined Action Row
      if (awaitingApproval) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          OutlinedButton(
            onClick = onReject,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CartInkPrimary),
            border = androidx.compose.foundation.BorderStroke(1.dp, CartDividerSubtle),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 44.dp)
              .testTag("reject_button_${order.orderNumber}")
          ) {
            Text(text = "Decline", fontSize = 13.sp, fontWeight = FontWeight.Medium)
          }

          Button(
            onClick = onAccept,
            colors = ButtonDefaults.buttonColors(
              containerColor = CartInkPrimary,
              contentColor = SurfacePure
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .weight(2f)
              .heightIn(min = 44.dp)
              .testTag("accept_button_${order.orderNumber}")
          ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Accept Payment",
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Check,
              contentDescription = null,
              tint = CartMutedLabel,
              modifier = Modifier.size(14.dp)
            )
            Text(
              text = "Payment verified",
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              color = CartMutedLabel
            )
          }

          Button(
            onClick = onMarkReady,
            colors = ButtonDefaults.buttonColors(
              containerColor = CartInkPrimary,
              contentColor = SurfacePure
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .heightIn(min = 44.dp)
              .testTag("mark_ready_button_${order.orderNumber}")
          ) {
            Text(
              text = "Mark Ready",
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
      }
    }
  }
}

// ==========================================
// B. READY SECTION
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
        border = androidx.compose.foundation.BorderStroke(1.dp, CartDividerSubtle),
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
            tint = CartInkPrimary,
            modifier = Modifier.size(36.dp)
          )
          Text(
            text = "No Ready Orders",
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CartInkPrimary
          )
          Text(
            text = "Orders marked Ready appear here until handover is completed.",
            fontSize = 12.5.sp,
            color = CartMutedLabel,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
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
        itemsIndexed(
          orders,
          key = { _, order -> order.orderNumber },
          contentType = { _, _ -> "admin_ready_order" }
        ) { idx, order ->
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfacePure,
            shadowElevation = 0.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, CartDividerSubtle),
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(
                index = idx,
                triggerKey = "ready_${order.orderNumber}"
              )
              .testTag("ready_card_${order.orderNumber}")
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = order.orderNumber,
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  color = CartInkPrimary
                )

                Surface(
                  shape = RoundedCornerShape(9999.dp),
                  color = CartSoftControlBg
                ) {
                  Text(
                    text = "Ready",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CartInkPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                  )
                }
              }

              val readyCustomerInfo = formatAdminCustomerSummary(order)
              if (readyCustomerInfo != null) {
                Text(
                  text = readyCustomerInfo,
                  fontSize = 12.5.sp,
                  color = CartMutedLabel
                )
              }

              Text(
                text = order.items.joinToString(", ") { "${it.name} x${it.quantity}" },
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = CartInkPrimary
              )

              if (order.isDineIn) {
                val partyText = order.partySize?.let { " · $it guests" } ?: ""
                Text(
                  text = "Dine-In$partyText",
                  fontSize = 12.sp,
                  color = CartMutedLabel
                )
              } else if (!order.deliveryAddress.isNullOrBlank()) {
                Text(
                  text = order.deliveryAddress,
                  fontSize = 12.sp,
                  color = CartMutedLabel
                )
              }

              Button(
                onClick = { onComplete(order) },
                colors = ButtonDefaults.buttonColors(
                  containerColor = CartInkPrimary,
                  contentColor = SurfacePure
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 46.dp)
                  .testTag("complete_handover_button_${order.orderNumber}")
              ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Complete Order",
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold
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
      .padding(horizontal = 20.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        text = "Scan & Lookup",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = CartInkPrimary,
        modifier = Modifier.staggeredEntrance(index = 0)
      )

      Button(
        onClick = onOpenQrScanner,
        colors = ButtonDefaults.buttonColors(
          containerColor = CartInkPrimary,
          contentColor = SurfacePure
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
          .staggeredEntrance(index = 1)
          .testTag("admin_scan_order_qr_button")
      ) {
        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Scan Order QR",
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold
        )
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search order #, ref, or phone", fontSize = 13.sp, color = CartMutedLabel) },
        leadingIcon = {
          Icon(Icons.Default.Search, contentDescription = null, tint = CartMutedLabel)
        },
        trailingIcon = {
          if (searchQuery.isNotBlank()) {
            IconButton(onClick = { searchQuery = "" }) {
              Icon(Icons.Default.Close, contentDescription = "Clear", tint = CartMutedLabel)
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = CartInkPrimary,
          unfocusedBorderColor = CartDividerSubtle,
          focusedContainerColor = SurfacePure,
          unfocusedContainerColor = SurfacePure
        ),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 2)
          .testTag("scan_search_input")
      )

      Text(
        text = "Orders (${filteredOrders.size})",
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = CartMutedLabel,
        modifier = Modifier.staggeredEntrance(index = 3)
      )
    }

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
                color = CartMutedLabel
              )
            }
          }
        } else {
          itemsIndexed(
            filteredOrders,
            key = { _, order -> order.orderNumber },
            contentType = { _, _ -> "admin_lookup_order" }
          ) { idx, order ->
            CleanLookupResultCard(
              order = order,
              onMarkReady = { onMarkReady(order) },
              onMarkCompleted = { onMarkCompleted(order) },
              modifier = Modifier.staggeredEntrance(
                index = 4 + idx,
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
    shadowElevation = 0.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, CartDividerSubtle),
    modifier = modifier
      .fillMaxWidth()
      .testTag("lookup_result_${order.orderNumber}")
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = order.orderNumber,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary
          )
          val lookupCustomerInfo = formatAdminCustomerSummary(order)
          if (lookupCustomerInfo != null) {
            Text(
              text = lookupCustomerInfo,
              fontSize = 12.sp,
              color = CartMutedLabel
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = CartSoftControlBg
        ) {
          Text(
            text = order.status,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CartInkPrimary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
          )
        }
      }

      Text(
        text = order.items.joinToString(", ") { "${it.name} x${it.quantity}" },
        fontSize = 12.5.sp,
        color = CartMutedLabel
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        if (order.status != "READY" && order.status != "COMPLETED") {
          OutlinedButton(
            onClick = onMarkReady,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = CartInkPrimary),
            border = androidx.compose.foundation.BorderStroke(1.dp, CartDividerSubtle),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 42.dp)
          ) {
            Text("Mark Ready", fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
          }
        }

        Button(
          onClick = onMarkCompleted,
          colors = ButtonDefaults.buttonColors(
            containerColor = CartInkPrimary,
            contentColor = SurfacePure
          ),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 42.dp)
        ) {
          Text("Complete", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}
