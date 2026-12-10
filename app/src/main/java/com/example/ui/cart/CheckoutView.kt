package com.example.ui.cart

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MobilePaymentNetwork
import com.example.data.UserSessionManager
import com.example.data.firebase.PaymentInstructionDetails
import com.example.model.CartItem
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.CheckoutPaymentLogoTile
import com.example.ui.components.MenuFoodImage
import com.example.ui.components.PancakeFlipLoader
import com.example.ui.components.PaymentNetworkIcon
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CartDividerSubtle
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartLimeAccent
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.CartSoftControlBg
import com.example.ui.theme.CartSurfaceCanvas
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun CheckoutView(
  cartItems: List<CartItem>,
  subtotal: Int,
  deliveryFee: Long,
  serviceFee: Long,
  total: Long,
  fulfillmentType: OrderFulfillmentType,
  onFulfillmentTypeChange: (OrderFulfillmentType) -> Unit,
  defaultAddress: String,
  reservationDate: String,
  reservationTime: String,
  specialInstructions: String,
  onSpecialInstructionsChange: (String) -> Unit,
  onPickDate: () -> Unit,
  onPickTime: () -> Unit,
  selectedProvider: MobilePaymentProvider?,
  providerInstructions: Map<String, PaymentInstructionDetails>,
  onSelectProvider: (MobilePaymentProvider) -> Unit,
  senderPhoneInput: String,
  onSenderPhoneChange: (String) -> Unit,
  senderNameInput: String,
  onSenderNameChange: (String) -> Unit,
  isSubmitting: Boolean,
  isInternetAvailable: Boolean,
  submissionError: String?,
  submissionErrorIsNetwork: Boolean,
  onDismissError: () -> Unit,
  onSubmitOrder: () -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier
) {
  BackHandler(enabled = !isSubmitting, onBack = onBack)

  val context = LocalContext.current
  val savedMethods = remember { UserSessionManager.getSavedPaymentMethods(context) }
  val totalItemCount = remember(cartItems) { cartItems.sumOf { it.quantity } }

  val addressParts = remember(defaultAddress) {
    val trimmed = defaultAddress.trim()
    val commaIdx = trimmed.indexOf(',')
    if (commaIdx > 0 && commaIdx < trimmed.length - 1) {
      trimmed.substring(0, commaIdx).trim() to trimmed.substring(commaIdx + 1).trim()
    } else {
      trimmed.ifBlank { "Home" } to "Dar es Salaam"
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(CartSurfaceCanvas)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("checkout_screen_root")
  ) {
    // Top Header: White Circular Back Button + Centered "Checkout"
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
          .clickable(enabled = !isSubmitting, onClick = onBack)
          .testTag("checkout_back_button")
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
              contentDescription = "Back to cart",
              tint = CartInkPrimary,
              modifier = Modifier.size(22.dp)
            )
          }
        }
      }

      Text(
        text = "Checkout",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = CartInkPrimary,
        letterSpacing = (-0.3).sp,
        modifier = Modifier.align(Alignment.Center)
      )
    }

    // Main Scrollable Body
    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      if (!isInternetAvailable || submissionError != null) {
        val showNetwork = !isInternetAvailable || submissionErrorIsNetwork
        AppInlineErrorBanner(
          title = if (showNetwork) "No Internet Connection" else null,
          message = submissionError ?: "Connect to the internet to complete payment and place your order.",
          isNetworkError = showNetwork,
          onDismiss = if (submissionError != null) onDismissError else null,
          testTag = if (showNetwork) "payment_modal_offline_banner" else "payment_modal_error_banner"
        )
      }

      // SECTION 1: Deliver to
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "Deliver to",
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Medium,
          color = CartMutedLabel
        )

        Surface(
          onClick = { onFulfillmentTypeChange(OrderFulfillmentType.DELIVERY) },
          shape = RoundedCornerShape(20.dp),
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.03f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("fulfillment_card")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Surface(
              shape = CircleShape,
              color = CartSoftControlBg,
              modifier = Modifier.size(40.dp)
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                  imageVector = Icons.Outlined.LocationOn,
                  contentDescription = "Delivery address",
                  tint = CartInkPrimary,
                  modifier = Modifier.size(20.dp)
                )
              }
            }

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = addressParts.first,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = CartInkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = addressParts.second,
                fontSize = 12.5.sp,
                color = CartMutedLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
              contentDescription = null,
              tint = CartMutedLabel,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }

      // SECTION 2: Delivery time (2 side-by-side cards: Express vs Schedule)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 2),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "Delivery time",
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Medium,
          color = CartMutedLabel
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          val isDelivery = fulfillmentType == OrderFulfillmentType.DELIVERY
          Surface(
            onClick = { onFulfillmentTypeChange(OrderFulfillmentType.DELIVERY) },
            shape = RoundedCornerShape(20.dp),
            color = if (isDelivery) CartInkPrimary else SurfacePure,
            shadowElevation = if (isDelivery) 3.dp else 1.5.dp,
            border = if (isDelivery) null else BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
            modifier = Modifier
              .weight(1f)
              .testTag("fulfillment_delivery_option")
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = if (isDelivery) SurfacePure else CartInkPrimary,
                modifier = Modifier.size(22.dp)
              )
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Express",
                  fontSize = 15.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isDelivery) SurfacePure else CartInkPrimary
                )
                Text(
                  text = "15-20 mins · Tzs ${FormatUtils.formatNumber(deliveryFee.toInt())}",
                  fontSize = 12.sp,
                  color = if (isDelivery) SurfacePure.copy(alpha = 0.72f) else CartMutedLabel,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }

          val isDineIn = fulfillmentType == OrderFulfillmentType.DINE_IN
          Surface(
            onClick = { onFulfillmentTypeChange(OrderFulfillmentType.DINE_IN) },
            shape = RoundedCornerShape(20.dp),
            color = if (isDineIn) CartInkPrimary else SurfacePure,
            shadowElevation = if (isDineIn) 3.dp else 1.5.dp,
            border = if (isDineIn) null else BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
            modifier = Modifier
              .weight(1f)
              .testTag("fulfillment_dine_in_option")
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = if (isDineIn) SurfacePure else CartInkPrimary,
                modifier = Modifier.size(22.dp)
              )
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "Schedule",
                  fontSize = 15.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isDineIn) SurfacePure else CartInkPrimary
                )
                Text(
                  text = "From 6:00 PM",
                  fontSize = 12.sp,
                  color = if (isDineIn) SurfacePure.copy(alpha = 0.72f) else CartMutedLabel,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }

        if (fulfillmentType == OrderFulfillmentType.DINE_IN) {
          val isReserveTimeValid = isValidEveningReservationTime(reservationTime)
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurfacePure,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Surface(
                  onClick = onPickDate,
                  shape = RoundedCornerShape(12.dp),
                  color = BackgroundCream,
                  border = BorderStroke(1.dp, BorderMuted),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("reservation_date_picker")
                ) {
                  Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(
                      Icons.Default.CalendarToday,
                      contentDescription = null,
                      tint = CartInkPrimary,
                      modifier = Modifier.size(15.dp)
                    )
                    Column {
                      Text("Date", fontSize = 10.sp, color = TextSubdued)
                      Text(reservationDate, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }

                Surface(
                  onClick = onPickTime,
                  shape = RoundedCornerShape(12.dp),
                  color = if (isReserveTimeValid) BackgroundCream else ErrorRed.copy(alpha = 0.08f),
                  border = BorderStroke(
                    width = if (isReserveTimeValid) 1.dp else 1.5.dp,
                    color = if (isReserveTimeValid) BorderMuted else ErrorRed
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("reservation_time_picker")
                ) {
                  Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(
                      Icons.Default.Schedule,
                      contentDescription = null,
                      tint = if (isReserveTimeValid) CartInkPrimary else ErrorRed,
                      modifier = Modifier.size(15.dp)
                    )
                    Column {
                      Text(
                        text = "Time (From 6:00 PM)",
                        fontSize = 10.sp,
                        color = if (isReserveTimeValid) TextSubdued else ErrorRed
                      )
                      Text(
                        text = formatReservationDisplayTime(reservationTime),
                        fontSize = 12.5.sp,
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
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Medium,
                  color = ErrorRed,
                  modifier = Modifier.testTag("reservation_time_error")
                )
              }

              OutlinedTextField(
                value = specialInstructions,
                onValueChange = onSpecialInstructionsChange,
                label = { Text("Special seating requests (Optional)", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = CartInkPrimary,
                  unfocusedBorderColor = BorderMuted
                )
              )
            }
          }
        }
      }

      // SECTION 3: Payment method (2 logos only + copyable company numbers + sender details)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 3),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "Payment method",
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Medium,
          color = CartMutedLabel
        )

        Surface(
          shape = RoundedCornerShape(20.dp),
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.03f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("checkout_payment_methods_card")
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            MobilePaymentProvider.entries.forEachIndexed { idx, provider ->
              val isSelected = selectedProvider == provider
              val rowTag = if (provider == MobilePaymentProvider.MIXX_BY_YAS) {
                "payment_method_mixx_by_yas"
              } else {
                "payment_method_mpesa"
              }
              val logoTag = if (provider == MobilePaymentProvider.MIXX_BY_YAS) {
                "payment_logo_mixx_by_yas"
              } else {
                "payment_logo_mpesa"
              }
              val companyPayNumber = providerInstructions[provider.code]
                ?.accountNumber
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: provider.defaultCompanyNumber

              var copied by remember(companyPayNumber) { mutableStateOf(false) }

              LaunchedEffect(copied) {
                if (copied) {
                  delay(2000L)
                  copied = false
                }
              }

              fun copyCompanyPayNumber() {
                onSelectProvider(provider)
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Payment Number", companyPayNumber))
                copied = true
              }

              Surface(
                onClick = { onSelectProvider(provider) },
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) CartSoftControlBg.copy(alpha = 0.8f) else SurfacePure,
                border = BorderStroke(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color = if (isSelected) CartInkPrimary else Color.Black.copy(alpha = 0.06f)
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag(rowTag)
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  CheckoutPaymentLogoTile(
                    network = provider.network,
                    modifier = Modifier.testTag(logoTag)
                  )

                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Text(
                      text = companyPayNumber,
                      fontSize = 15.5.sp,
                      fontWeight = FontWeight.ExtraBold,
                      color = CartInkPrimary,
                      letterSpacing = 0.4.sp,
                      modifier = Modifier.testTag("company_pay_number_${provider.code}")
                    )

                    Surface(
                      onClick = { copyCompanyPayNumber() },
                      shape = RoundedCornerShape(9999.dp),
                      color = if (copied) Color(0xFFECFDF5) else CartSoftControlBg,
                      border = BorderStroke(
                        width = 1.dp,
                        color = if (copied) Color(0xFF047857).copy(alpha = 0.35f) else BorderMuted
                      ),
                      modifier = Modifier.testTag("copy_pay_number_button_${provider.code}")
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                      ) {
                        Icon(
                          imageVector = Icons.Default.ContentCopy,
                          contentDescription = if (copied) "Copied payment number" else "Copy payment number",
                          tint = if (copied) Color(0xFF047857) else CartInkPrimary,
                          modifier = Modifier.size(13.dp)
                        )
                        Text(
                          text = if (copied) "Copied" else "Copy",
                          fontSize = 12.sp,
                          fontWeight = FontWeight.Bold,
                          color = if (copied) Color(0xFF047857) else CartInkPrimary,
                          modifier = Modifier.testTag("copy_pay_number_label_${provider.code}")
                        )
                      }
                    }
                  }
                }
              }

              if (idx == 0) {
                HorizontalDivider(color = CartDividerSubtle)
              }
            }

            if (savedMethods.isNotEmpty()) {
              savedMethods.forEachIndexed { index, method ->
                val isUsingSaved = senderPhoneInput == method.phoneNumber &&
                  (method.accountName.isBlank() || senderNameInput == method.accountName)

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = if (isUsingSaved) BrandBlue.copy(alpha = 0.08f) else CartSoftControlBg,
                  border = BorderStroke(
                    1.5.dp,
                    if (isUsingSaved) BrandBlue else BorderMuted
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                      onSenderPhoneChange(method.phoneNumber)
                      if (method.accountName.isNotBlank()) {
                        onSenderNameChange(method.accountName)
                      }
                      if (method.network == MobilePaymentNetwork.MPESA) {
                        onSelectProvider(MobilePaymentProvider.MPESA)
                      } else if (method.network == MobilePaymentNetwork.MIXX_BY_YAS) {
                        onSelectProvider(MobilePaymentProvider.MIXX_BY_YAS)
                      }
                    }
                    .testTag(if (index == 0) "saved_payment_option_card" else "saved_payment_option_card_$index")
                ) {
                  Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    PaymentNetworkIcon(
                      network = method.network,
                      size = 30.dp
                    )

                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = method.phoneNumber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isUsingSaved) BrandBlue else TextOnSurface
                      )
                      if (method.accountName.isNotBlank()) {
                        Text(
                          text = method.accountName,
                          fontSize = 11.5.sp,
                          color = TextSubdued
                        )
                      }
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

            HorizontalDivider(color = CartDividerSubtle)

            OutlinedTextField(
              value = senderPhoneInput,
              onValueChange = onSenderPhoneChange,
              label = { Text("Sender Mobile Number (e.g. 07XXXXXXXX)", fontSize = 12.sp) },
              placeholder = { Text("Enter Sender Phone", fontSize = 12.sp) },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("sender_phone_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CartInkPrimary,
                unfocusedBorderColor = BorderMuted
              )
            )

            OutlinedTextField(
              value = senderNameInput,
              onValueChange = onSenderNameChange,
              label = { Text("Sender Full Name (as registered on SIM)", fontSize = 12.sp) },
              placeholder = { Text("e.g. Juma Hamisi", fontSize = 12.sp) },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("sender_name_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CartInkPrimary,
                unfocusedBorderColor = BorderMuted
              )
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
    }

    // Bottom Pinned Item Thumbnails + Total + Lime/Dark Swipe-to-Pay Pill
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("checkout_order_summary_card"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          cartItems.take(3).forEach { item ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = SurfacePure,
              shadowElevation = 1.dp,
              border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
              modifier = Modifier.size(38.dp)
            ) {
              MenuFoodImage(
                imageRes = item.imageRes,
                imageUrl = item.imageUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(RoundedCornerShape(10.dp))
              )
            }
          }
          if (cartItems.size > 3) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = CartSoftControlBg,
              modifier = Modifier.size(38.dp)
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                  text = "+${cartItems.size - 3}",
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = CartInkPrimary
                )
              }
            }
          }
        }

        Column(horizontalAlignment = Alignment.End) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Total",
              fontSize = 12.5.sp,
              color = CartMutedLabel
            )
            Text(
              text = "$totalItemCount ${if (totalItemCount == 1) "item" else "items"}",
              fontSize = 12.5.sp,
              color = CartMutedLabel
            )
          }
          val serviceSuffix = if (serviceFee > 0L) " (incl. fees)" else ""
          Text(
            text = "Tzs ${FormatUtils.formatNumber(total.toInt())}$serviceSuffix",
            fontSize = 21.sp,
            fontWeight = FontWeight.ExtraBold,
            color = CartInkPrimary,
            modifier = Modifier.testTag("checkout_total_amount")
          )
        }
      }

      SwipeToPayPillButton(
        totalAmountFormatted = "Tzs ${FormatUtils.formatNumber(total.toInt())}",
        isSubmitting = isSubmitting,
        onSubmit = onSubmitOrder,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("submit_order_button")
      )
    }
  }
}

@Composable
private fun SwipeToPayPillButton(
  totalAmountFormatted: String,
  isSubmitting: Boolean,
  onSubmit: () -> Unit,
  modifier: Modifier = Modifier
) {
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }
  val density = LocalDensity.current

  Surface(
    onClick = { if (!isSubmitting) onSubmit() },
    enabled = !isSubmitting,
    shape = RoundedCornerShape(9999.dp),
    color = CartInkPrimary,
    shadowElevation = 4.dp,
    modifier = modifier.height(60.dp)
  ) {
    if (isSubmitting) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        PancakeFlipLoader(
          loaderSize = 30.dp,
          handleAccentColor = Color(0xFFDBEAFE),
          eyeletColor = SurfacePure,
          contentDescriptionText = "Submitting order",
          modifier = Modifier.testTag("submit_order_loading_loader")
        )
      }
    } else {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 6.dp)
          .pointerInput(onSubmit) {
            val maxDragPx = (size.width - with(density) { 60.dp.toPx() }).coerceAtLeast(1f)
            detectHorizontalDragGestures(
              onDragEnd = {
                if (dragOffsetPx >= maxDragPx * 0.45f) {
                  onSubmit()
                }
                dragOffsetPx = 0f
              },
              onDragCancel = { dragOffsetPx = 0f },
              onHorizontalDrag = { _, dragAmount ->
                dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(0f, maxDragPx)
              }
            )
          }
      ) {
        Text(
          text = buildAnnotatedString {
            append("Swipe to pay $totalAmountFormatted  ")
            withStyle(SpanStyle(color = SurfacePure.copy(alpha = 0.55f), fontWeight = FontWeight.Medium)) {
              append(">>>")
            }
          },
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold,
          color = SurfacePure,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .align(Alignment.Center)
            .padding(start = 44.dp, end = 8.dp)
        )

        Surface(
          shape = CircleShape,
          color = CartLimeAccent,
          modifier = Modifier
            .align(Alignment.CenterStart)
            .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
            .size(48.dp)
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = "Pay now",
              tint = CartInkPrimary,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }
    }
  }
}
