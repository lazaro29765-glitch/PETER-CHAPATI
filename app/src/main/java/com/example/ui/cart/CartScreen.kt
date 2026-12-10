package com.example.ui.cart

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.BusinessSettingsRepository
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.PaymentInstructionDetails
import com.example.model.ActiveOrder
import com.example.model.CartItem
import com.example.ui.components.AppFloatingBottomBar
import com.example.ui.components.AppPullToRefreshBox
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.home.NavigationTab
import com.example.util.NetworkConnectivityObserver
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CartCanvasLight
import com.example.ui.theme.CartCurrencyAccent
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.CartSoftControlBg
import com.example.ui.theme.CategoryChipBg
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryContainerGreen
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils
import com.example.util.NotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class OrderFulfillmentType {
  DINE_IN,
  DELIVERY
}

enum class MobilePaymentProvider(
  val code: String,
  val displayName: String,
  val lipaTitle: String,
  val defaultCompanyNumber: String,
  val network: com.example.data.MobilePaymentNetwork
) {
  MIXX_BY_YAS(
    code = "mixx_by_yas",
    displayName = "MIXX BY YAS",
    lipaTitle = "LIPA MIXX BY YAS",
    defaultCompanyNumber = "1234567",
    network = com.example.data.MobilePaymentNetwork.MIXX_BY_YAS
  ),
  MPESA(
    code = "mpesa",
    displayName = "MPESA",
    lipaTitle = "LIPA MPESA",
    defaultCompanyNumber = "123456",
    network = com.example.data.MobilePaymentNetwork.MPESA
  )
}

internal fun isValidEveningReservationTime(timeStr: String): Boolean {
  val parts = timeStr.trim().split(":")
  if (parts.size != 2) return false
  val hour = parts[0].toIntOrNull() ?: return false
  val minute = parts[1].toIntOrNull() ?: return false
  return hour in 18..23 && minute in 0..59
}

internal fun formatReservationDisplayTime(timeStr: String): String {
  val parts = timeStr.trim().split(":")
  if (parts.size != 2) return timeStr
  val hour = parts[0].toIntOrNull() ?: return timeStr
  val minute = parts[1].toIntOrNull() ?: return timeStr
  if (hour !in 0..23 || minute !in 0..59) return timeStr
  val period = if (hour >= 12) "PM" else "AM"
  val displayHour = when {
    hour == 0 -> 12
    hour > 12 -> hour - 12
    else -> hour
  }
  return String.format(Locale.US, "%d:%02d %s", displayHour, minute, period)
}

@Composable
fun CartScreen(
  cartItems: List<CartItem>,
  onUpdateQuantity: (String, Int) -> Unit,
  onClearCart: () -> Unit,
  onBrowseMenus: () -> Unit,
  onOrderCreated: (ActiveOrder) -> Unit = {},
  onCheckOrderProgress: (ActiveOrder) -> Unit = {},
  onNavigateTab: (NavigationTab) -> Unit,
  onBack: () -> Unit,
  currentAddress: String = "Prinsengracht 512, Dar es Salaam",
  initialReservationTime: String? = null,
  modifier: Modifier = Modifier,
) {
  val isEmpty = cartItems.isEmpty()
  val totalItemCount by remember(cartItems) { derivedStateOf { cartItems.sumOf { it.quantity } } }
  var recentlyPlacedOrder by remember { mutableStateOf<ActiveOrder?>(null) }

  val canvasBg = if (!isEmpty && recentlyPlacedOrder == null) CartCanvasLight else BackgroundCream

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(canvasBg)
      .testTag("cart_screen_root")
  ) {
    when {
      recentlyPlacedOrder != null -> {
        OrderPlacedConfirmationScreen(
          order = recentlyPlacedOrder!!,
          onCheckProgress = {
            val placed = recentlyPlacedOrder!!
            recentlyPlacedOrder = null
            onCheckOrderProgress(placed)
          }
        )
      }
      isEmpty -> {
        EmptyCartView(
          onBack = onBack,
          onBrowseMenus = onBrowseMenus
        )
      }
      else -> {
        FilledCartView(
          cartItems = cartItems,
          onUpdateQuantity = onUpdateQuantity,
          onClearCart = onClearCart,
          onOrderCreated = { createdOrder ->
            recentlyPlacedOrder = createdOrder
            onOrderCreated(createdOrder)
          },
          onBack = onBack,
          defaultAddress = currentAddress,
          initialReservationTime = initialReservationTime
        )
      }
    }

    if (recentlyPlacedOrder == null && isEmpty) {
      // Floating Bottom Bar Docked with dynamic numerical badge on empty cart
      AppFloatingBottomBar(
        selectedTab = NavigationTab.CART,
        onSelectTab = onNavigateTab,
        cartItemCount = totalItemCount,
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 12.dp)
      )
    }
  }
}

@Composable
fun EmptyCartView(
  onBack: () -> Unit,
  onBrowseMenus: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var isRefreshing by remember { mutableStateOf(false) }

  AppPullToRefreshBox(
    isRefreshing = isRefreshing,
    onRefresh = {
      if (isRefreshing) return@AppPullToRefreshBox
      isRefreshing = true
      coroutineScope.launch {
        val startMs = System.currentTimeMillis()
        try {
          MenuRepository.refreshMenuFromFirestore(context, force = true)
          val elapsed = System.currentTimeMillis() - startMs
          if (elapsed < 380L) delay(380L - elapsed)
        } finally {
          isRefreshing = false
        }
      }
    },
    indicatorModifier = Modifier.statusBarsPadding(),
    testTag = "cart_pull_to_refresh",
    modifier = modifier.fillMaxSize()
  ) {
  val emptyCartScrollState = rememberScrollState()
  ScrollRevealContainer(scrollState = emptyCartScrollState) { viewportModifier ->
  Column(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding()
      .then(viewportModifier)
      .verticalScroll(emptyCartScrollState)
      .padding(bottom = 100.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 0)
        .padding(horizontal = 24.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Surface(
        shape = CircleShape,
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier.size(44.dp)
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.fillMaxSize().testTag("cart_empty_back_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Go back",
            tint = TextOnSurface,
            modifier = Modifier.size(20.dp)
          )
        }
      }

      Spacer(modifier = Modifier.width(16.dp))

      Text(
        text = "Your Cart",
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface,
        letterSpacing = (-0.5).sp
      )
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .padding(horizontal = 28.dp),
      contentAlignment = Alignment.Center
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Box(
          modifier = Modifier
            .staggeredEntrance(index = 1)
            .padding(bottom = 24.dp),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Outlined.ShoppingCart,
            contentDescription = "Empty cart",
            tint = PrimaryContainerGreen,
            modifier = Modifier.size(64.dp)
          )
        }

        Text(
          text = "Your cart is empty",
          fontSize = 22.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface,
          letterSpacing = (-0.5).sp,
          modifier = Modifier
            .staggeredEntrance(index = 2)
            .padding(bottom = 10.dp)
        )

        Text(
          text = "Add fresh chapatis, beans, livers or fresh juices from our menu.",
          fontSize = 14.5.sp,
          color = TextSubdued,
          lineHeight = 20.sp,
          modifier = Modifier
            .staggeredEntrance(index = 3)
            .padding(bottom = 32.dp)
        )

        Surface(
          onClick = onBrowseMenus,
          shape = RoundedCornerShape(9999.dp),
          color = BrandBlue,
          shadowElevation = 4.dp,
          modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index = 4)
            .height(52.dp)
            .testTag("browse_menus_button")
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
              text = "Browse our menus",
              fontSize = 16.sp,
              fontWeight = FontWeight.SemiBold,
              color = SurfacePure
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
fun FilledCartView(
  cartItems: List<CartItem>,
  onUpdateQuantity: (String, Int) -> Unit,
  onClearCart: () -> Unit,
  onOrderCreated: (ActiveOrder) -> Unit,
  onBack: () -> Unit,
  defaultAddress: String = "Current Location",
  initialReservationTime: String? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  val subtotal = cartItems.sumOf { it.totalPrice }
  var fulfillmentType by remember { mutableStateOf(OrderFulfillmentType.DELIVERY) }

  // Dine-in Reservation Form State (Evening only, starting from 6:00 PM / 18:00)
  val calendar = remember { Calendar.getInstance() }
  val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }

  var reservationDate by remember { mutableStateOf(dateFormat.format(Date())) }
  var reservationTime by remember(initialReservationTime) {
    val resolvedInitial = initialReservationTime?.trim()?.takeIf { it.isNotBlank() } ?: run {
      val nextHour = calendar.get(Calendar.HOUR_OF_DAY) + 1
      val eveningHour = if (nextHour in 18..23) nextHour else 18
      String.format(Locale.US, "%02d:00", eveningHour)
    }
    mutableStateOf(resolvedInitial)
  }
  var specialInstructions by remember { mutableStateOf("") }

  // Delivery pricing defaults to 0 TZS (Free delivery) unless explicitly configured by Admin.
  val adminFixedDeliveryFee = remember { OrderRepository.getFixedDeliveryFee(context).toLong() }
  var isDeliveryConfigured by remember { mutableStateOf(true) }
  var configuredDeliveryFee by remember { mutableStateOf<Long?>(adminFixedDeliveryFee) }
  var freeThreshold by remember { mutableStateOf<Long?>(null) }
  var serviceFee by remember { mutableLongStateOf(0L) }
  var isPaymentConfigured by remember { mutableStateOf(true) }
  var providerInstructions by remember {
    mutableStateOf<Map<String, PaymentInstructionDetails>>(emptyMap())
  }

  var settingsRefreshTrigger by remember { mutableIntStateOf(0) }
  var isRefreshing by remember { mutableStateOf(false) }

  LaunchedEffect(settingsRefreshTrigger) {
    val settingsResult = BusinessSettingsRepository(context).getBusinessSettings(
      forceRefresh = settingsRefreshTrigger > 0
    )
    if (settingsResult.isSuccess) {
      val settings = settingsResult.getOrNull()
      if (settings != null && settings.deliveryPricing.isConfigured) {
        isDeliveryConfigured = true
        if (settings.deliveryPricing.baseDeliveryFee != null) {
          configuredDeliveryFee = settings.deliveryPricing.baseDeliveryFee
        }
        if (settings.deliveryPricing.freeDeliveryThreshold != null) {
          freeThreshold = settings.deliveryPricing.freeDeliveryThreshold
        }
      } else {
        isDeliveryConfigured = true
        configuredDeliveryFee = OrderRepository.getFixedDeliveryFee(context).toLong()
      }

      if (settings != null && settings.isPaymentConfigured) {
        isPaymentConfigured = true
        providerInstructions = settings.paymentProviders
      } else {
        isPaymentConfigured = true
      }

      if (settings != null && settings.serviceFeeEnabled) {
        serviceFee = settings.serviceFeeAmount
      }
    } else {
      isDeliveryConfigured = true
      configuredDeliveryFee = OrderRepository.getFixedDeliveryFee(context).toLong()
      isPaymentConfigured = true
    }
  }

  val effectiveDeliveryFee = if (fulfillmentType == OrderFulfillmentType.DELIVERY) {
    val baseFee = configuredDeliveryFee ?: OrderRepository.getFixedDeliveryFee(context).toLong()
    val threshold = freeThreshold
    if (threshold != null && threshold > 0 && subtotal >= threshold) {
      0L
    } else {
      baseFee
    }
  } else {
    0L
  }

  val total = subtotal + effectiveDeliveryFee + serviceFee

  // Payment / Checkout View State
  var showPaymentModal by remember { mutableStateOf(false) }
  var showSenderDetails by remember { mutableStateOf(false) }
  var selectedProvider by remember { mutableStateOf<MobilePaymentProvider?>(null) }
  var senderPhoneInput by remember { mutableStateOf("") }
  var senderNameInput by remember { mutableStateOf("") }
  var isSubmitting by remember { mutableStateOf(false) }
  var submissionError by remember { mutableStateOf<String?>(null) }
  var submissionErrorIsNetwork by remember { mutableStateOf(false) }
  val isInternetAvailable by NetworkConnectivityObserver.rememberIsInternetAvailable()

  LaunchedEffect(isInternetAvailable) {
    if (isInternetAvailable && submissionErrorIsNetwork) {
      submissionError = null
      submissionErrorIsNetwork = false
    }
  }

  // Date and Time Pickers
  val datePickerDialog = remember {
    DatePickerDialog(
      context,
      { _, year, month, dayOfMonth ->
        val c = Calendar.getInstance().apply { set(year, month, dayOfMonth) }
        reservationDate = dateFormat.format(c.time)
      },
      calendar.get(Calendar.YEAR),
      calendar.get(Calendar.MONTH),
      calendar.get(Calendar.DAY_OF_MONTH)
    )
  }

  val parsedTimeParts = reservationTime.split(":")
  val pickerInitialHour = parsedTimeParts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 18
  val pickerInitialMinute = parsedTimeParts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0

  val timePickerDialog = remember {
    TimePickerDialog(
      context,
      { _, hourOfDay, minute ->
        val selected = String.format(Locale.US, "%02d:%02d", hourOfDay, minute)
        reservationTime = selected
        if (!isValidEveningReservationTime(selected)) {
          submissionError = "Reserve time starts from 6:00 PM in the evening. Please select 6:00 PM or later."
        } else {
          submissionError = null
        }
      },
      pickerInitialHour,
      pickerInitialMinute,
      true
    )
  }

  fun handleProceedToPayment() {
    submissionError = null
    submissionErrorIsNetwork = false

    val savedPhone = com.example.data.UserSessionManager.getSavedPaymentPhone(context)
    val savedName = com.example.data.UserSessionManager.getSavedPaymentName(context)
    if (senderPhoneInput.isBlank() && savedPhone.isNotBlank()) {
      senderPhoneInput = savedPhone
    }
    if (senderNameInput.isBlank() && savedName.isNotBlank()) {
      senderNameInput = savedName
    }

    selectedProvider = null
    showSenderDetails = false
    showPaymentModal = true
  }

  fun handleConfirmOrderWithPayment() {
    submissionErrorIsNetwork = false
    if (fulfillmentType == OrderFulfillmentType.DINE_IN && !isValidEveningReservationTime(reservationTime)) {
      submissionError = "Reserve time starts from 6:00 PM in the evening. Please select 6:00 PM or later to proceed."
      return
    }

    val chosenProvider = selectedProvider
    if (chosenProvider == null) {
      submissionError = "Please select a payment option above"
      return
    }

    if (!isPaymentConfigured) {
      submissionError = "Official payment accounts are currently awaiting owner verification. Please try again once verified."
      return
    }

    val trimmedPhone = senderPhoneInput.trim()
    if (trimmedPhone.length < 7) {
      showSenderDetails = true
      submissionError = "Please enter the mobile number used to send the payment (e.g. 07XXXXXXXX)"
      return
    }

    val trimmedSender = senderNameInput.trim()
    if (trimmedSender.length < 3) {
      showSenderDetails = true
      submissionError = "Please enter your full name as registered on your mobile money account"
      return
    }

    if (!NetworkConnectivityObserver.isNetworkAvailable(context)) {
      submissionErrorIsNetwork = true
      submissionError = "You appear to be offline. Connect to the internet to complete payment and place your order."
      return
    }

    // Save payment details for future checkouts and settings
    com.example.data.UserSessionManager.savePaymentMethod(context, trimmedPhone, trimmedSender)

    isSubmitting = true
    submissionError = null

    coroutineScope.launch {
      val newActiveOrder = ActiveOrder(
        orderId = "",
        orderNumber = "",
        refNumber = "",
        orderedTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()),
        status = "PAYMENT_SUBMITTED",
        items = cartItems.toList(),
        itemsSubtotal = subtotal,
        deliveryFee = effectiveDeliveryFee.toInt(),
        serviceFee = serviceFee.toInt(),
        totalSpent = total.toInt(),
        fulfillmentType = if (fulfillmentType == OrderFulfillmentType.DELIVERY) "DELIVERY" else "DINE_IN",
        deliveryAddress = if (fulfillmentType == OrderFulfillmentType.DELIVERY) defaultAddress.trim().ifBlank { null } else null,
        deliveryDirections = null,
        reservationDate = reservationDate.takeIf { fulfillmentType == OrderFulfillmentType.DINE_IN },
        reservationTime = reservationTime.takeIf { fulfillmentType == OrderFulfillmentType.DINE_IN },
        partySize = null,
        specialInstructions = specialInstructions.trim().takeIf { it.isNotBlank() },
        paymentProvider = chosenProvider.lipaTitle,
        senderPhone = trimmedPhone,
        senderName = trimmedSender,
        paymentStatus = "PENDING_VERIFICATION"
      )

      val orderResult = OrderRepository.createAndSubmitOrder(context, newActiveOrder)
      isSubmitting = false

      if (orderResult.isFailure) {
        val mapped = AppErrorMapper.fromThrowable(orderResult.exceptionOrNull(), ErrorContext.CHECKOUT)
        submissionError = mapped.message
        submissionErrorIsNetwork = mapped.category == ErrorCategory.NETWORK ||
          !NetworkConnectivityObserver.isNetworkAvailable(context)
        return@launch
      }

      val submission = orderResult.getOrThrow()
      val finalizedOrder = newActiveOrder.copy(
        orderId = submission.orderId,
        orderNumber = submission.orderNumber,
        refNumber = submission.orderNumber
      )

      showPaymentModal = false
      NotificationHelper.notifyCustomerOrderSubmitted(context, finalizedOrder.orderNumber)
      onOrderCreated(finalizedOrder)
    }
  }

  val totalItemCount = cartItems.sumOf { it.quantity }
  val itemCountSubtitle = "$totalItemCount ${if (totalItemCount == 1) "item" else "items"} from your menu"

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(CartCanvasLight)
  ) {
    if (!showPaymentModal) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
      ) {
        AppPullToRefreshBox(
          isRefreshing = isRefreshing,
          onRefresh = {
            if (isRefreshing) return@AppPullToRefreshBox
            isRefreshing = true
            settingsRefreshTrigger++
            coroutineScope.launch {
              try {
                delay(380L)
              } finally {
                isRefreshing = false
              }
            }
          },
          testTag = "cart_pull_to_refresh",
          modifier = Modifier.fillMaxSize()
        ) {
          val cartScrollState = rememberScrollState()
          ScrollRevealContainer(scrollState = cartScrollState) { viewportModifier ->
            Column(
              modifier = Modifier
                .fillMaxSize()
                .then(viewportModifier)
                .verticalScroll(cartScrollState)
                .padding(bottom = 16.dp)
            ) {
              // Top Centered Header with Soft Circular Back Button
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .staggeredEntrance(index = 0)
                  .padding(horizontal = 20.dp, vertical = 10.dp)
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack)
                    .testTag("cart_filled_back_button")
                ) {
                  Surface(
                    shape = CircleShape,
                    color = CartSoftControlBg,
                    modifier = Modifier.size(42.dp)
                  ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Go back",
                        tint = CartInkPrimary,
                        modifier = Modifier.size(19.dp)
                      )
                    }
                  }
                }

                Text(
                  text = "My Cart",
                  fontSize = 18.sp,
                  fontWeight = FontWeight.Bold,
                  color = CartInkPrimary,
                  letterSpacing = (-0.3).sp,
                  modifier = Modifier.align(Alignment.Center)
                )
              }

              // Item Count Subtitle
              Text(
                text = itemCountSubtitle,
                fontSize = 13.sp,
                color = CartMutedLabel,
                modifier = Modifier
                  .staggeredEntrance(index = 0)
                  .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 14.dp)
                  .testTag("cart_items_subtitle")
              )

              // Elevated Pure-White Cart Item Cards
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
              ) {
                cartItems.forEachIndexed { index, item ->
                  androidx.compose.runtime.key(item.id) {
                    Box(
                      modifier = Modifier.staggeredEntrance(
                        index = (1 + index).coerceAtMost(3),
                        triggerKey = item.id
                      )
                    ) {
                      CartItemRow(
                        item = item,
                        onIncrease = { onUpdateQuantity(item.id, item.quantity + 1) },
                        onDecrease = { onUpdateQuantity(item.id, item.quantity - 1) }
                      )
                    }
                  }
                }
              }

              if (!showPaymentModal && (!isInternetAvailable || submissionError != null)) {
                val showNetwork = !isInternetAvailable || submissionErrorIsNetwork
                com.example.ui.components.AppInlineErrorBanner(
                  message = submissionError ?: "Connect to the internet to complete payment and place your order.",
                  title = if (showNetwork) "No Internet Connection" else "Unable to Continue",
                  isNetworkError = showNetwork,
                  onDismiss = if (submissionError != null) {
                    {
                      submissionError = null
                      submissionErrorIsNetwork = false
                    }
                  } else {
                    null
                  },
                  testTag = if (showNetwork) "cart_offline_banner" else "cart_inline_error_banner",
                  modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                )
              }
            }
          }
        }
      }

      // Bottom Pinned Summary & Checkout CTA
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 16.dp)
          .staggeredEntrance(index = 2)
          .testTag("checkout_bar")
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Subtotal",
            fontSize = 14.sp,
            color = CartMutedLabel
          )
          Text(
            text = "Tzs ${formatCurrency(subtotal)}",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Delivery",
            fontSize = 14.sp,
            color = CartMutedLabel
          )
          Text(
            text = "Tzs ${formatCurrency(effectiveDeliveryFee.toInt())}",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary
          )
        }

        if (serviceFee > 0) {
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Service Fee",
              fontSize = 14.sp,
              color = CartMutedLabel
            )
            Text(
              text = "Tzs ${formatCurrency(serviceFee.toInt())}",
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Bold,
              color = CartInkPrimary
            )
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Total",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary
          )
          Row(verticalAlignment = Alignment.Top) {
            Text(
              text = "Tzs",
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = CartCurrencyAccent,
              modifier = Modifier.padding(top = 3.dp, end = 4.dp)
            )
            Text(
              text = formatCurrency(total.toInt()),
              fontSize = 22.sp,
              fontWeight = FontWeight.ExtraBold,
              color = CartInkPrimary
            )
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Button(
          onClick = { handleProceedToPayment() },
          shape = RoundedCornerShape(9999.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = CartInkPrimary,
            contentColor = SurfacePure
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .testTag("go_to_checkout_button")
        ) {
          Text(
            text = "Checkout",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = SurfacePure
          )
        }
      }
    }
    } else {
      CheckoutView(
        subtotal = subtotal,
        deliveryFee = effectiveDeliveryFee,
        serviceFee = serviceFee,
        total = total,
        fulfillmentType = fulfillmentType,
        onFulfillmentTypeChange = { nextType ->
          fulfillmentType = nextType
          submissionError = if (nextType == OrderFulfillmentType.DINE_IN && !isValidEveningReservationTime(reservationTime)) {
            "Reserve time starts from 6:00 PM in the evening. Please select 6:00 PM or later to proceed."
          } else if (submissionError?.contains("6:00 PM", ignoreCase = true) == true) {
            null
          } else {
            submissionError
          }
        },
        defaultAddress = defaultAddress,
        reservationDate = reservationDate,
        reservationTime = reservationTime,
        specialInstructions = specialInstructions,
        onSpecialInstructionsChange = { specialInstructions = it },
        onPickDate = { datePickerDialog.show() },
        onPickTime = { timePickerDialog.show() },
        selectedProvider = selectedProvider,
        onSelectProvider = { provider ->
          selectedProvider = provider
          if (submissionError?.contains("payment", ignoreCase = true) == true) {
            submissionError = null
          }
        },
        senderPhoneInput = senderPhoneInput,
        onSenderPhoneChange = { senderPhoneInput = it },
        senderNameInput = senderNameInput,
        onSenderNameChange = { senderNameInput = it },
        showSenderDetails = showSenderDetails,
        onToggleSenderDetails = { showSenderDetails = !showSenderDetails },
        isSubmitting = isSubmitting,
        isInternetAvailable = isInternetAvailable,
        submissionError = submissionError,
        submissionErrorIsNetwork = submissionErrorIsNetwork,
        onDismissError = {
          submissionError = null
          submissionErrorIsNetwork = false
        },
        onSubmitOrder = { handleConfirmOrderWithPayment() },
        onBack = { if (!isSubmitting) showPaymentModal = false }
      )
    }
  }
}

@Composable
fun CartItemRow(
  item: CartItem,
  onIncrease: () -> Unit,
  onDecrease: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(22.dp),
    color = SurfacePure,
    shadowElevation = 6.dp,
    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("cart_item_card_${item.id}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Surface(
        shape = CircleShape,
        color = CartSoftControlBg,
        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.05f)),
        modifier = Modifier.size(68.dp)
      ) {
        com.example.ui.components.MenuFoodImage(
          imageRes = item.imageRes,
          imageUrl = item.imageUrl,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(CategoryChipBg)
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.name,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        val subtitleText = item.selectedOption?.takeIf { it.isNotBlank() } ?: item.description
        if (subtitleText.isNotBlank()) {
          Text(
            text = subtitleText,
            fontSize = 12.5.sp,
            color = CartMutedLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
          )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Top) {
          Text(
            text = "Tzs",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = CartCurrencyAccent,
            modifier = Modifier.padding(top = 2.dp, end = 3.dp)
          )
          Text(
            text = formatCurrency(item.totalPrice),
            fontSize = 17.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = CartInkPrimary
          )
        }
      }

      // Vertical Pill Stepper
      Surface(
        shape = RoundedCornerShape(9999.dp),
        color = CartSoftControlBg,
        modifier = Modifier
          .width(40.dp)
          .testTag("stepper_${item.id}")
      ) {
        Column(
          modifier = Modifier.padding(vertical = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(width = 40.dp, height = 30.dp)
              .clip(CircleShape)
              .clickable(
                onClickLabel = "Increase ${item.name} quantity",
                onClick = onIncrease
              )
              .testTag("increase_${item.id}")
          ) {
            Text(
              text = "+",
              fontSize = 15.sp,
              fontWeight = FontWeight.Medium,
              color = CartInkPrimary
            )
          }

          Text(
            text = "${item.quantity}",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 2.dp)
          )

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(width = 40.dp, height = 30.dp)
              .clip(CircleShape)
              .clickable(
                onClickLabel = "Decrease ${item.name} quantity",
                onClick = onDecrease
              )
              .testTag("decrease_${item.id}")
          ) {
            Text(
              text = "−",
              fontSize = 15.sp,
              fontWeight = FontWeight.Medium,
              color = CartInkPrimary
            )
          }
        }
      }
    }
  }
}

private fun formatCurrency(amount: Int): String = FormatUtils.formatNumber(amount)
