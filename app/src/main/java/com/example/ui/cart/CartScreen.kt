package com.example.ui.cart

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.components.staggeredEntrance
import com.example.ui.home.NavigationTab
import com.example.util.NetworkConnectivityObserver
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CartCanvasLight
import com.example.ui.theme.CartCurrencyAccent
import com.example.ui.theme.CartDividerSubtle
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartLimeAccent
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.CartSoftControlBg
import com.example.ui.theme.CartSurfaceCanvas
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

  val canvasBg = if (!isEmpty && recentlyPlacedOrder == null) CartSurfaceCanvas else BackgroundCream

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
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 0)
        .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
      Surface(
        shape = CircleShape,
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier
          .align(Alignment.CenterStart)
          .size(44.dp)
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

      Text(
        text = "Your Cart",
        fontSize = 21.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface,
        letterSpacing = (-0.5).sp,
        modifier = Modifier
          .align(Alignment.Center)
          .testTag("cart_empty_title")
      )
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .padding(horizontal = 28.dp),
      contentAlignment = Alignment.Center
    ) {
      val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
      val emptyCartComposition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.empty_state_cart)
      )
      val emptyCartProgress by animateLottieCompositionAsState(
        composition = emptyCartComposition,
        iterations = LottieConstants.IterateForever,
        isPlaying = !reduceMotion
      )
      val displayProgress = if (reduceMotion) 0.35f else emptyCartProgress

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Box(
          modifier = Modifier
            .staggeredEntrance(index = 1)
            .padding(bottom = 12.dp)
            .size(152.dp)
            .semantics { contentDescription = "Empty cart" }
            .testTag("cart_empty_lottie"),
          contentAlignment = Alignment.Center
        ) {
          LottieAnimation(
            composition = emptyCartComposition,
            progress = { displayProgress },
            modifier = Modifier.fillMaxSize()
          )
        }

        Text(
          text = "Your cart is empty",
          fontSize = 22.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface,
          letterSpacing = (-0.5).sp,
          textAlign = androidx.compose.ui.text.style.TextAlign.Center,
          modifier = Modifier
            .staggeredEntrance(index = 2)
            .padding(bottom = 10.dp)
        )

        Text(
          text = "Browse the menu and add fresh chapatis, beans, maini, or juices to start your order.",
          fontSize = 14.5.sp,
          color = TextSubdued,
          lineHeight = 20.sp,
          textAlign = androidx.compose.ui.text.style.TextAlign.Center,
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

  val totalItemCount = cartItems.sumOf { it.quantity }
  val itemCountSubtitle = "$totalItemCount ${if (totalItemCount == 1) "Item" else "Items"}"
  var showCartMenu by remember { mutableStateOf(false) }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(CartSurfaceCanvas)
  ) {
    if (!showPaymentModal) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
      ) {
        // Top Header: Circular Back, Centered "My Cart" + Item Count, Circular Menu Button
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
              color = SurfacePure,
              shadowElevation = 2.dp,
              border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
              modifier = Modifier.size(42.dp)
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                  contentDescription = "Go back",
                  tint = CartInkPrimary,
                  modifier = Modifier.size(22.dp)
                )
              }
            }
          }

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.align(Alignment.Center)
          ) {
            Text(
              text = "My Cart",
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = CartInkPrimary,
              letterSpacing = (-0.3).sp
            )
            Text(
              text = itemCountSubtitle,
              fontSize = 12.5.sp,
              color = CartMutedLabel,
              modifier = Modifier.testTag("cart_items_subtitle")
            )
          }

          Box(modifier = Modifier.align(Alignment.CenterEnd)) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable { showCartMenu = true }
                .testTag("cart_menu_button")
            ) {
              Surface(
                shape = CircleShape,
                color = SurfacePure,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
                modifier = Modifier.size(42.dp)
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                  Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Cart options",
                    tint = CartInkPrimary,
                    modifier = Modifier.size(19.dp)
                  )
                }
              }
            }

            DropdownMenu(
              expanded = showCartMenu,
              onDismissRequest = { showCartMenu = false }
            ) {
              DropdownMenuItem(
                text = { Text("Clear cart") },
                onClick = {
                  showCartMenu = false
                  onClearCart()
                }
              )
              DropdownMenuItem(
                text = { Text("Continue browsing") },
                onClick = {
                  showCartMenu = false
                  onBack()
                }
              )
            }
          }
        }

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
                  .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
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
                    testTag = if (showNetwork) "cart_offline_banner" else "cart_inline_error_banner"
                  )
                }

                // Elevated Pure-White Cart Item Cards
                cartItems.forEachIndexed { index, item ->
                  androidx.compose.runtime.key(item.id) {
                    Box(
                      modifier = Modifier.staggeredEntrance(
                        index = 1 + index,
                        triggerKey = item.id
                      )
                    ) {
                      CartItemRow(
                        item = item,
                        onIncrease = { onUpdateQuantity(item.id, item.quantity + 1) },
                        onDecrease = { onUpdateQuantity(item.id, item.quantity - 1) },
                        onDelete = { onUpdateQuantity(item.id, 0) }
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Bottom Pinned Summary Card & Dark-Lime Checkout Pill
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .staggeredEntrance(index = 1 + cartItems.size.coerceIn(1, 4))
            .testTag("checkout_bar"),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(22.dp),
            color = SurfacePure,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.03f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cart_summary_card")
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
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
                  fontWeight = FontWeight.SemiBold,
                  color = CartInkPrimary
                )
              }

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
                  fontWeight = FontWeight.SemiBold,
                  color = CartInkPrimary
                )
              }

              if (serviceFee > 0) {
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
                    fontWeight = FontWeight.SemiBold,
                    color = CartInkPrimary
                  )
                }
              }

              HorizontalDivider(color = CartDividerSubtle)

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
                Text(
                  text = "Tzs ${formatCurrency(total.toInt())}",
                  fontSize = 18.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = CartInkPrimary
                )
              }
            }
          }

          Button(
            onClick = { handleProceedToPayment() },
            shape = RoundedCornerShape(9999.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = CartInkPrimary,
              contentColor = SurfacePure
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(58.dp)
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
        cartItems = cartItems,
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
        providerInstructions = providerInstructions,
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
  onDelete: () -> Unit = onDecrease,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val revealPx = remember(density) { with(density) { 76.dp.toPx() } }
  var cardWidthPx by remember { mutableIntStateOf(0) }
  var rawOffsetX by remember(item.id) { mutableFloatStateOf(0f) }
  var isDragging by remember { mutableStateOf(false) }
  val animatedOffsetX by animateFloatAsState(
    targetValue = rawOffsetX,
    animationSpec = spring(stiffness = 500f),
    label = "cart_item_swipe_offset"
  )
  val effectiveOffsetPx = if (isDragging) rawOffsetX else animatedOffsetX

  Box(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(22.dp))
      .onSizeChanged { cardWidthPx = it.width }
  ) {
    // Blank canvas reveal space with delete icon revealed when swiping left
    if (effectiveOffsetPx < -2f) {
      Box(
        contentAlignment = Alignment.CenterEnd,
        modifier = Modifier
          .matchParentSize()
          .padding(end = 12.dp)
      ) {
        Surface(
          onClick = onDelete,
          shape = CircleShape,
          color = ErrorRed.copy(alpha = 0.12f),
          modifier = Modifier
            .size(48.dp)
            .testTag("delete_cart_item_${item.id}")
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              imageVector = Icons.Outlined.Delete,
              contentDescription = "Delete ${item.name}",
              tint = ErrorRed,
              modifier = Modifier.size(22.dp)
            )
          }
        }
      }
    }

    Surface(
      shape = RoundedCornerShape(22.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.03f)),
      modifier = Modifier
        .fillMaxWidth()
        .offset { androidx.compose.ui.unit.IntOffset(effectiveOffsetPx.toInt(), 0) }
        .pointerInput(item.id, cardWidthPx) {
          detectHorizontalDragGestures(
            onDragStart = { isDragging = true },
            onDragCancel = {
              isDragging = false
              rawOffsetX = 0f
            },
            onDragEnd = {
              isDragging = false
              val fullDismissThreshold = if (cardWidthPx > 0) cardWidthPx * 0.45f else revealPx * 2.2f
              when {
                rawOffsetX <= -fullDismissThreshold -> {
                  rawOffsetX = 0f
                  onDelete()
                }
                rawOffsetX <= -revealPx * 0.45f -> {
                  rawOffsetX = -revealPx
                }
                else -> {
                  rawOffsetX = 0f
                }
              }
            },
            onHorizontalDrag = { _, dragAmount ->
              val maxLeft = -(if (cardWidthPx > 0) cardWidthPx.toFloat() else revealPx * 3f)
              rawOffsetX = (rawOffsetX + dragAmount).coerceIn(maxLeft, 0f)
            }
          )
        }
        .clickable(enabled = rawOffsetX < 0f) {
          rawOffsetX = 0f
        }
        .testTag("cart_item_card_${item.id}")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = CartSoftControlBg,
        modifier = Modifier.size(66.dp)
      ) {
        com.example.ui.components.MenuFoodImage(
          imageRes = item.imageRes,
          imageUrl = item.imageUrl,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(CartSoftControlBg)
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = item.name,
          fontSize = 15.5.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        val subtitleText = item.selectedOption?.takeIf { it.isNotBlank() } ?: item.description
        if (subtitleText.isNotBlank()) {
          Text(
            text = subtitleText,
            fontSize = 12.sp,
            color = CartMutedLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
          )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Tzs ${formatCurrency(item.totalPrice)}",
          fontSize = 15.5.sp,
          fontWeight = FontWeight.ExtraBold,
          color = CartInkPrimary
        )
      }

      // Horizontal Stepper: minus, count, solid dark circular plus
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.testTag("stepper_${item.id}")
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(
              onClickLabel = "Decrease ${item.name} quantity",
              onClick = onDecrease
            )
            .testTag("decrease_${item.id}")
        ) {
          Text(
            text = "−",
            fontSize = 18.sp,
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
          modifier = Modifier.widthIn(min = 18.dp)
        )

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(
              onClickLabel = "Increase ${item.name} quantity",
              onClick = onIncrease
            )
            .testTag("increase_${item.id}")
        ) {
          Surface(
            shape = CircleShape,
            color = CartInkPrimary,
            modifier = Modifier.size(32.dp)
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
              Text(
                text = "+",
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

private fun formatCurrency(amount: Int): String = FormatUtils.formatNumber(amount)
