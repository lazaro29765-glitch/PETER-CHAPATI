package com.example.ui.orders

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.data.OrderRepository
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.OrderQrTokenDoc
import com.example.data.firebase.UiState
import com.example.model.ActiveOrder
import com.example.model.PastOrder
import com.example.ui.components.AppErrorCard
import com.example.ui.components.AppFloatingBottomBar
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.AppPullToRefreshBox
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.components.staggeredEntrance
import com.example.ui.home.NavigationTab
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CartCanvasLight
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.CartSoftControlBg
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils
import com.example.util.NetworkConnectivityObserver
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val completedOrderDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMMM yyyy", Locale.US)
}

enum class OrdersTabMode {
  ACTIVE,
  COMPLETED,
  CANCELLED
}

private fun isCancelledOrRejected(order: ActiveOrder): Boolean {
  val upperStatus = order.status.trim().uppercase(Locale.US)
  val upperPayment = order.paymentStatus.trim().uppercase(Locale.US)
  return upperStatus in listOf("CANCELLED", "REJECTED") || upperPayment == "REJECTED"
}

@Composable
fun OrdersScreen(
  activeOrders: List<ActiveOrder> = emptyList(),
  activeOrder: ActiveOrder? = null,
  onNavigateTab: (NavigationTab) -> Unit,
  onBack: () -> Unit,
  onBrowseMenus: () -> Unit = {},
  onReorder: (String) -> Unit = {},
  onCompleteActiveOrder: (ActiveOrder) -> Unit = {},
  cartItemCount: Int = 0,
  tokenFlowProvider: ((String) -> Flow<Result<OrderQrTokenDoc?>>)? = null,
  skipFirestoreForTest: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var selectedMode by remember { mutableStateOf(OrdersTabMode.ACTIVE) }
  var selectedTrackOrder by remember { mutableStateOf<ActiveOrder?>(null) }
  var selectedReceiptOrder by remember { mutableStateOf<PastOrder?>(null) }
  var selectedQrOrder by remember { mutableStateOf<ActiveOrder?>(null) }
  var selectedReadyContactOrder by remember { mutableStateOf<ActiveOrder?>(null) }
  var orderPendingDelete by remember { mutableStateOf<ActiveOrder?>(null) }
  var isDeletingOrder by remember { mutableStateOf(false) }
  var deleteErrorMessage by remember { mutableStateOf<String?>(null) }
  var locallyDeletedOrderKeys by remember { mutableStateOf(setOf<String>()) }
  var currentNowMillis by remember { mutableLongStateOf(OrderRepository.currentTimeMillis()) }
  var isRefreshing by remember { mutableStateOf(false) }

  val liveOrders by OrderRepository.activeOrdersFlow.collectAsState()
  val livePastOrders by OrderRepository.pastOrdersFlow.collectAsState()
  val liveCancelledOrders by OrderRepository.cancelledOrdersFlow.collectAsState()
  val ordersUiState by OrderRepository.ordersUiState.collectAsState()
  val ordersAppError by OrderRepository.ordersAppError.collectAsState()
  val isInternetAvailable by NetworkConnectivityObserver.rememberIsInternetAvailable()
  var localActiveOrders by remember { mutableStateOf(OrderRepository.getActiveOrders(context)) }

  LaunchedEffect(Unit) {
    OrderRepository.initIfNeeded(context)
    OrderRepository.checkAndExpireReadyOrders(context)
    localActiveOrders = OrderRepository.syncFromStorage(context)
    currentNowMillis = OrderRepository.currentTimeMillis()
  }

  LaunchedEffect(Unit) {
    while (true) {
      delay(10_000L)
      currentNowMillis = OrderRepository.currentTimeMillis()
      OrderRepository.checkAndExpireReadyOrders(context)
      val latest = OrderRepository.getActiveOrders(context)
      if (latest != localActiveOrders) {
        localActiveOrders = latest
      }
    }
  }

  LaunchedEffect(liveOrders) {
    OrderRepository.checkAndExpireReadyOrders(context)
    if (liveOrders.isNotEmpty() || OrderRepository.getActiveOrders(context).isEmpty()) {
      localActiveOrders = liveOrders
    }
  }

  val passedOrders = remember(activeOrders, activeOrder) {
    if (activeOrders.isNotEmpty()) activeOrders
    else if (activeOrder != null) listOf(activeOrder)
    else emptyList()
  }

  val currentActiveOrders = remember(localActiveOrders, liveOrders, passedOrders, locallyDeletedOrderKeys) {
    val source = when {
      liveOrders.isNotEmpty() -> liveOrders
      localActiveOrders.isNotEmpty() -> localActiveOrders
      passedOrders.isNotEmpty() -> passedOrders
      else -> OrderRepository.getActiveOrders(context)
    }
    source.filterNot { order ->
      val key = order.orderId.ifBlank { order.orderNumber }
      order.status.equals("COMPLETED", ignoreCase = true) ||
        isCancelledOrRejected(order) ||
        key in locallyDeletedOrderKeys ||
        order.orderNumber in locallyDeletedOrderKeys
    }
  }

  val completedOrders = remember(livePastOrders, passedOrders, currentActiveOrders) {
    val repoPast = if (livePastOrders.isNotEmpty()) livePastOrders else OrderRepository.getPastOrders(context)
    val passedCompleted = passedOrders
      .filter { it.status.equals("COMPLETED", ignoreCase = true) }
      .map { completed ->
        PastOrder(
          id = completed.orderId.ifBlank { completed.orderNumber },
          orderNumber = completed.orderNumber,
          status = if (completed.isDineIn) "Seated / Completed" else "Delivered",
          isDelivered = true,
          timeText = completed.orderedTime,
          priceTzs = "TZS ${FormatUtils.formatNumber(completed.totalSpent)}",
          paymentInfo = listOfNotNull(completed.paymentProvider, completed.senderName).joinToString(" • "),
          fulfillmentSummary = if (completed.isDineIn) "Dine-in Reservation" else "Delivery",
          itemsSummary = completed.items.joinToString(", ") { "${it.name} x${it.quantity}" },
          dateCompletedMillis = completed.createdAtMillis ?: System.currentTimeMillis(),
          totalAmountTzs = completed.totalSpent,
          items = completed.items,
          customerName = completed.senderName.orEmpty()
        )
      }
    (repoPast + passedCompleted)
      .distinctBy { it.orderNumber.ifBlank { it.id } }
      .sortedByDescending { it.dateCompletedMillis }
  }

  val cancelledOrders = remember(liveCancelledOrders, passedOrders) {
    val repoCancelled = if (liveCancelledOrders.isNotEmpty()) {
      liveCancelledOrders
    } else {
      OrderRepository.getCancelledOrders(context)
    }
    val passedCancelled = passedOrders.filter(::isCancelledOrRejected)
    (repoCancelled + passedCancelled)
      .distinctBy { it.orderNumber.ifBlank { it.orderId } }
      .sortedWith(
        compareByDescending<ActiveOrder> { it.createdAtMillis ?: 0L }
          .thenByDescending { it.orderNumber }
      )
  }

  // Keep track sheet live-synced if status changes while sheet is open
  val liveTrackOrder = remember(selectedTrackOrder, currentActiveOrders, cancelledOrders) {
    val current = selectedTrackOrder ?: return@remember null
    val keyId = current.orderId.ifBlank { current.orderNumber }
    currentActiveOrders.firstOrNull {
      (it.orderId.isNotBlank() && it.orderId == keyId) || it.orderNumber == current.orderNumber
    } ?: cancelledOrders.firstOrNull {
      (it.orderId.isNotBlank() && it.orderId == keyId) || it.orderNumber == current.orderNumber
    } ?: current
  }

  Box(modifier = modifier.fillMaxSize()) {
    if (selectedQrOrder != null) {
      OrderQrScreen(
        order = selectedQrOrder!!,
        onBack = { selectedQrOrder = null },
        tokenFlowProvider = tokenFlowProvider,
        modifier = Modifier.fillMaxSize()
      )
    } else {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(CartCanvasLight)
          .testTag("orders_screen_root")
      ) {
        AppPullToRefreshBox(
          isRefreshing = isRefreshing,
          onRefresh = {
            if (isRefreshing) return@AppPullToRefreshBox
            isRefreshing = true
            coroutineScope.launch {
              val startMs = System.currentTimeMillis()
              try {
                OrderRepository.refreshFromServer(context)
                OrderRepository.checkAndExpireReadyOrders(context)
                localActiveOrders = OrderRepository.syncFromStorage(context)
                val elapsed = System.currentTimeMillis() - startMs
                if (elapsed < 380L) delay(380L - elapsed)
              } finally {
                isRefreshing = false
              }
            }
          },
          indicatorModifier = Modifier.statusBarsPadding(),
          testTag = "orders_pull_to_refresh",
          modifier = Modifier.fillMaxSize()
        ) {
          val ordersScrollState = rememberScrollState()
          LaunchedEffect(selectedMode) {
            ordersScrollState.scrollTo(0)
          }
          ScrollRevealContainer(scrollState = ordersScrollState) { viewportModifier ->
            Column(
              modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = 88.dp)
                .then(viewportModifier)
                .verticalScroll(ordersScrollState)
                .padding(bottom = 16.dp)
            ) {
              // 1. Centered "My Orders" Header with Soft Circular Back Button
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .staggeredEntrance(index = 0)
                  .padding(horizontal = 20.dp, vertical = 10.dp)
              ) {
                Surface(
                  shape = CircleShape,
                  color = CartSoftControlBg,
                  modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(44.dp)
                ) {
                  IconButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxSize().testTag("orders_back_button")
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                      contentDescription = "Go back",
                      tint = CartInkPrimary,
                      modifier = Modifier.size(19.dp)
                    )
                  }
                }

                Text(
                  text = "My Orders",
                  fontSize = 18.sp,
                  fontWeight = FontWeight.Bold,
                  color = CartInkPrimary,
                  letterSpacing = (-0.3).sp,
                  modifier = Modifier.align(Alignment.Center)
                )
              }

              val orderCountSubtitle = when (selectedMode) {
                OrdersTabMode.ACTIVE -> "${currentActiveOrders.size} ${if (currentActiveOrders.size == 1) "order" else "orders"} placed"
                OrdersTabMode.COMPLETED -> "${completedOrders.size} ${if (completedOrders.size == 1) "order" else "orders"} completed"
                OrdersTabMode.CANCELLED -> "${cancelledOrders.size} ${if (cancelledOrders.size == 1) "order" else "orders"} cancelled"
              }
              Text(
                text = orderCountSubtitle,
                fontSize = 13.sp,
                color = CartMutedLabel,
                modifier = Modifier
                  .staggeredEntrance(index = 1)
                  .padding(horizontal = 20.dp, vertical = 4.dp)
                  .testTag("orders_count_subtitle")
              )

              Spacer(modifier = Modifier.height(8.dp))

              // 2. Three-Tab Segmented Control (Active | Completed | Cancelled)
              OrdersThreeTabBar(
                selectedMode = selectedMode,
                activeCount = currentActiveOrders.size,
                completedCount = completedOrders.size,
                cancelledCount = cancelledOrders.size,
                onSelectMode = { selectedMode = it },
                modifier = Modifier
                  .staggeredEntrance(index = 2)
                  .padding(horizontal = 20.dp)
              )

              Spacer(modifier = Modifier.height(16.dp))

              // 3. Dynamic Tab Content
              Crossfade(
                targetState = selectedMode,
                animationSpec = tween(150),
                label = "orders_mode_crossfade"
              ) { mode ->
                when (mode) {
                  OrdersTabMode.ACTIVE -> {
                    when {
                      (ordersUiState is UiState.Error || !isInternetAvailable) && currentActiveOrders.isEmpty() -> {
                        val offlineOrRepoError = if (!isInternetAvailable) {
                          AppError(
                            title = "No Internet Connection",
                            message = "Connect to the internet to track live orders and updates.",
                            category = ErrorCategory.NETWORK,
                            actionLabel = "Try Again",
                            canRetry = true
                          )
                        } else {
                          ordersAppError ?: AppErrorMapper.fromThrowable(null, ErrorContext.ORDERS)
                        }
                        AppErrorCard(
                          error = offlineOrRepoError,
                          onPrimaryAction = { OrderRepository.retrySync(context) },
                          showSupportOption = true,
                          cardTestTag = "orders_error_card",
                          primaryActionTestTag = "orders_retry_button",
                          modifier = Modifier.padding(horizontal = 20.dp)
                        )
                      }

                      ordersUiState is UiState.Loading && currentActiveOrders.isEmpty() -> {
                        Box(
                          modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 44.dp)
                            .testTag("orders_loading_indicator"),
                          contentAlignment = Alignment.Center
                        ) {
                          CircularProgressIndicator(
                            color = BrandBlue,
                            strokeWidth = 3.dp,
                            modifier = Modifier
                              .size(36.dp)
                              .semantics { contentDescription = "Loading your orders" }
                              .testTag("orders_loading_spinner")
                          )
                        }
                      }

                      currentActiveOrders.isEmpty() -> {
                        EmptyActiveOrdersView(onBrowseMenus = onBrowseMenus)
                      }

                      else -> {
                        Column(
                          modifier = Modifier
                            .fillMaxWidth()
                            .testTag("active_orders_view"),
                          verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                          if (deleteErrorMessage != null) {
                            AppInlineErrorBanner(
                              title = "Cannot Delete Order",
                              message = deleteErrorMessage!!,
                              isNetworkError = false,
                              onDismiss = { deleteErrorMessage = null },
                              testTag = "orders_delete_error_banner",
                              modifier = Modifier.padding(horizontal = 20.dp)
                            )
                          }
                          if (ordersUiState is UiState.Error || !isInternetAvailable) {
                            val isNetworkIssue = !isInternetAvailable || ordersAppError?.category == ErrorCategory.NETWORK
                            AppInlineErrorBanner(
                              title = if (!isInternetAvailable) {
                                "No Internet Connection"
                              } else {
                                ordersAppError?.title ?: "Couldn't Refresh Orders"
                              },
                              message = if (!isInternetAvailable) {
                                "Showing your last loaded orders. Connect to the internet for live status updates."
                              } else {
                                ordersAppError?.message
                                  ?: "Showing your last loaded orders. Check your connection and try again."
                              },
                              isNetworkError = isNetworkIssue,
                              onRetry = { OrderRepository.retrySync(context) },
                              testTag = "orders_inline_error_banner",
                              modifier = Modifier.padding(horizontal = 20.dp)
                            )
                          }
                          currentActiveOrders.forEachIndexed { idx, order ->
                            key(order.orderId.ifBlank { order.orderNumber }) {
                              val canDeleteThisOrder = remember(order, currentNowMillis) {
                                OrderRepository.canDeletePlacedOrder(order, currentNowMillis)
                              }
                              ActiveOrderCardView(
                                activeOrder = order,
                                canDeleteOrder = canDeleteThisOrder,
                                onDeleteOrder = {
                                  deleteErrorMessage = null
                                  orderPendingDelete = order
                                },
                                onShowOrderQr = if (com.example.data.firebase.OrderQrEligibility.isEligibleForCustomerQr(order)) {
                                  { selectedQrOrder = order }
                                } else {
                                  null
                                },
                                onReadyClick = { selectedReadyContactOrder = order },
                                modifier = Modifier.staggeredEntrance(
                                  index = 3 + idx,
                                  triggerKey = order.orderNumber
                                )
                              )
                            }
                          }
                        }
                      }
                    }
                  }

                  OrdersTabMode.COMPLETED -> {
                    CompletedOrdersView(
                      pastOrders = completedOrders,
                      isOffline = !isInternetAvailable,
                      onRetrySync = { OrderRepository.retrySync(context) },
                      onReorder = onReorder,
                      onViewDetails = { selectedReceiptOrder = it },
                      onBrowseMenus = onBrowseMenus
                    )
                  }

                  OrdersTabMode.CANCELLED -> {
                    CancelledOrdersView(
                      cancelledOrders = cancelledOrders,
                      isOffline = !isInternetAvailable,
                      onRetrySync = { OrderRepository.retrySync(context) },
                      onViewDetails = { selectedTrackOrder = it },
                      onBrowseMenus = onBrowseMenus
                    )
                  }
                }
              }
            }
          }
        }

        // Floating Bottom Navigation Bar
        AppFloatingBottomBar(
          selectedTab = NavigationTab.ORDERS,
          onSelectTab = onNavigateTab,
          cartItemCount = cartItemCount,
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
        )

        // Pull-up Tracking & Details Sheet (Active & Cancelled Orders)
        AnimatedVisibility(
          visible = liveTrackOrder != null,
          enter = fadeIn(tween(180)),
          exit = fadeOut(tween(150))
        ) {
          liveTrackOrder?.let { detailOrder ->
            ActiveOrderDetailPullUpSheet(
              order = detailOrder,
              onShowOrderQr = if (com.example.data.firebase.OrderQrEligibility.isEligibleForCustomerQr(detailOrder)) {
                {
                  selectedTrackOrder = null
                  selectedQrOrder = detailOrder
                }
              } else {
                null
              },
              onDismiss = { selectedTrackOrder = null }
            )
          }
        }

        // Pull-up Receipt & Order Again Sheet (Completed Orders)
        AnimatedVisibility(
          visible = selectedReceiptOrder != null,
          enter = fadeIn(tween(180)),
          exit = fadeOut(tween(150))
        ) {
          selectedReceiptOrder?.let { pastOrder ->
            RecentOrderDetailPullUpSheet(
              order = pastOrder,
              tokenFlowProvider = tokenFlowProvider,
              onReorder = {
                selectedReceiptOrder = null
                onReorder(pastOrder.id)
              },
              onDismiss = { selectedReceiptOrder = null }
            )
          }
        }

        // Slide-up Kitchen Contact Sheet when Ready button is tapped
        AnimatedVisibility(
          visible = selectedReadyContactOrder != null,
          enter = fadeIn(tween(180)),
          exit = fadeOut(tween(150))
        ) {
          selectedReadyContactOrder?.let { readyOrder ->
            ReadyOrderContactPullUpSheet(
              order = readyOrder,
              onDismiss = { selectedReadyContactOrder = null }
            )
          }
        }

        orderPendingDelete?.let { pendingOrder ->
          AlertDialog(
            onDismissRequest = { if (!isDeletingOrder) orderPendingDelete = null },
            title = {
              Text(
                text = "Delete Order ${pendingOrder.orderNumber}?",
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
            },
            text = {
              Text(
                text = "Placed orders can be deleted anytime up to 1 hour before the 6:00 PM cooking time.",
                fontSize = 13.5.sp,
                color = TextSubdued
              )
            },
            confirmButton = {
              Button(
                onClick = {
                  if (isDeletingOrder) return@Button
                  isDeletingOrder = true
                  val latestNow = OrderRepository.currentTimeMillis()
                  coroutineScope.launch {
                    val result = OrderRepository.deletePlacedOrder(
                      context = context,
                      order = pendingOrder,
                      skipFirestoreForTest = skipFirestoreForTest,
                      nowMillis = latestNow
                    )
                    isDeletingOrder = false
                    result.onSuccess {
                      val key = pendingOrder.orderId.ifBlank { pendingOrder.orderNumber }
                      locallyDeletedOrderKeys = locallyDeletedOrderKeys + key + pendingOrder.orderNumber
                      orderPendingDelete = null
                      deleteErrorMessage = null
                      localActiveOrders = OrderRepository.getActiveOrders(context)
                    }.onFailure { err ->
                      orderPendingDelete = null
                      deleteErrorMessage = err.message ?: "Unable to delete this order right now."
                    }
                  }
                },
                enabled = !isDeletingOrder,
                colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
                modifier = Modifier.testTag("confirm_delete_order_button")
              ) {
                Text(
                  text = if (isDeletingOrder) "Deleting..." else "Delete",
                  color = SurfacePure,
                  fontWeight = FontWeight.Bold
                )
              }
            },
            dismissButton = {
              OutlinedButton(
                onClick = { if (!isDeletingOrder) orderPendingDelete = null },
                modifier = Modifier.testTag("cancel_delete_order_button")
              ) {
                Text("Keep Order", color = TextOnSurface)
              }
            },
            modifier = Modifier.testTag("delete_order_confirm_dialog")
          )
        }
      }
    }
  }
}

@Composable
private fun OrdersThreeTabBar(
  selectedMode: OrdersTabMode,
  activeCount: Int,
  completedCount: Int,
  cancelledCount: Int,
  onSelectMode: (OrdersTabMode) -> Unit,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(48.dp)
      .clip(RoundedCornerShape(9999.dp))
      .background(CartSoftControlBg)
      .padding(4.dp)
      .testTag("orders_mode_segmented_bar")
  ) {
    Row(
      modifier = Modifier.fillMaxSize(),
      horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      OrdersTabChip(
        label = "Active",
        count = activeCount,
        selected = selectedMode == OrdersTabMode.ACTIVE,
        accentBadge = BrandBlue,
        onClick = { onSelectMode(OrdersTabMode.ACTIVE) },
        testTag = "tab_active_orders",
        modifier = Modifier.weight(1f)
      )
      OrdersTabChip(
        label = "Completed",
        count = completedCount,
        selected = selectedMode == OrdersTabMode.COMPLETED,
        accentBadge = BrandBlue,
        onClick = { onSelectMode(OrdersTabMode.COMPLETED) },
        testTag = "tab_completed_orders",
        modifier = Modifier.weight(1f)
      )
      OrdersTabChip(
        label = "Cancelled",
        count = cancelledCount,
        selected = selectedMode == OrdersTabMode.CANCELLED,
        accentBadge = CartInkPrimary,
        onClick = { onSelectMode(OrdersTabMode.CANCELLED) },
        testTag = "tab_cancelled_orders",
        modifier = Modifier.weight(1f)
      )
    }
  }
}

@Composable
private fun OrdersTabChip(
  label: String,
  count: Int,
  selected: Boolean,
  accentBadge: Color,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(9999.dp),
    color = if (selected) SurfacePure else Color.Transparent,
    shadowElevation = if (selected) 2.dp else 0.dp,
    modifier = modifier
      .fillMaxSize()
      .testTag(testTag)
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 6.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = label,
        fontSize = 12.5.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) TextOnSurface else TextSubdued,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
      )
      if (count > 0) {
        Spacer(modifier = Modifier.size(5.dp))
        val countText = count.toString()
        val isCircularCount = countText.length <= 2
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .then(
              if (isCircularCount) {
                Modifier
                  .size(19.dp)
                  .clip(CircleShape)
              } else {
                Modifier
                  .defaultMinSize(minWidth = 19.dp, minHeight = 19.dp)
                  .clip(RoundedCornerShape(9999.dp))
              }
            )
            .background(if (selected) accentBadge else Color.Black.copy(alpha = 0.08f))
            .then(if (isCircularCount) Modifier else Modifier.padding(horizontal = 5.dp))
            .testTag("${testTag}_count_badge")
        ) {
          Text(
            text = countText,
            fontSize = if (countText.length >= 2) 9.sp else 10.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) SurfacePure else TextSubdued,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false
          )
        }
      }
    }
  }
}

@Composable
internal fun EmptySectionLottieView(
  title: String,
  guidance: String,
  actionLabel: String,
  onAction: () -> Unit,
  lottieRes: Int = R.raw.empty_state_orders,
  lottieContentDescription: String = title,
  lottieTestTag: String,
  actionTestTag: String,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
  val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(lottieRes))
  val animatedProgress by animateLottieCompositionAsState(
    composition = composition,
    iterations = LottieConstants.IterateForever,
    isPlaying = !reduceMotion
  )
  val displayProgress = if (reduceMotion) 0.35f else animatedProgress

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp, vertical = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .staggeredEntrance(index = 0, triggerKey = lottieTestTag)
        .size(148.dp)
        .semantics { contentDescription = lottieContentDescription }
        .testTag(lottieTestTag)
    ) {
      LottieAnimation(
        composition = composition,
        progress = { displayProgress },
        modifier = Modifier.fillMaxSize()
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    Text(
      text = title,
      fontSize = 19.sp,
      fontWeight = FontWeight.Bold,
      color = TextOnSurface,
      letterSpacing = (-0.4).sp,
      textAlign = TextAlign.Center,
      modifier = Modifier.staggeredEntrance(index = 1, triggerKey = lottieTestTag)
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = guidance,
      fontSize = 13.5.sp,
      color = TextSubdued,
      textAlign = TextAlign.Center,
      lineHeight = 20.sp,
      modifier = Modifier
        .staggeredEntrance(index = 2, triggerKey = lottieTestTag)
        .padding(horizontal = 12.dp)
    )

    Spacer(modifier = Modifier.height(22.dp))

    Button(
      onClick = onAction,
      shape = RoundedCornerShape(9999.dp),
      colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
      contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
      modifier = Modifier
        .defaultMinSize(minHeight = 48.dp)
        .staggeredEntrance(index = 3, triggerKey = lottieTestTag)
        .testTag(actionTestTag)
    ) {
      Text(text = actionLabel, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
fun EmptyActiveOrdersView(
  onBrowseMenus: () -> Unit,
  modifier: Modifier = Modifier,
) {
  EmptySectionLottieView(
    title = "No active orders",
    guidance = "Browse the menu, add your favorite chapatis or meals to cart, and checkout to track live progress here.",
    actionLabel = "Browse our menus",
    onAction = onBrowseMenus,
    lottieContentDescription = "No active orders animation",
    lottieTestTag = "orders_empty_lottie",
    actionTestTag = "orders_browse_menus_button",
    modifier = modifier
  )
}

@Composable
private fun CompletedOrdersView(
  pastOrders: List<PastOrder>,
  isOffline: Boolean,
  onRetrySync: () -> Unit,
  onReorder: (String) -> Unit,
  onViewDetails: (PastOrder) -> Unit,
  onBrowseMenus: () -> Unit,
  modifier: Modifier = Modifier
) {
  val groupedOrders = remember(pastOrders) {
    val calNow = Calendar.getInstance()
    val nowYear = calNow.get(Calendar.YEAR)
    val nowDay = calNow.get(Calendar.DAY_OF_YEAR)
    val calYesterday = (calNow.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    val yesterdayYear = calYesterday.get(Calendar.YEAR)
    val yesterdayDay = calYesterday.get(Calendar.DAY_OF_YEAR)
    val calOrder = Calendar.getInstance()
    val dateFormat = completedOrderDateFormatter.get() ?: SimpleDateFormat("d MMMM yyyy", Locale.US)

    pastOrders.groupBy { order ->
      calOrder.timeInMillis = order.dateCompletedMillis
      val orderYear = calOrder.get(Calendar.YEAR)
      val orderDay = calOrder.get(Calendar.DAY_OF_YEAR)
      when {
        nowYear == orderYear && nowDay == orderDay -> "Today"
        yesterdayYear == orderYear && yesterdayDay == orderDay -> "Yesterday"
        else -> dateFormat.format(Date(order.dateCompletedMillis))
      }
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .testTag("completed_orders_view"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    if (isOffline) {
      AppInlineErrorBanner(
        title = "No Internet Connection",
        message = "Connect to the internet to refresh completed orders and receipts.",
        isNetworkError = true,
        onRetry = onRetrySync,
        testTag = "orders_offline_banner"
      )
    }

    if (pastOrders.isEmpty()) {
      EmptySectionLottieView(
        title = "No completed orders yet",
        guidance = "Once your orders are finished, your receipts and quick reorder options will appear here.",
        actionLabel = "Browse our menus",
        onAction = onBrowseMenus,
        lottieContentDescription = "No completed orders animation",
        lottieTestTag = "completed_empty_lottie",
        actionTestTag = "completed_browse_menus_button"
      )
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        var revealIdx = 0
        groupedOrders.forEach { (dateHeader, ordersInGroup) ->
          val headerIndex = revealIdx++
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(index = headerIndex, triggerKey = dateHeader)
                .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Text(
                text = dateHeader,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextSubdued,
                letterSpacing = 0.3.sp
              )
              HorizontalDivider(
                color = BorderMuted.copy(alpha = 0.7f),
                thickness = 0.8.dp,
                modifier = Modifier.weight(1f)
              )
            }

            ordersInGroup.forEach { order ->
              val itemIndex = revealIdx++
              key(order.id) {
                CompletedOrderCardView(
                  order = order,
                  onViewDetails = { onViewDetails(order) },
                  onReorder = { onReorder(order.id) },
                  modifier = Modifier.staggeredEntrance(
                    index = itemIndex,
                    triggerKey = order.id
                  )
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CancelledOrdersView(
  cancelledOrders: List<ActiveOrder>,
  isOffline: Boolean,
  onRetrySync: () -> Unit,
  onViewDetails: (ActiveOrder) -> Unit,
  onBrowseMenus: () -> Unit,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("cancelled_orders_view"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    if (isOffline) {
      AppInlineErrorBanner(
        title = "No Internet Connection",
        message = "Connect to the internet to refresh cancelled orders.",
        isNetworkError = true,
        onRetry = onRetrySync,
        testTag = "orders_offline_banner",
        modifier = Modifier.padding(horizontal = 20.dp)
      )
    }

    if (cancelledOrders.isEmpty()) {
      EmptySectionLottieView(
        title = "No cancelled orders",
        guidance = "You have no cancelled orders. Browse the menu anytime to place a fresh order.",
        actionLabel = "Browse our menus",
        onAction = onBrowseMenus,
        lottieContentDescription = "No cancelled orders animation",
        lottieTestTag = "cancelled_empty_lottie",
        actionTestTag = "cancelled_browse_menus_button",
        modifier = Modifier.padding(horizontal = 20.dp)
      )
    } else {
      cancelledOrders.forEachIndexed { idx, order ->
        key(order.orderId.ifBlank { order.orderNumber }) {
          CancelledOrderCardView(
            order = order,
            onViewDetails = { onViewDetails(order) },
            modifier = Modifier.staggeredEntrance(
              index = idx,
              triggerKey = order.orderNumber
            )
          )
        }
      }
    }
  }
}
