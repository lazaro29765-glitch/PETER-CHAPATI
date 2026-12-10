package com.example.ui.cart

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.MenuRepository
import com.example.data.OrderRepository
import com.example.data.UserSessionManager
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

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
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

    if (recentlyPlacedOrder == null) {
      // Floating Bottom Bar Docked with dynamic numerical badge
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

  // Payment Modal State
  var showPaymentModal by remember { mutableStateOf(false) }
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
    if (fulfillmentType == OrderFulfillmentType.DINE_IN && !isValidEveningReservationTime(reservationTime)) {
      submissionError = "Reserve time starts from 6:00 PM in the evening. Please select 6:00 PM or later to proceed."
      return
    }

    val savedPhone = com.example.data.UserSessionManager.getSavedPaymentPhone(context)
    val savedName = com.example.data.UserSessionManager.getSavedPaymentName(context)
    if (senderPhoneInput.isBlank() && savedPhone.isNotBlank()) {
      senderPhoneInput = savedPhone
    }
    if (senderNameInput.isBlank() && savedName.isNotBlank()) {
      senderNameInput = savedName
    }

    selectedProvider = null
    showPaymentModal = true
  }

  fun handleConfirmOrderWithPayment() {
    submissionErrorIsNetwork = false
    if (fulfillmentType == OrderFulfillmentType.DINE_IN && !isValidEveningReservationTime(reservationTime)) {
      showPaymentModal = false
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
      submissionError = "Please enter the mobile number used to send the payment (e.g. 07XXXXXXXX)"
      return
    }

    val trimmedSender = senderNameInput.trim()
    if (trimmedSender.length < 3) {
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

  Box(modifier = modifier.fillMaxSize()) {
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
      indicatorModifier = Modifier.statusBarsPadding(),
      testTag = "cart_pull_to_refresh",
      modifier = Modifier.fillMaxSize()
    ) {
    val cartScrollState = rememberScrollState()
    ScrollRevealContainer(scrollState = cartScrollState) { viewportModifier ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .then(viewportModifier)
        .verticalScroll(cartScrollState)
        .padding(bottom = 180.dp)
    ) {
      // Top Navigation Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 0)
          .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            shape = CircleShape,
            color = SurfacePure,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier.size(40.dp)
          ) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.fillMaxSize().testTag("cart_filled_back_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Go back",
                tint = TextOnSurface,
                modifier = Modifier.size(18.dp)
              )
            }
          }

          Spacer(modifier = Modifier.width(16.dp))

          Text(
            text = "Cart (${cartItems.sumOf { it.quantity }})",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            letterSpacing = (-0.5).sp
          )
        }

        TextButton(
          onClick = onClearCart,
          modifier = Modifier.testTag("clear_cart_button")
        ) {
          Text(text = "Clear", fontSize = 13.sp, color = TextSubdued)
        }
      }

      // 1. Cart Items List (Preserving all options!)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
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
            if (index < cartItems.size - 1) {
              HorizontalDivider(color = Color.Black.copy(alpha = 0.05f), thickness = 1.dp)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // 2. Whole-Order Fulfillment Toggle: DELIVERY vs DINE-IN RESERVATION
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 2)
          .padding(horizontal = 20.dp)
          .testTag("fulfillment_card")
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Text(
            text = "Select Fulfillment Method",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            // Option 1: Delivery
            val isDelivery = fulfillmentType == OrderFulfillmentType.DELIVERY
            Surface(
              onClick = {
                fulfillmentType = OrderFulfillmentType.DELIVERY
                submissionError = null
              },
              shape = RoundedCornerShape(12.dp),
              color = if (isDelivery) BrandBlue.copy(alpha = 0.08f) else BackgroundCream,
              border = androidx.compose.foundation.BorderStroke(
                width = if (isDelivery) 1.5.dp else 1.dp,
                color = if (isDelivery) BrandBlue else BorderMuted.copy(alpha = 0.6f)
              ),
              modifier = Modifier.weight(1f).testTag("fulfillment_delivery_option")
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.DeliveryDining,
                    contentDescription = null,
                    tint = if (isDelivery) BrandBlue else TextSubdued,
                    modifier = Modifier.size(18.dp)
                  )
                  Text(
                    text = "Delivery",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDelivery) BrandBlue else TextOnSurface
                  )
                }
                Text(
                  text = "To your doorstep",
                  fontSize = 11.sp,
                  color = TextSubdued
                )
              }
            }

            // Option 2: Dine-In Reservation
            val isDineIn = fulfillmentType == OrderFulfillmentType.DINE_IN
            Surface(
              onClick = {
                fulfillmentType = OrderFulfillmentType.DINE_IN
                submissionError = if (isValidEveningReservationTime(reservationTime)) {
                  null
                } else {
                  "Reserve time starts from 6:00 PM in the evening. Please select 6:00 PM or later to proceed."
                }
              },
              shape = RoundedCornerShape(12.dp),
              color = if (isDineIn) BrandBlue.copy(alpha = 0.08f) else BackgroundCream,
              border = androidx.compose.foundation.BorderStroke(
                width = if (isDineIn) 1.5.dp else 1.dp,
                color = if (isDineIn) BrandBlue else BorderMuted.copy(alpha = 0.6f)
              ),
              modifier = Modifier.weight(1f).testTag("fulfillment_dine_in_option")
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.Restaurant,
                    contentDescription = null,
                    tint = if (isDineIn) BrandBlue else TextSubdued,
                    modifier = Modifier.size(18.dp)
                  )
                  Text(
                    text = "Reserve early",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDineIn) BrandBlue else TextOnSurface
                  )
                }
                Text(
                  text = "Custom time & dine-in",
                  fontSize = 11.sp,
                  color = TextSubdued
                )
              }
            }
          }

          // FULFILLMENT INPUTS (Reserve Early only — no delivery location/contact or party size)
          if (fulfillmentType == OrderFulfillmentType.DINE_IN) {
            val isReserveTimeValid = isValidEveningReservationTime(reservationTime)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text = "Dine-In Reservation Details",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextOnSurface
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                // Date Picker Pill
                Surface(
                  onClick = { datePickerDialog.show() },
                  shape = RoundedCornerShape(10.dp),
                  color = BackgroundCream,
                  border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted),
                  modifier = Modifier.weight(1f).testTag("reservation_date_picker")
                ) {
                  Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(16.dp))
                    Column {
                      Text("Date", fontSize = 10.sp, color = TextSubdued)
                      Text(reservationDate, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }

                // Time Picker Pill (Evening 6:00 PM+)
                Surface(
                  onClick = { timePickerDialog.show() },
                  shape = RoundedCornerShape(10.dp),
                  color = if (isReserveTimeValid) BackgroundCream else ErrorRed.copy(alpha = 0.08f),
                  border = androidx.compose.foundation.BorderStroke(
                    width = if (isReserveTimeValid) 1.dp else 1.5.dp,
                    color = if (isReserveTimeValid) BorderMuted else ErrorRed
                  ),
                  modifier = Modifier.weight(1f).testTag("reservation_time_picker")
                ) {
                  Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(
                      Icons.Default.Schedule,
                      contentDescription = null,
                      tint = if (isReserveTimeValid) BrandBlue else ErrorRed,
                      modifier = Modifier.size(16.dp)
                    )
                    Column {
                      Text(
                        text = "Time (From 6:00 PM)",
                        fontSize = 10.sp,
                        color = if (isReserveTimeValid) TextSubdued else ErrorRed
                      )
                      Text(
                        text = formatReservationDisplayTime(reservationTime),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isReserveTimeValid) TextOnSurface else ErrorRed
                      )
                    }
                  }
                }
              }

              if (!isReserveTimeValid) {
                Text(
                  text = "Reserve mode starts from 6:00 PM in the evening. Times earlier than 6:00 PM cannot proceed.",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Medium,
                  color = ErrorRed,
                  modifier = Modifier.testTag("reservation_time_error")
                )
              } else {
                Text(
                  text = "Evening reservations start from 6:00 PM onwards.",
                  fontSize = 11.5.sp,
                  color = TextSubdued
                )
              }

              OutlinedTextField(
                value = specialInstructions,
                onValueChange = { specialInstructions = it },
                label = { Text("Special seating requests (Optional)", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = BrandBlue,
                  unfocusedBorderColor = BorderMuted
                )
              )

              Text(
                text = "✓ Your table will be reserved and pre-ordered meals prepared fresh for your arrival.",
                fontSize = 11.5.sp,
                color = Color(0xFF047857)
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      // 3. Transparent Cost Breakdown
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 3)
          .padding(horizontal = 20.dp)
          .border(
            width = 1.dp,
            color = Color.Black.copy(alpha = 0.06f),
            shape = RoundedCornerShape(12.dp)
          )
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Fulfillment", fontSize = 13.5.sp, color = TextSubdued)
          Text(
            if (fulfillmentType == OrderFulfillmentType.DELIVERY) "Doorstep Delivery" else "Reserve Early",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface
          )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Items Subtotal", fontSize = 13.5.sp, color = TextSubdued)
          Text("TZS ${formatCurrency(subtotal)}", fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        }

        if (fulfillmentType == OrderFulfillmentType.DELIVERY) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Delivery Fee", fontSize = 13.5.sp, color = TextSubdued)
            if (effectiveDeliveryFee == 0L) {
              Text(
                "TZS 0 (Free)",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF047857)
              )
            } else {
              Text(
                "TZS ${formatCurrency(effectiveDeliveryFee.toInt())}",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextOnSurface
              )
            }
          }
        }

        if (serviceFee > 0) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Service Fee", fontSize = 13.5.sp, color = TextSubdued)
            Text("TZS ${formatCurrency(serviceFee.toInt())}", fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
          }
        }

        HorizontalDivider(color = Color.Black.copy(alpha = 0.05f))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("Final Total", fontSize = 15.sp, fontWeight = FontWeight.Bold)
          Text("TZS ${formatCurrency(total.toInt())}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BrandBlue)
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
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
      }

      Spacer(modifier = Modifier.height(20.dp))
    }
    }
    }

    // Fixed Bottom Checkout Bar
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SurfacePure,
      shadowElevation = 12.dp,
      border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(bottom = 86.dp, start = 20.dp, end = 20.dp)
        .fillMaxWidth()
        .staggeredEntrance(index = 3)
        .testTag("checkout_bar")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "TZS ${formatCurrency(total.toInt())}",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = if (fulfillmentType == OrderFulfillmentType.DELIVERY) "Doorstep delivery" else "Dine-in reservation",
            fontSize = 11.sp,
            color = TextSubdued
          )
        }

        Button(
          onClick = { handleProceedToPayment() },
          shape = RoundedCornerShape(9999.dp),
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 10.dp),
          modifier = Modifier.testTag("go_to_checkout_button")
        ) {
          Text(
            text = "Proceed to Payment",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = SurfacePure
          )
        }
      }
    }

    // 4. MANUAL MOBILE MONEY PAYMENT MODAL (Phase 7)
    if (showPaymentModal) {
      AlertDialog(
        onDismissRequest = { if (!isSubmitting) showPaymentModal = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp)
          .widthIn(max = 420.dp),
        shape = RoundedCornerShape(20.dp),
        containerColor = SurfacePure,
        title = {
          Text(
            text = "Mobile Money Payment",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        },
        text = {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text(
              text = "Amount Due: TZS ${formatCurrency(total.toInt())}",
              fontSize = 16.sp,
              fontWeight = FontWeight.ExtraBold,
              color = BrandBlue
            )

            Text(
              text = "Choose Payment Method:",
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface
            )

            // 2 Selectable Payment Method Logos Only (no payment option text names)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              MobilePaymentProvider.entries.forEach { provider ->
                val isSelected = selectedProvider == provider
                val visuals = com.example.ui.components.paymentBrandVisuals(provider.network)
                val tag = if (provider == MobilePaymentProvider.MIXX_BY_YAS) {
                  "payment_method_mixx_by_yas"
                } else {
                  "payment_method_mpesa"
                }
                val logoTag = if (provider == MobilePaymentProvider.MIXX_BY_YAS) {
                  "payment_logo_mixx_by_yas"
                } else {
                  "payment_logo_mpesa"
                }
                Surface(
                  onClick = {
                    selectedProvider = provider
                    if (submissionError?.contains("payment", ignoreCase = true) == true) {
                      submissionError = null
                    }
                  },
                  shape = RoundedCornerShape(14.dp),
                  color = visuals.backgroundColor,
                  shadowElevation = if (isSelected) 3.dp else 1.dp,
                  border = androidx.compose.foundation.BorderStroke(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) BrandBlue else BorderMuted
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .testTag(tag)
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    com.example.ui.components.CartPaymentOptionLogo(
                      network = provider.network,
                      modifier = Modifier.testTag(logoTag)
                    )
                    if (isSelected) {
                      Surface(
                        shape = CircleShape,
                        color = BrandBlue,
                        modifier = Modifier
                          .align(Alignment.TopEnd)
                          .padding(6.dp)
                          .size(18.dp)
                      ) {
                        Box(contentAlignment = Alignment.Center) {
                          Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = SurfacePure,
                            modifier = Modifier.size(12.dp)
                          )
                        }
                      }
                    }
                  }
                }
              }
            }

            // Simple Copyable Payment Number Card shown once a payment logo is selected
            AnimatedVisibility(visible = selectedProvider != null) {
              selectedProvider?.let { chosen ->
                val lipaNumber = chosen.defaultCompanyNumber
                var copied by remember(showPaymentModal, chosen) { mutableStateOf(false) }

                LaunchedEffect(copied) {
                  if (copied) {
                    delay(2000L)
                    copied = false
                  }
                }

                fun copyPaymentNumber() {
                  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                  clipboard?.setPrimaryClip(ClipData.newPlainText("Payment Number", lipaNumber))
                  copied = true
                }

                Surface(
                  onClick = { copyPaymentNumber() },
                  shape = RoundedCornerShape(14.dp),
                  color = SecondaryContainer,
                  border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = if (copied) Color(0xFF047857).copy(alpha = 0.45f) else BrandBlue.copy(alpha = 0.25f)
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("company_pay_number_card")
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text(
                        text = "Pay Number",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextSubdued
                      )
                      Text(
                        text = lipaNumber,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextOnSurface,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.testTag("company_pay_number")
                      )
                    }

                    Surface(
                      onClick = { copyPaymentNumber() },
                      shape = RoundedCornerShape(9999.dp),
                      color = if (copied) Color(0xFFECFDF5) else BrandBlue.copy(alpha = 0.12f),
                      border = androidx.compose.foundation.BorderStroke(
                        width = 1.dp,
                        color = if (copied) Color(0xFF047857).copy(alpha = 0.35f) else BrandBlue.copy(alpha = 0.25f)
                      ),
                      modifier = Modifier.testTag("copy_pay_number_button")
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                      ) {
                        Icon(
                          imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                          contentDescription = if (copied) "Copied payment number" else "Copy payment number",
                          tint = if (copied) Color(0xFF047857) else BrandBlue,
                          modifier = Modifier.size(15.dp)
                        )
                        Text(
                          text = if (copied) "Copied" else "Copy",
                          fontSize = 12.5.sp,
                          fontWeight = FontWeight.Bold,
                          color = if (copied) Color(0xFF047857) else BrandBlue,
                          modifier = Modifier.testTag("copy_pay_number_label")
                        )
                      }
                    }
                  }
                }
              }
            }

            // Saved Mobile Payment Options (configured in Settings - supports multiple numbers & networks)
            val savedMethods = remember(showPaymentModal) {
              com.example.data.UserSessionManager.getSavedPaymentMethods(context)
            }
            if (savedMethods.isNotEmpty()) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                savedMethods.forEachIndexed { index, method ->
                  val isUsingSaved = senderPhoneInput == method.phoneNumber &&
                    (method.accountName.isBlank() || senderNameInput == method.accountName)

                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isUsingSaved) BrandBlue.copy(alpha = 0.08f) else Color(0xFFF9FAFB),
                    border = androidx.compose.foundation.BorderStroke(
                      1.5.dp,
                      if (isUsingSaved) BrandBlue else BorderMuted
                    ),
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable {
                        senderPhoneInput = method.phoneNumber
                        if (method.accountName.isNotBlank()) {
                          senderNameInput = method.accountName
                        }
                        if (method.network == com.example.data.MobilePaymentNetwork.MPESA) {
                          selectedProvider = MobilePaymentProvider.MPESA
                        } else if (method.network == com.example.data.MobilePaymentNetwork.MIXX_BY_YAS) {
                          selectedProvider = MobilePaymentProvider.MIXX_BY_YAS
                        }
                      }
                      .testTag(if (index == 0) "saved_payment_option_card" else "saved_payment_option_card_$index")
                  ) {
                    Row(
                      modifier = Modifier.padding(12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                      com.example.ui.components.PaymentNetworkIcon(
                        network = method.network,
                        size = 34.dp
                      )

                      Column(modifier = Modifier.weight(1f)) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                          Text(
                            text = method.network.displayName,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isUsingSaved) BrandBlue else TextOnSurface
                          )
                          if (method.isDefault) {
                            Surface(
                              shape = RoundedCornerShape(4.dp),
                              color = Color(0xFFDCFCE7)
                            ) {
                              Text(
                                text = "Default",
                                fontSize = 9.5.sp,
                                color = Color(0xFF15803D),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                              )
                            }
                          }
                        }
                        Text(
                          text = "${method.phoneNumber}${if (method.accountName.isNotBlank()) " • ${method.accountName}" else ""}",
                          fontSize = 12.sp,
                          color = TextSubdued
                        )
                      }

                      Text(
                        text = if (isUsingSaved) "Applied" else "Use this",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandBlue
                      )
                    }
                  }
                }
              }
            } else {
              val savedPhone = remember(showPaymentModal) { com.example.data.UserSessionManager.getSavedPaymentPhone(context) }
              val savedName = remember(showPaymentModal) { com.example.data.UserSessionManager.getSavedPaymentName(context) }
              val isUsingSaved = savedPhone.isNotBlank() && senderPhoneInput == savedPhone && (savedName.isBlank() || senderNameInput == savedName)

              if (savedPhone.isNotBlank()) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = if (isUsingSaved) BrandBlue.copy(alpha = 0.08f) else Color(0xFFF9FAFB),
                  border = androidx.compose.foundation.BorderStroke(
                    1.5.dp,
                    if (isUsingSaved) BrandBlue else BorderMuted
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                      senderPhoneInput = savedPhone
                      if (savedName.isNotBlank()) {
                        senderNameInput = savedName
                      }
                    }
                    .testTag("saved_payment_option_card")
                ) {
                  Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    Surface(
                      shape = CircleShape,
                      color = if (isUsingSaved) BrandBlue else Color(0xFFE5E7EB),
                      modifier = Modifier.size(22.dp)
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        if (isUsingSaved) {
                          Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = SurfacePure,
                            modifier = Modifier.size(14.dp)
                          )
                        }
                      }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Saved Mobile Payment",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isUsingSaved) BrandBlue else TextOnSurface
                      )
                      Text(
                        text = "$savedPhone${if (savedName.isNotBlank()) " • $savedName" else ""}",
                        fontSize = 12.sp,
                        color = TextSubdued
                      )
                    }

                    Text(
                      text = if (isUsingSaved) "Applied" else "Use this",
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = BrandBlue
                    )
                  }
                }
              }
            }

            // 1. Sender Mobile Number Input Field (Mandatory for owner SMS matching)
            OutlinedTextField(
              value = senderPhoneInput,
              onValueChange = { senderPhoneInput = it },
              label = { Text("Sender Mobile Number (e.g. 07XXXXXXXX)", fontSize = 12.sp) },
              placeholder = { Text("Enter Sender Phone", fontSize = 12.sp) },
              singleLine = true,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().testTag("sender_phone_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BrandBlue,
                unfocusedBorderColor = BorderMuted
              )
            )

            // 2. Sender Full Name Input Field (Mandatory for owner matching against statement)
            OutlinedTextField(
              value = senderNameInput,
              onValueChange = { senderNameInput = it },
              label = { Text("Sender Full Name (as registered on SIM)", fontSize = 12.sp) },
              placeholder = { Text("e.g. Juma Hamisi", fontSize = 12.sp) },
              singleLine = true,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().testTag("sender_name_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BrandBlue,
                unfocusedBorderColor = BorderMuted
              )
            )

            Text(
              text = "ℹ️ Payment will be verified by the restaurant owner before cooking begins.",
              fontSize = 10.5.sp,
              color = TextSubdued
            )

            if (!isInternetAvailable || submissionError != null) {
              val showNetwork = !isInternetAvailable || submissionErrorIsNetwork
              com.example.ui.components.AppInlineErrorBanner(
                title = if (showNetwork) "No Internet Connection" else null,
                message = submissionError ?: "Connect to the internet to complete payment and place your order.",
                isNetworkError = showNetwork,
                onDismiss = if (submissionError != null) {
                  {
                    submissionError = null
                    submissionErrorIsNetwork = false
                  }
                } else {
                  null
                },
                testTag = if (showNetwork) "payment_modal_offline_banner" else "payment_modal_error_banner",
                modifier = Modifier.padding(top = 4.dp)
              )
            }
          }
        },
        confirmButton = {
          Button(
            onClick = { handleConfirmOrderWithPayment() },
            enabled = !isSubmitting,
            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("submit_order_button")
          ) {
            if (isSubmitting) {
              com.example.ui.components.PancakeFlipLoader(
                loaderSize = 30.dp,
                handleAccentColor = Color(0xFFDBEAFE),
                eyeletColor = BrandBlue,
                contentDescriptionText = "Submitting order",
                modifier = Modifier.testTag("submit_order_loading_loader")
              )
            } else {
              Text("Submit Order")
            }
          }
        },
        dismissButton = {
          if (!isSubmitting) {
            TextButton(onClick = { showPaymentModal = false }) {
              Text("Cancel", color = TextSubdued)
            }
          }
        }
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
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.weight(1f)
    ) {
      com.example.ui.components.MenuFoodImage(
        imageRes = item.imageRes,
        imageUrl = item.imageUrl,
        contentDescription = item.name,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .size(56.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(CategoryChipBg)
      )

      Column {
        Text(
          text = item.name,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )
        if (!item.selectedOption.isNullOrBlank()) {
          Text(
            text = "Option: ${item.selectedOption}",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = BrandBlue,
            modifier = Modifier.padding(top = 1.dp)
          )
        } else {
          Text(
            text = item.description,
            fontSize = 11.5.sp,
            color = TextSubdued,
            maxLines = 1,
            modifier = Modifier.padding(top = 1.dp)
          )
        }
        Text(
          text = "TZS ${formatCurrency(item.totalPrice)}",
          fontSize = 13.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextOnSurface,
          modifier = Modifier.padding(top = 2.dp)
        )
      }
    }

    // Stepper
    Surface(
      shape = RoundedCornerShape(9999.dp),
      color = Color(0xFFF9FAFB),
      border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted),
      modifier = Modifier.testTag("stepper_${item.id}")
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        IconButton(
          onClick = onDecrease,
          modifier = Modifier.size(28.dp).testTag("decrease_${item.id}")
        ) {
          Text("−", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        Text(
          text = "${item.quantity}",
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextOnSurface,
          modifier = Modifier.width(18.dp),
          textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        IconButton(
          onClick = onIncrease,
          modifier = Modifier.size(28.dp).testTag("increase_${item.id}")
        ) {
          Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

private fun formatCurrency(amount: Int): String = FormatUtils.formatNumber(amount)
