package com.example.ui.orders

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OrderRepository
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.OrderQrEligibility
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
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val recentOrderDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
  override fun initialValue(): SimpleDateFormat = SimpleDateFormat("d MMMM yyyy", Locale.US)
}

private val OrdersCardBorderStroke = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f))
private val OrdersHeroGlowBrush = Brush.radialGradient(
  colors = listOf(
    BrandBlue.copy(alpha = 0.14f),
    BrandBlue.copy(alpha = 0.0f)
  )
)

enum class OrdersTabMode {
  ACTIVE,
  RECENT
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
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var selectedMode by remember { mutableStateOf(OrdersTabMode.ACTIVE) }
  var expandedOrderNumbers by remember { mutableStateOf(emptySet<String>()) }
  var selectedReceiptOrder by remember { mutableStateOf<PastOrder?>(null) }
  var selectedQrOrder by remember { mutableStateOf<ActiveOrder?>(null) }
  var isRefreshing by remember { mutableStateOf(false) }

  val liveOrders by OrderRepository.activeOrdersFlow.collectAsState()
  val livePastOrders by OrderRepository.pastOrdersFlow.collectAsState()
  val ordersUiState by OrderRepository.ordersUiState.collectAsState()
  val ordersAppError by OrderRepository.ordersAppError.collectAsState()
  var localActiveOrders by remember { mutableStateOf(OrderRepository.getActiveOrders(context)) }

  LaunchedEffect(Unit) {
    OrderRepository.initIfNeeded(context)
    OrderRepository.checkAndExpireReadyOrders(context)
    localActiveOrders = OrderRepository.syncFromStorage(context)
  }

  // Periodic timer checking every 10 seconds for 5-minute ready expiration (updates state only on change)
  LaunchedEffect(Unit) {
    while (true) {
      kotlinx.coroutines.delay(10_000L)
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

  val currentActiveOrders = remember(localActiveOrders, liveOrders, activeOrders, activeOrder) {
    if (liveOrders.isNotEmpty()) liveOrders
    else if (localActiveOrders.isNotEmpty()) localActiveOrders
    else if (activeOrders.isNotEmpty()) activeOrders
    else if (activeOrder != null) listOf(activeOrder)
    else OrderRepository.getActiveOrders(context)
  }

  val pastOrders = remember(livePastOrders, currentActiveOrders, localActiveOrders, liveOrders) {
    if (livePastOrders.isNotEmpty()) livePastOrders else OrderRepository.getPastOrders(context)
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
          .background(BackgroundCream)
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
      // 1. Top Header Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 0)
          .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Surface(
          shape = CircleShape,
          color = SurfacePure,
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
          modifier = Modifier.size(44.dp)
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.fillMaxSize().testTag("orders_back_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Go back",
              tint = TextOnSurface,
              modifier = Modifier.size(20.dp)
            )
          }
        }

        Text(
          text = "Orders",
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface,
          letterSpacing = (-0.5).sp
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      // 2. Segmented Mode Filter Control
      Box(
        modifier = Modifier
          .staggeredEntrance(index = 1)
          .padding(horizontal = 20.dp)
          .fillMaxWidth()
          .height(44.dp)
          .clip(RoundedCornerShape(9999.dp))
          .background(SecondaryContainer)
          .padding(4.dp)
          .testTag("orders_mode_segmented_bar")
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          // Active Tab
          val isActive = selectedMode == OrdersTabMode.ACTIVE
          val activeCount = currentActiveOrders.size
          Surface(
            onClick = {
              selectedMode = OrdersTabMode.ACTIVE
              expandedOrderNumbers = emptySet()
            },
            shape = RoundedCornerShape(9999.dp),
            color = if (isActive) SurfacePure else Color.Transparent,
            shadowElevation = if (isActive) 2.dp else 0.dp,
            modifier = Modifier.weight(1f).fillMaxSize().testTag("tab_active_orders")
          ) {
            Row(
              modifier = Modifier.fillMaxSize(),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Active",
                fontSize = 13.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                color = if (isActive) TextOnSurface else TextSubdued
              )
              Spacer(modifier = Modifier.width(6.dp))
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(9999.dp))
                  .background(if (isActive && activeCount > 0) BrandBlue else Color.Black.copy(alpha = 0.08f))
                  .padding(horizontal = 7.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "$activeCount",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isActive && activeCount > 0) SurfacePure else TextSubdued
                )
              }
            }
          }

          // Recent History Tab
          val isRecent = selectedMode == OrdersTabMode.RECENT
          Surface(
            onClick = { selectedMode = OrdersTabMode.RECENT },
            shape = RoundedCornerShape(9999.dp),
            color = if (isRecent) SurfacePure else Color.Transparent,
            shadowElevation = if (isRecent) 2.dp else 0.dp,
            modifier = Modifier.weight(1f).fillMaxSize().testTag("tab_recent_orders")
          ) {
            Row(
              modifier = Modifier.fillMaxSize(),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Recent History",
                fontSize = 13.sp,
                fontWeight = if (isRecent) FontWeight.Bold else FontWeight.Medium,
                color = if (isRecent) TextOnSurface else TextSubdued
              )
              Spacer(modifier = Modifier.width(5.dp))
              Text(
                text = "(${pastOrders.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSubdued
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(20.dp))

      // 3. Dynamic Section Content
      Crossfade(
        targetState = selectedMode,
        animationSpec = tween(150),
        label = "orders_mode_crossfade"
      ) { mode ->
        when (mode) {
          OrdersTabMode.ACTIVE -> {
            when {
              ordersUiState is UiState.Error && currentActiveOrders.isEmpty() -> {
                AppErrorCard(
                  error = ordersAppError ?: AppErrorMapper.fromThrowable(null, ErrorContext.ORDERS),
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
                  com.example.ui.components.PancakeFlipLoader(
                    loaderSize = 112.dp,
                    contentDescriptionText = "Loading your orders",
                    modifier = Modifier.testTag("orders_loading_pancake_loader")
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
                  verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  if (ordersUiState is UiState.Error) {
                    AppInlineErrorBanner(
                      title = ordersAppError?.title ?: "Couldn't Refresh Orders",
                      message = ordersAppError?.message
                        ?: "Showing your last loaded orders. Check your connection and try again.",
                      onRetry = { OrderRepository.retrySync(context) },
                      testTag = "orders_inline_error_banner",
                      modifier = Modifier.padding(horizontal = 20.dp)
                    )
                  }
                  currentActiveOrders.forEachIndexed { idx, order ->
                    key(order.orderNumber) {
                      val isExpanded = order.orderNumber in expandedOrderNumbers
                      ActiveOrderCardView(
                        activeOrder = order,
                        isExpanded = isExpanded,
                        onToggleExpand = {
                          expandedOrderNumbers = if (isExpanded) {
                            expandedOrderNumbers - order.orderNumber
                          } else {
                            expandedOrderNumbers + order.orderNumber
                          }
                        },
                        onShowOrderQr = if (OrderQrEligibility.isEligibleForCustomerQr(order)) {
                          { selectedQrOrder = order }
                        } else {
                          null
                        },
                        modifier = Modifier.staggeredEntrance(
                          index = if (idx < 4) idx else 1,
                          triggerKey = order.orderNumber
                        )
                      )
                    }
                  }
                }
              }
            }
          }
          OrdersTabMode.RECENT -> {
            RecentOrdersView(
              pastOrders = pastOrders,
              onReorder = onReorder,
              onViewReceipt = { selectedReceiptOrder = it },
              onShowOrderQr = { past ->
                selectedQrOrder = ActiveOrder(
                  orderId = past.id.ifBlank { past.orderNumber },
                  orderNumber = past.orderNumber,
                  refNumber = past.orderNumber,
                  orderedTime = past.timeText,
                  status = "COMPLETED",
                  items = past.items,
                  totalSpent = past.totalAmountTzs,
                  paymentStatus = "VERIFIED"
                )
              }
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

    // Pull-up Recent Order Detail Sheet (QR Code, Owner Name, Date, Items List & Total Cost)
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
      }
    }
  }
}

@Composable
fun EmptyActiveOrdersView(
  onBrowseMenus: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 24.dp, vertical = 36.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .staggeredEntrance(index = 0)
        .size(76.dp)
        .clip(CircleShape)
        .background(Color(0xFFEFF6FF))
    ) {
      Icon(
        imageVector = Icons.Default.DeliveryDining,
        contentDescription = "No active orders",
        tint = BrandBlue,
        modifier = Modifier.size(40.dp)
      )
    }

    Spacer(modifier = Modifier.height(18.dp))

    Text(
      text = "No active orders",
      fontSize = 20.sp,
      fontWeight = FontWeight.Bold,
      color = TextOnSurface,
      letterSpacing = (-0.4).sp,
      modifier = Modifier.staggeredEntrance(index = 1)
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = "Your active order will appear here once you place and confirm your order in the cart.",
      fontSize = 14.sp,
      color = TextSubdued,
      textAlign = TextAlign.Center,
      lineHeight = 20.sp,
      modifier = Modifier
        .staggeredEntrance(index = 2)
        .padding(horizontal = 16.dp)
    )

    Spacer(modifier = Modifier.height(24.dp))

    Button(
      onClick = onBrowseMenus,
      shape = RoundedCornerShape(9999.dp),
      colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
      contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
      modifier = Modifier
        .staggeredEntrance(index = 3)
        .testTag("orders_browse_menus_button")
    ) {
      Text(text = "Browse our menus", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
  }
}

private data class ActiveOrderStatusStyle(
  val label: String,
  val containerColor: Color,
  val contentColor: Color,
  val borderColor: Color,
)

private fun activeOrderStatusBadge(order: ActiveOrder): ActiveOrderStatusStyle {
  val upperStatus = order.status.trim().uppercase(Locale.US)
  val upperPayment = order.paymentStatus.trim().uppercase(Locale.US)
  return when {
    upperStatus == "REJECTED" || upperPayment == "REJECTED" -> ActiveOrderStatusStyle(
      label = "Rejected",
      containerColor = Color(0xFFFEF2F2),
      contentColor = ErrorRed,
      borderColor = Color(0xFFFECACA)
    )
    upperStatus == "CANCELLED" -> ActiveOrderStatusStyle(
      label = "Cancelled",
      containerColor = Color(0xFFFEF2F2),
      contentColor = ErrorRed,
      borderColor = Color(0xFFFECACA)
    )
    upperStatus == "COMPLETED" -> ActiveOrderStatusStyle(
      label = "Completed",
      containerColor = Color(0xFFECFDF5),
      contentColor = Color(0xFF047857),
      borderColor = Color(0xFFA7F3D0)
    )
    upperStatus == "OUT_FOR_DELIVERY" -> ActiveOrderStatusStyle(
      label = "Out for Delivery",
      containerColor = Color(0xFFECFDF5),
      contentColor = Color(0xFF047857),
      borderColor = Color(0xFFA7F3D0)
    )
    upperStatus == "READY" -> ActiveOrderStatusStyle(
      label = "Ready",
      containerColor = Color(0xFFECFDF5),
      contentColor = Color(0xFF047857),
      borderColor = Color(0xFFA7F3D0)
    )
    upperPayment == "VERIFIED" || upperStatus in listOf("PAYMENT_VERIFIED", "ACCEPTED", "PREPARING") ->
      ActiveOrderStatusStyle(
        label = "Cooking",
        containerColor = Color(0xFFFFFBEB),
        contentColor = Color(0xFF92400E),
        borderColor = Color(0xFFFDE68A)
      )
    else -> ActiveOrderStatusStyle(
      label = "Placed",
      containerColor = BrandBlue.copy(alpha = 0.10f),
      contentColor = BrandBlue,
      borderColor = BrandBlue.copy(alpha = 0.24f)
    )
  }
}

@Composable
fun ActiveOrderCardView(
  activeOrder: ActiveOrder,
  isExpanded: Boolean = false,
  onToggleExpand: () -> Unit = {},
  onRemindUs: () -> Unit = {},
  onCompleteOrder: (() -> Unit)? = null,
  onShowOrderQr: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
  val statusStyle = remember(activeOrder.status, activeOrder.paymentStatus) {
    activeOrderStatusBadge(activeOrder)
  }
  val chevronRotation by animateFloatAsState(
    targetValue = if (isExpanded) 180f else 0f,
    animationSpec = tween(durationMillis = if (reduceMotion) 1 else 200),
    label = "active_order_chevron_rotation"
  )

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = if (isExpanded) 4.dp else 1.5.dp,
    border = if (isExpanded) {
      androidx.compose.foundation.BorderStroke(1.25.dp, BrandBlue.copy(alpha = 0.28f))
    } else {
      OrdersCardBorderStroke
    },
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Compact placed order row: only order number and status until clicked
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 64.dp)
          .clickable(onClick = onToggleExpand)
          .semantics {
            contentDescription = "Order ${activeOrder.orderNumber}, status ${statusStyle.label}, " +
              if (isExpanded) "tap to collapse details" else "tap to reveal details"
          }
          .padding(horizontal = 18.dp, vertical = 14.dp)
          .testTag("active_order_card_${activeOrder.orderNumber}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = activeOrder.orderNumber,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .weight(1f)
            .padding(end = 12.dp)
            .testTag("active_order_number_${activeOrder.orderNumber}")
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(9999.dp),
            color = statusStyle.containerColor,
            border = androidx.compose.foundation.BorderStroke(1.dp, statusStyle.borderColor)
          ) {
            Text(
              text = statusStyle.label,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = statusStyle.contentColor,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 5.dp)
                .testTag("active_order_status_${activeOrder.orderNumber}")
            )
          }

          Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = if (isExpanded) BrandBlue else TextSubdued,
            modifier = Modifier
              .size(20.dp)
              .rotate(chevronRotation)
          )
        }
      }

      AnimatedVisibility(
        visible = isExpanded,
        enter = if (reduceMotion) {
          fadeIn(tween(1))
        } else {
          expandVertically(animationSpec = tween(240), expandFrom = Alignment.Top) + fadeIn(tween(220))
        },
        exit = if (reduceMotion) {
          fadeOut(tween(1))
        } else {
          shrinkVertically(animationSpec = tween(200), shrinkTowards = Alignment.Top) + fadeOut(tween(160))
        }
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("hero_active_order_card")
          ) {
            Box(
              modifier = Modifier
                .size(120.dp)
                .align(Alignment.TopEnd)
                .background(
                  OrdersHeroGlowBrush,
                  CircleShape
                )
            )

            Column(
              modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .testTag("active_order_details_${activeOrder.orderNumber}")
            ) {
              // Meta Header
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                  if (activeOrder.refNumber.isNotBlank() && activeOrder.refNumber != activeOrder.orderNumber) {
                    Text(
                      text = "Ref: ${activeOrder.refNumber}",
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Medium,
                      color = TextSubdued
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                  }
                  Text(
                    text = activeOrder.orderedTime,
                    fontSize = 12.sp,
                    color = TextSubdued
                  )
                  if (activeOrder.isDineIn) {
                    val partyText = activeOrder.partySize?.let { " · $it guests" } ?: ""
                    Surface(
                      shape = RoundedCornerShape(9999.dp),
                      color = BrandBlue.copy(alpha = 0.1f),
                      modifier = Modifier.padding(top = 4.dp)
                    ) {
                      Text(
                        text = "Dine-In$partyText · ${activeOrder.reservationDate ?: "Today"} at ${activeOrder.reservationTime ?: "Scheduled"}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandBlue,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                      )
                    }
                  } else {
                    Surface(
                      shape = RoundedCornerShape(9999.dp),
                      color = Color(0xFFEFF6FF),
                      modifier = Modifier.padding(top = 4.dp)
                    ) {
                      Text(
                        text = "Delivery to: ${activeOrder.deliveryAddress?.takeIf { it.isNotBlank() } ?: "Current Location"}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandBlue,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                      )
                    }
                  }
                }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  if (OrderQrEligibility.isEligibleForCustomerQr(activeOrder) && onShowOrderQr != null) {
                    Surface(
                      onClick = onShowOrderQr,
                      shape = RoundedCornerShape(12.dp),
                      color = BrandBlue.copy(alpha = 0.12f),
                      border = androidx.compose.foundation.BorderStroke(1.dp, BrandBlue.copy(alpha = 0.30f)),
                      modifier = Modifier
                        .size(48.dp)
                        .testTag("show_order_qr_button_${activeOrder.orderNumber}")
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(
                          imageVector = Icons.Default.QrCode2,
                          contentDescription = "Show order QR code",
                          tint = BrandBlue,
                          modifier = Modifier.size(24.dp)
                        )
                      }
                    }
                  }

                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .size(40.dp)
                      .clip(CircleShape)
                      .background(Color(0xFFEFF6FF))
                  ) {
                    Icon(
                      imageVector = if (activeOrder.isDineIn) Icons.Default.Restaurant else Icons.Default.DeliveryDining,
                      contentDescription = null,
                      tint = BrandBlue,
                      modifier = Modifier.size(24.dp)
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.height(14.dp))

              // Payment Status Badge (Separated from Order Acceptance Status!)
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = when (activeOrder.paymentStatus) {
                  "VERIFIED" -> Color(0xFFECFDF5)
                  "REJECTED" -> Color(0xFFFEF2F2)
                  else -> Color(0xFFFFFBEB)
                },
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(
                    imageVector = when (activeOrder.paymentStatus) {
                      "VERIFIED" -> Icons.Default.CheckCircle
                      "REJECTED" -> Icons.Default.Close
                      else -> Icons.Default.AccessTime
                    },
                    contentDescription = null,
                    tint = when (activeOrder.paymentStatus) {
                      "VERIFIED" -> Color(0xFF047857)
                      "REJECTED" -> ErrorRed
                      else -> Color(0xFFD97706)
                    },
                    modifier = Modifier.size(16.dp)
                  )
                  Text(
                    text = when (activeOrder.paymentStatus) {
                      "VERIFIED" -> "Payment Verified by Restaurant Owner"
                      "REJECTED" -> "Payment Rejected: ${activeOrder.rejectionReason ?: "Please check payment details"}"
                      else -> "Payment Pending Verification (${activeOrder.paymentProvider ?: "Mobile Money"})"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = when (activeOrder.paymentStatus) {
                      "VERIFIED" -> Color(0xFF047857)
                      "REJECTED" -> ErrorRed
                      else -> Color(0xFF92400E)
                    }
                  )
                }
              }

              Spacer(modifier = Modifier.height(16.dp))

              // Real Order State Timeline Tracker
              TimelineTracker(
                status = activeOrder.status,
                paymentStatus = activeOrder.paymentStatus,
                isDineIn = activeOrder.isDineIn
              )

              Spacer(modifier = Modifier.height(18.dp))

              // Meal Items Accordion Preview
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = BackgroundCream.copy(alpha = 0.9f),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(14.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(
                      text = "ITEMS (${activeOrder.items.size})",
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 1.sp,
                      color = TextSubdued
                    )
                    Text("Price", fontSize = 11.sp, color = TextSubdued)
                  }

                  HorizontalDivider(color = BorderMuted.copy(alpha = 0.6f))
                  Spacer(modifier = Modifier.height(6.dp))

                  activeOrder.items.forEach { item ->
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                      horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                      Column {
                        Text(text = "${item.name} x${item.quantity}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (!item.selectedOption.isNullOrBlank()) {
                          Text(text = "Option: ${item.selectedOption}", fontSize = 11.sp, color = BrandBlue)
                        }
                      }
                      Text(text = "TZS ${formatNumber(item.totalPrice)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                  }
                }
              }

              Spacer(modifier = Modifier.height(14.dp))

              // Total Spent Row
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text("Total Amount", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextSubdued)
                Text("TZS ${formatNumber(activeOrder.totalSpent)}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = BrandBlue)
              }

              Spacer(modifier = Modifier.height(4.dp))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun TimelineTracker(
  status: String,
  paymentStatus: String = "PENDING_VERIFICATION",
  isDineIn: Boolean = false,
  modifier: Modifier = Modifier,
) {
  // 3-step customer timeline:
  // Step 1: Placed (Always active once order is submitted)
  // Step 2: Cooking (Active once Admin approves order / moves past pending, until marked Ready)
  // Step 3: Ready (Active when Admin advances order to READY or COMPLETED)
  val isStep3Active = status in listOf("READY", "OUT_FOR_DELIVERY", "COMPLETED")
  val isTerminalNegative = status in listOf("REJECTED", "CANCELLED") || paymentStatus == "REJECTED"
  val isStep2Active = !isTerminalNegative && (
    paymentStatus == "VERIFIED" ||
      status in listOf("PAYMENT_VERIFIED", "ACCEPTED", "PREPARING", "READY", "OUT_FOR_DELIVERY", "COMPLETED")
    )
  val isCookingStage = isStep2Active && !isStep3Active

  val progressFraction = when {
    isStep3Active -> 1.0f
    isStep2Active -> 0.5f
    else -> 0.08f // Only Step 1 "Placed"
  }

  Column(modifier = modifier.fillMaxWidth()) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp),
      contentAlignment = Alignment.Center
    ) {
      // Background Gray Track
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(Color(0xFFE5E7EB))
      )

      // Active Progress Blue Track
      Row(modifier = Modifier.fillMaxWidth()) {
        Box(
          modifier = Modifier
            .fillMaxWidth(progressFraction)
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(BrandBlue)
        )
      }

      // 3 Step Circles
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        // Step 1: Placed
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(BrandBlue)
        ) {
          Icon(Icons.Default.Check, contentDescription = "Order Placed", tint = SurfacePure, modifier = Modifier.size(15.dp))
        }

        // Step 2: Cooking (Active from Admin approval until Admin marks Ready)
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (isStep2Active) BrandBlue else Color(0xFFE5E7EB))
        ) {
          when {
            isStep3Active -> {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Cooking Completed",
                tint = SurfacePure,
                modifier = Modifier.size(15.dp)
              )
            }
            isCookingStage -> {
              Icon(
                imageVector = Icons.Default.Restaurant,
                contentDescription = "Order Cooking",
                tint = SurfacePure,
                modifier = Modifier.size(15.dp)
              )
            }
            else -> {
              Box(
                modifier = Modifier
                  .size(8.dp)
                  .clip(CircleShape)
                  .background(TextSubdued)
              )
            }
          }
        }

        // Step 3: Ready
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (isStep3Active) BrandBlue else Color(0xFFE5E7EB))
        ) {
          if (isStep3Active) {
            Icon(
              imageVector = if (isDineIn) Icons.Default.CheckCircle else Icons.Default.DeliveryDining,
              contentDescription = "Order Ready",
              tint = SurfacePure,
              modifier = Modifier.size(15.dp)
            )
          } else {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(TextSubdued)
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // 3 Step Labels
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = "Placed",
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = BrandBlue,
        modifier = Modifier
          .width(64.dp)
          .testTag("timeline_step_placed_label"),
        textAlign = TextAlign.Center
      )
      Text(
        text = "Cooking",
        fontSize = 12.sp,
        fontWeight = if (isStep2Active) FontWeight.Bold else FontWeight.Medium,
        color = if (isStep2Active) BrandBlue else TextSubdued,
        modifier = Modifier
          .width(72.dp)
          .testTag("timeline_step_cooking_label"),
        textAlign = TextAlign.Center
      )
      Text(
        text = "Ready",
        fontSize = 12.sp,
        fontWeight = if (isStep3Active) FontWeight.Bold else FontWeight.Medium,
        color = if (isStep3Active) BrandBlue else TextSubdued,
        modifier = Modifier
          .width(64.dp)
          .testTag("timeline_step_ready_label"),
        textAlign = TextAlign.Center
      )
    }

    // Chapati-flipping loader shown continuously while the order is in the Cooking stage
    AnimatedVisibility(
      visible = isCookingStage,
      enter = fadeIn(tween(220)),
      exit = fadeOut(tween(180))
    ) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFFFFBEB),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 14.dp)
          .testTag("order_cooking_stage_card")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          com.example.ui.components.PancakeFlipLoader(
            loaderSize = 76.dp,
            contentDescriptionText = "Cooking chapati",
            modifier = Modifier.testTag("order_cooking_chapati_loader")
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Cooking your order",
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF92400E)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Flipping fresh chapatis until confirmed ready.",
              fontSize = 11.5.sp,
              color = Color(0xFFB45309),
              lineHeight = 16.sp
            )
          }
        }
      }
    }
  }
}

@Composable
fun RecentOrdersView(
  pastOrders: List<PastOrder>,
  onReorder: (String) -> Unit,
  onViewReceipt: (PastOrder) -> Unit = {},
  onShowOrderQr: ((PastOrder) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  // Group past orders by date: Today, Yesterday, or actual date (e.g. "12 Oct 2026")
  val groupedOrders = remember(pastOrders) {
    val calNow = Calendar.getInstance()
    val nowYear = calNow.get(Calendar.YEAR)
    val nowDay = calNow.get(Calendar.DAY_OF_YEAR)
    val calYesterday = (calNow.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    val yesterdayYear = calYesterday.get(Calendar.YEAR)
    val yesterdayDay = calYesterday.get(Calendar.DAY_OF_YEAR)
    val calOrder = Calendar.getInstance()
    val dateFormat = recentOrderDateFormatter.get() ?: SimpleDateFormat("d MMMM yyyy", Locale.US)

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
    modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("recent_orders_view")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 0)
        .padding(horizontal = 2.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(text = "Recent", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextOnSurface)
      Text(text = "${pastOrders.size} orders", fontSize = 11.sp, color = TextSubdued)
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (pastOrders.isEmpty()) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
      ) {
        Column(
          modifier = Modifier.padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Text("No recent orders yet", fontSize = 15.sp, fontWeight = FontWeight.Bold)
          Text(
            text = "Your completed orders and receipts will appear here.",
            fontSize = 12.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
          )
        }
      }
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        groupedOrders.forEach { (dateHeader, ordersInGroup) ->
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Thin line date header
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(index = 0, triggerKey = dateHeader)
                .padding(vertical = 4.dp),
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

            // Orders list in this date bucket
            ordersInGroup.forEachIndexed { idx, order ->
              key(order.id) {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = SurfacePure,
                  shadowElevation = 1.dp,
                  border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(
                      index = if (idx < 4) 1 + idx else 1,
                      triggerKey = order.id
                    )
                    .clickable { onViewReceipt(order) }
                    .testTag("recent_order_card_${order.id}")
                ) {
                  Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    // Clean non-overlapping header row: order info (weight 1f) + price/status on right
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.Top
                    ) {
                      Column(
                        modifier = Modifier
                          .weight(1f)
                          .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                      ) {
                        Text(
                          text = order.orderNumber,
                          fontSize = 15.sp,
                          fontWeight = FontWeight.Bold,
                          color = TextOnSurface,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                        Text(
                          text = "${order.fulfillmentSummary} · ${order.timeText}",
                          fontSize = 12.sp,
                          lineHeight = 16.sp,
                          color = TextSubdued,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis
                        )
                      }

                      Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                      ) {
                        Text(
                          text = "TZS ${formatNumber(order.resolvedTotalAmountTzs)}",
                          fontSize = 15.sp,
                          fontWeight = FontWeight.ExtraBold,
                          color = BrandBlue,
                          maxLines = 1,
                          softWrap = false
                        )
                        Surface(
                          shape = RoundedCornerShape(9999.dp),
                          color = Color(0xFFDCFCE7)
                        ) {
                          Text(
                            text = order.status,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF047857),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                          )
                        }
                      }
                    }

                    if (order.itemsSummary.isNotBlank()) {
                      Text(
                        text = order.itemsSummary,
                        fontSize = 12.sp,
                        color = TextOnSurface.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }

                    HorizontalDivider(color = Color.Black.copy(alpha = 0.05f))

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Row(
                        modifier = Modifier
                          .weight(1f)
                          .padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                      ) {
                        Icon(
                          Icons.Default.Receipt,
                          contentDescription = null,
                          tint = BrandBlue,
                          modifier = Modifier.size(15.dp)
                        )
                        Text(
                          text = "Tap for details",
                          fontSize = 12.sp,
                          fontWeight = FontWeight.SemiBold,
                          color = BrandBlue,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }

                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                      ) {
                        if (onShowOrderQr != null) {
                          Surface(
                            onClick = { onShowOrderQr(order) },
                            shape = RoundedCornerShape(12.dp),
                            color = BrandBlue.copy(alpha = 0.10f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BrandBlue.copy(alpha = 0.28f)),
                            modifier = Modifier
                              .size(48.dp)
                              .testTag("show_past_order_qr_button_${order.orderNumber}")
                          ) {
                            Box(contentAlignment = Alignment.Center) {
                              Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = "Show order QR code",
                                tint = BrandBlue,
                                modifier = Modifier.size(22.dp)
                              )
                            }
                          }
                        }

                        Surface(
                          onClick = { onReorder(order.id) },
                          shape = RoundedCornerShape(9999.dp),
                          color = BrandBlue,
                          modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("reorder_button_${order.id}")
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                          ) {
                            Icon(
                              Icons.Default.Replay,
                              contentDescription = null,
                              tint = SurfacePure,
                              modifier = Modifier.size(14.dp)
                            )
                            Text(
                              text = "Reorder",
                              fontSize = 12.sp,
                              fontWeight = FontWeight.SemiBold,
                              color = SurfacePure,
                              maxLines = 1,
                              softWrap = false
                            )
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RecentOrderDetailPullUpSheet(
  order: PastOrder,
  tokenFlowProvider: ((String) -> Flow<Result<OrderQrTokenDoc?>>)? = null,
  onReorder: () -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)

  val context = LocalContext.current
  val resolvedOrderId = remember(order) { order.id.ifBlank { order.orderNumber } }
  var activeToken by remember(resolvedOrderId) { mutableStateOf<String?>(null) }

  LaunchedEffect(resolvedOrderId) {
    try {
      val flow = tokenFlowProvider?.invoke(resolvedOrderId)
        ?: com.example.data.firebase.QrVerificationRepository(context)
          .observeCustomerOrderQrToken(resolvedOrderId)
      flow.collect { result ->
        result.onSuccess { doc ->
          if (!doc?.token.isNullOrBlank()) {
            activeToken = doc?.token
          }
        }
      }
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (_: Exception) {
      // Fallback receipt QR payload below ensures QR always displays cleanly for historical receipts.
    }
  }

  val resolvedOwnerName = remember(order) {
    val fromOrder = order.customerName.trim()
    val fromPaymentInfo = Regex("\\(([^)]+)\\)").find(order.paymentInfo)
      ?.groupValues?.getOrNull(1)?.trim()
      ?.takeIf { it.isNotBlank() && !it.equals("Manual", ignoreCase = true) }
    val fromProfile = com.example.data.UserSessionManager.getCustomerName(context, "").trim()
      .takeIf { it.isNotBlank() && !it.equals("Valued Customer", ignoreCase = true) }
    fromOrder.ifBlank { fromPaymentInfo ?: fromProfile ?: "Peter Chapati Customer" }
  }

  val formattedOrderDate = remember(order.dateCompletedMillis, order.timeText) {
    if (order.dateCompletedMillis > 0L) {
      val fmt = SimpleDateFormat("EEE, d MMM yyyy • hh:mm a", Locale.US)
      fmt.format(Date(order.dateCompletedMillis))
    } else {
      order.timeText.ifBlank { "Completed" }
    }
  }

  val qrBitmap = remember(order.id, order.orderNumber, activeToken) {
    val qrContent = activeToken?.takeIf { it.isNotBlank() }
      ?: "PETER-CHAPATI|${order.orderNumber}|${order.resolvedTotalAmountTzs}|${order.dateCompletedMillis}"
    com.example.util.QrCodeGenerator.generateQrImageBitmap(qrContent, sizePx = 512)
  }

  val orderedItemsList = remember(order.items, order.itemsSummary) {
    if (order.items.isNotEmpty()) {
      order.items.map { item ->
        Triple(
          "${item.quantity}x ${item.name}",
          item.selectedOption?.takeIf { it.isNotBlank() }?.let { "Option: $it" },
          "TZS ${formatNumber(item.totalPrice)}"
        )
      }
    } else if (order.itemsSummary.isNotBlank()) {
      order.itemsSummary.split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { Triple(it, null, "") }
    } else {
      emptyList()
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.46f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss
        )
        .testTag("recent_order_detail_backdrop")
    )

    Surface(
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
      color = BackgroundCream,
      shadowElevation = 18.dp,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .widthIn(max = 560.dp)
        .fillMaxWidth()
        .heightIn(max = 700.dp)
        .pointerInput(Unit) {
          detectTapGestures { /* Absorb taps inside sheet without triggering backdrop */ }
        }
        .pointerInput(Unit) {
          var dragAccum = 0f
          detectVerticalDragGestures(
            onDragEnd = { dragAccum = 0f },
            onDragCancel = { dragAccum = 0f },
            onVerticalDrag = { _, dragAmount ->
              if (dragAmount > 0f) {
                dragAccum += dragAmount
                if (dragAccum > 140f) {
                  dragAccum = 0f
                  onDismiss()
                }
              }
            }
          )
        }
        .staggeredEntrance(index = 0, offsetY = 48.dp, triggerKey = order.id)
        .testTag("recent_order_detail_sheet")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(top = 12.dp, bottom = 20.dp)
      ) {
        // Pull-up Drag Handle
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(42.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(BorderMuted)
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Header: Order Number & Status + Close Button
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = "PETER CHAPATI",
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 1.sp,
              color = BrandBlue
            )
            Text(
              text = order.orderNumber,
              fontSize = 19.sp,
              fontWeight = FontWeight.ExtraBold,
              color = TextOnSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("recent_order_detail_order_number")
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = Color(0xFFDCFCE7)
            ) {
              Text(
                text = order.status,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF047857),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
              )
            }

            Surface(
              shape = CircleShape,
              color = SurfacePure,
              border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
              modifier = Modifier.size(48.dp)
            ) {
              IconButton(
                onClick = onDismiss,
                modifier = Modifier
                  .fillMaxSize()
                  .testTag("close_recent_order_sheet_button")
              ) {
                Icon(
                  imageVector = Icons.Default.Close,
                  contentDescription = "Close order details",
                  tint = TextOnSurface,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Scrollable Body
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          // 1. QR Code Card
          Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 16.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              if (qrBitmap != null) {
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = Color.White,
                  border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.35f)),
                  modifier = Modifier.size(168.dp)
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .fillMaxSize()
                      .padding(10.dp)
                  ) {
                    Image(
                      bitmap = qrBitmap,
                      contentDescription = "Order QR code for ${order.orderNumber}",
                      contentScale = ContentScale.Fit,
                      modifier = Modifier
                        .fillMaxSize()
                        .testTag("recent_order_detail_qr_image")
                    )
                  }
                }
              }
              Text(
                text = "Order QR Code • ${order.orderNumber}",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextSubdued
              )
            }
          }

          // 2. Owner Name & Date of Order Card
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfacePure,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Surface(
                  shape = CircleShape,
                  color = BrandBlue.copy(alpha = 0.10f),
                  modifier = Modifier.size(36.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.Person,
                      contentDescription = null,
                      tint = BrandBlue,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Owner",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSubdued
                  )
                  Text(
                    text = resolvedOwnerName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("recent_order_detail_owner")
                  )
                }
              }

              HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Surface(
                  shape = CircleShape,
                  color = BrandBlue.copy(alpha = 0.10f),
                  modifier = Modifier.size(36.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.CalendarToday,
                      contentDescription = null,
                      tint = BrandBlue,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Date of Order",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextSubdued
                  )
                  Text(
                    text = formattedOrderDate,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextOnSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("recent_order_detail_date")
                  )
                }
              }
            }
          }

          // 3. List of What Was Ordered
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfacePure,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("recent_order_detail_items")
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
                  text = "WHAT WAS ORDERED",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.9.sp,
                  color = TextSubdued
                )
                Text(
                  text = "${orderedItemsList.size} items",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = BrandBlue
                )
              }

              HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

              if (orderedItemsList.isEmpty()) {
                Text(
                  text = "Order items recorded under ${order.orderNumber}",
                  fontSize = 13.sp,
                  color = TextSubdued
                )
              } else {
                orderedItemsList.forEachIndexed { itemIdx, (title, subtitle, priceLabel) ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                  ) {
                    Column(
                      modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                      verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                      Text(
                        text = title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextOnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                      )
                      if (!subtitle.isNullOrBlank()) {
                        Text(
                          text = subtitle,
                          fontSize = 11.5.sp,
                          color = BrandBlue,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }

                    if (priceLabel.isNotBlank()) {
                      Text(
                        text = priceLabel,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextOnSurface,
                        maxLines = 1,
                        softWrap = false
                      )
                    }
                  }
                  if (itemIdx < orderedItemsList.lastIndex) {
                    HorizontalDivider(color = Color.Black.copy(alpha = 0.04f))
                  }
                }
              }
            }
          }

          // 4. Total Cost Highlight Card
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = BrandBlue.copy(alpha = 0.09f),
            border = androidx.compose.foundation.BorderStroke(1.dp, BrandBlue.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "Total Cost",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Text(
                text = "TZS ${formatNumber(order.resolvedTotalAmountTzs)}",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = BrandBlue,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("recent_order_detail_total")
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Bottom Action Buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(9999.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("recent_order_detail_close_button")
          ) {
            Text(
              text = "Close",
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface
            )
          }

          Button(
            onClick = onReorder,
            shape = RoundedCornerShape(9999.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("recent_order_detail_reorder_button")
          ) {
            Icon(
              imageVector = Icons.Default.Replay,
              contentDescription = null,
              tint = SurfacePure,
              modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Reorder",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = SurfacePure
            )
          }
        }
      }
    }
  }
}

private fun formatNumber(number: Int): String = FormatUtils.formatNumber(number)
