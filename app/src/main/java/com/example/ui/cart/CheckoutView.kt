package com.example.ui.cart

import android.content.Context
import androidx.activity.compose.BackHandler
import com.example.util.ClipboardUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.MobilePaymentNetwork
import com.example.data.UserSessionManager
import com.example.data.firebase.PaymentInstructionDetails
import com.example.data.payment.AwaitingGatewayPaymentState
import com.example.model.CartItem
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.CartPaymentOptionLogo
import com.example.ui.components.MenuFoodImage
import com.example.ui.components.PaymentNetworkIcon
import com.example.ui.components.staggeredEntrance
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
import kotlinx.coroutines.delay

@Composable
fun CheckoutView(
  cartItems: List<CartItem>,
  subtotal: Int,
  deliveryFee: Long,
  serviceFee: Long,
  total: Long,
  fulfillmentType: OrderFulfillmentType,
  onFulfillmentTypeChange: (OrderFulfillmentType) -> Unit,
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
  modifier: Modifier = Modifier,
  awaitingPayment: AwaitingGatewayPaymentState? = null,
  onRefreshPaymentStatus: () -> Unit = {},
  onDismissAwaitingPayment: () -> Unit = {}
) {
  BackHandler(enabled = !isSubmitting && awaitingPayment == null, onBack = onBack)

  val context = LocalContext.current
  val savedMethods = remember { UserSessionManager.getSavedPaymentMethods(context) }
  val totalItemCount = remember(cartItems) { cartItems.sumOf { it.quantity } }
  val subtleCardBorder = BorderStroke(1.dp, Color.Black.copy(alpha = 0.07f))

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(CartSurfaceCanvas)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("checkout_screen_root")
  ) {
    // Minimalist Top Header: Circular Back Button + Centered "Checkout"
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
          shadowElevation = 0.dp,
          border = subtleCardBorder,
          modifier = Modifier.size(40.dp)
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
              contentDescription = "Back to cart",
              tint = CartInkPrimary,
              modifier = Modifier.size(20.dp)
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

    // Main Scrollable Body (No delivery location clutter — crisp monochrome cards)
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

      // SECTION 1: Delivery time (Minimalist Express vs Schedule selector)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "Delivery time",
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          color = CartMutedLabel
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          val isDelivery = fulfillmentType == OrderFulfillmentType.DELIVERY
          Surface(
            onClick = { onFulfillmentTypeChange(OrderFulfillmentType.DELIVERY) },
            shape = RoundedCornerShape(16.dp),
            color = if (isDelivery) CartInkPrimary else SurfacePure,
            shadowElevation = 0.dp,
            border = if (isDelivery) null else subtleCardBorder,
            modifier = Modifier
              .weight(1f)
              .testTag("fulfillment_delivery_option")
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = Icons.Outlined.Schedule,
                  contentDescription = null,
                  tint = if (isDelivery) SurfacePure else CartInkPrimary,
                  modifier = Modifier.size(17.dp)
                )
                Text(
                  text = "Express",
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isDelivery) SurfacePure else CartInkPrimary
                )
              }
              Text(
                text = "15-20 mins · Tzs ${FormatUtils.formatNumber(deliveryFee.toInt())}",
                fontSize = 11.5.sp,
                color = if (isDelivery) SurfacePure.copy(alpha = 0.72f) else CartMutedLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          val isDineIn = fulfillmentType == OrderFulfillmentType.DINE_IN
          Surface(
            onClick = { onFulfillmentTypeChange(OrderFulfillmentType.DINE_IN) },
            shape = RoundedCornerShape(16.dp),
            color = if (isDineIn) CartInkPrimary else SurfacePure,
            shadowElevation = 0.dp,
            border = if (isDineIn) null else subtleCardBorder,
            modifier = Modifier
              .weight(1f)
              .testTag("fulfillment_dine_in_option")
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = Icons.Outlined.Schedule,
                  contentDescription = null,
                  tint = if (isDineIn) SurfacePure else CartInkPrimary,
                  modifier = Modifier.size(17.dp)
                )
                Text(
                  text = "Schedule",
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isDineIn) SurfacePure else CartInkPrimary
                )
              }
              Text(
                text = "From 6:00 PM",
                fontSize = 11.5.sp,
                color = if (isDineIn) SurfacePure.copy(alpha = 0.72f) else CartMutedLabel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }

        if (fulfillmentType == OrderFulfillmentType.DINE_IN) {
          val isReserveTimeValid = isValidEveningReservationTime(reservationTime)
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = SurfacePure,
            shadowElevation = 0.dp,
            border = subtleCardBorder,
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
                  color = CartSoftControlBg,
                  border = subtleCardBorder,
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
                      Text(reservationDate, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = CartInkPrimary)
                    }
                  }
                }

                Surface(
                  onClick = onPickTime,
                  shape = RoundedCornerShape(12.dp),
                  color = CartSoftControlBg,
                  border = BorderStroke(
                    width = if (isReserveTimeValid) 1.dp else 1.5.dp,
                    color = if (isReserveTimeValid) Color.Black.copy(alpha = 0.07f) else CartInkPrimary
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
                      tint = CartInkPrimary,
                      modifier = Modifier.size(15.dp)
                    )
                    Column {
                      Text(
                        text = "Time (From 6:00 PM)",
                        fontSize = 10.sp,
                        color = if (isReserveTimeValid) TextSubdued else CartInkPrimary
                      )
                      Text(
                        text = formatReservationDisplayTime(reservationTime),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextOnSurface
                      )
                    }
                  }
                }
              }

              if (!isReserveTimeValid) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = CartSoftControlBg,
                  border = subtleCardBorder,
                  modifier = Modifier.fillMaxWidth()
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Default.Schedule,
                      contentDescription = null,
                      tint = CartInkPrimary,
                      modifier = Modifier.size(15.dp)
                    )
                    Text(
                      text = "Reserve mode starts from 6:00 PM in the evening. Times earlier than 6:00 PM cannot proceed.",
                      fontSize = 11.5.sp,
                      fontWeight = FontWeight.Medium,
                      color = CartInkPrimary,
                      modifier = Modifier.testTag("reservation_time_error")
                    )
                  }
                }
              }

              OutlinedTextField(
                value = specialInstructions,
                onValueChange = onSpecialInstructionsChange,
                label = { Text("Seating note (Optional)", fontSize = 12.sp) },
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

      // SECTION 2: Payment method (2 horizontal logos + minimalist number reveal & sender inputs)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 2),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "Payment method",
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          color = CartMutedLabel
        )

        Surface(
          shape = RoundedCornerShape(18.dp),
          color = SurfacePure,
          shadowElevation = 0.dp,
          border = subtleCardBorder,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("checkout_payment_methods_card")
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              MobilePaymentProvider.entries.forEach { provider ->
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

                Surface(
                  onClick = { onSelectProvider(provider) },
                  shape = RoundedCornerShape(14.dp),
                  color = SurfacePure,
                  shadowElevation = 0.dp,
                  border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) CartInkPrimary else Color.Black.copy(alpha = 0.08f)
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .testTag(rowTag)
                ) {
                  CartPaymentOptionLogo(
                    network = provider.network,
                    modifier = Modifier.testTag(logoTag)
                  )
                }
              }
            }

            AnimatedVisibility(visible = selectedProvider != null) {
              selectedProvider?.let { chosen ->
                val companyPayNumber = providerInstructions[chosen.code]
                  ?.accountNumber
                  ?.trim()
                  ?.takeIf { it.isNotBlank() }
                  ?: chosen.defaultCompanyNumber

                var copied by remember(chosen.code, companyPayNumber) { mutableStateOf(false) }

                LaunchedEffect(copied, chosen.code) {
                  if (copied) {
                    delay(2000L)
                    copied = false
                  }
                }

                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = CartSoftControlBg,
                  border = subtleCardBorder,
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("selected_payment_number_box_${chosen.code}")
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                  ) {
                    Text(
                      text = companyPayNumber,
                      fontSize = 17.sp,
                      fontWeight = FontWeight.ExtraBold,
                      color = CartInkPrimary,
                      letterSpacing = 0.5.sp,
                      modifier = Modifier.testTag("company_pay_number_${chosen.code}")
                    )

                    Surface(
                      onClick = {
                        ClipboardUtils.copyText(context, "Payment Number", companyPayNumber)
                        copied = true
                      },
                      shape = RoundedCornerShape(9999.dp),
                      color = if (copied) CartInkPrimary else SurfacePure,
                      border = BorderStroke(
                        width = 1.dp,
                        color = if (copied) CartInkPrimary else BorderMuted
                      ),
                      modifier = Modifier.testTag("copy_pay_number_button_${chosen.code}")
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                      ) {
                        Icon(
                          imageVector = Icons.Default.ContentCopy,
                          contentDescription = if (copied) "Copied payment number" else "Copy payment number",
                          tint = if (copied) SurfacePure else CartInkPrimary,
                          modifier = Modifier.size(13.dp)
                        )
                        Text(
                          text = if (copied) "Copied" else "Copy",
                          fontSize = 12.sp,
                          fontWeight = FontWeight.SemiBold,
                          color = if (copied) SurfacePure else CartInkPrimary,
                          modifier = Modifier.testTag("copy_pay_number_label_${chosen.code}")
                        )
                      }
                    }
                  }
                }
              }
            }

            if (savedMethods.isNotEmpty()) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                savedMethods.forEachIndexed { index, method ->
                  val isUsingSaved = senderPhoneInput == method.phoneNumber &&
                    (method.accountName.isBlank() || senderNameInput == method.accountName)

                  Surface(
                    onClick = {
                      onSenderPhoneChange(method.phoneNumber)
                      if (method.accountName.isNotBlank()) {
                        onSenderNameChange(method.accountName)
                      }
                      if (method.network == MobilePaymentNetwork.MPESA) {
                        onSelectProvider(MobilePaymentProvider.MPESA)
                      } else if (method.network == MobilePaymentNetwork.MIXX_BY_YAS) {
                        onSelectProvider(MobilePaymentProvider.MIXX_BY_YAS)
                      }
                    },
                    shape = RoundedCornerShape(9999.dp),
                    color = if (isUsingSaved) CartInkPrimary else CartSoftControlBg,
                    border = if (isUsingSaved) null else subtleCardBorder,
                    modifier = Modifier.testTag(
                      if (index == 0) "saved_payment_option_card" else "saved_payment_option_card_$index"
                    )
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                      PaymentNetworkIcon(
                        network = method.network,
                        size = 20.dp
                      )
                      Text(
                        text = method.phoneNumber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isUsingSaved) SurfacePure else CartInkPrimary
                      )
                      if (isUsingSaved) {
                        Icon(
                          imageVector = Icons.Default.Check,
                          contentDescription = "Selected saved number",
                          tint = SurfacePure,
                          modifier = Modifier.size(14.dp)
                        )
                      }
                    }
                  }
                }
              }
            }

            HorizontalDivider(color = CartDividerSubtle)

            OutlinedTextField(
              value = senderPhoneInput,
              onValueChange = onSenderPhoneChange,
              label = { Text("Mobile number", fontSize = 12.sp) },
              placeholder = { Text("07XXXXXXXX", fontSize = 12.sp) },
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
              label = { Text("Account name", fontSize = 12.sp) },
              placeholder = { Text("Full name on SIM", fontSize = 12.sp) },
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

    // Minimalist Bottom Pinned Summary & Pay CTA
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 3)
        .background(CartSurfaceCanvas)
    ) {
      HorizontalDivider(color = CartDividerSubtle)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                shape = RoundedCornerShape(9.dp),
                color = SurfacePure,
                shadowElevation = 0.dp,
                border = subtleCardBorder,
                modifier = Modifier.size(34.dp)
              ) {
                MenuFoodImage(
                  imageRes = item.imageRes,
                  imageUrl = item.imageUrl,
                  contentDescription = item.name,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(9.dp))
                )
              }
            }
            if (cartItems.size > 3) {
              Surface(
                shape = RoundedCornerShape(9.dp),
                color = CartSoftControlBg,
                border = subtleCardBorder,
                modifier = Modifier.size(34.dp)
              ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                  Text(
                    text = "+${cartItems.size - 3}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = CartInkPrimary
                  )
                }
              }
            }
          }

          Column(horizontalAlignment = Alignment.End) {
            Text(
              text = "Total · $totalItemCount ${if (totalItemCount == 1) "item" else "items"}",
              fontSize = 12.sp,
              color = CartMutedLabel
            )
            val serviceSuffix = if (serviceFee > 0L) " (incl. fees)" else ""
            Text(
              text = "Tzs ${FormatUtils.formatNumber(total.toInt())}$serviceSuffix",
              fontSize = 19.sp,
              fontWeight = FontWeight.ExtraBold,
              color = CartInkPrimary,
              modifier = Modifier.testTag("checkout_total_amount")
            )
          }
        }

        Button(
          onClick = onSubmitOrder,
          enabled = !isSubmitting,
          shape = RoundedCornerShape(9999.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = CartInkPrimary,
            contentColor = SurfacePure
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("submit_order_button")
        ) {
          if (isSubmitting) {
            CircularProgressIndicator(
              color = SurfacePure,
              strokeWidth = 2.5.dp,
              modifier = Modifier
                .size(22.dp)
                .semantics { contentDescription = "Submitting order" }
                .testTag("submit_order_loading_loader")
            )
          } else {
            Text(
              text = "Pay now",
              fontSize = 15.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = SurfacePure
            )
          }
        }
      }
    }
  }

  awaitingPayment?.let { awaiting ->
    AwaitingGatewayPaymentDialog(
      state = awaiting,
      onCheckStatus = onRefreshPaymentStatus,
      onDismiss = onDismissAwaitingPayment
    )
  }
}

@Composable
private fun AwaitingGatewayPaymentDialog(
  state: AwaitingGatewayPaymentState,
  onCheckStatus: () -> Unit,
  onDismiss: () -> Unit
) {
  var nowMillis by remember(state.transactionId) { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(state.expiresAtMillis) {
    while (state.expiresAtMillis > 0L) {
      nowMillis = System.currentTimeMillis()
      if (nowMillis >= state.expiresAtMillis) break
      delay(1_000L)
    }
  }

  val remainingSeconds = ((state.expiresAtMillis - nowMillis) / 1000L).coerceAtLeast(0L)
  val formattedTimer = remember(remainingSeconds) {
    val mins = remainingSeconds / 60L
    val secs = remainingSeconds % 60L
    String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      dismissOnBackPress = true,
      dismissOnClickOutside = false
    )
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = SurfacePure,
      border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.08f)),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("awaiting_payment_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(
          text = "Check your phone",
          fontSize = 19.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("awaiting_payment_title")
        )

        if (state.orderNumber.isNotBlank()) {
          Text(
            text = "${state.orderNumber} · ${state.providerDisplay}",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = CartMutedLabel,
            textAlign = TextAlign.Center
          )
        }

        Text(
          text = "Enter your mobile money PIN on ${state.phone} to confirm Tzs ${FormatUtils.formatNumber(state.amountTzs)}.",
          fontSize = 14.sp,
          color = TextOnSurface,
          textAlign = TextAlign.Center
        )

        if (state.expiresAtMillis > 0L) {
          Surface(
            shape = RoundedCornerShape(9999.dp),
            color = CartSoftControlBg,
            modifier = Modifier.testTag("awaiting_payment_timer_badge")
          ) {
            Text(
              text = if (remainingSeconds > 0L) {
                "Time remaining $formattedTimer"
              } else {
                "Confirmation window expired"
              },
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = CartInkPrimary,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
          }
        }

        state.statusMessage?.takeIf { it.isNotBlank() }?.let { message ->
          Text(
            text = message,
            fontSize = 12.5.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("awaiting_payment_status_message")
          )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Button(
          onClick = onCheckStatus,
          enabled = !state.isCheckingStatus,
          shape = RoundedCornerShape(9999.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = CartInkPrimary,
            contentColor = SurfacePure
          ),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("check_payment_status_button")
        ) {
          if (state.isCheckingStatus) {
            CircularProgressIndicator(
              color = SurfacePure,
              strokeWidth = 2.dp,
              modifier = Modifier.size(20.dp)
            )
          } else {
            Text(
              text = "Check Payment Status",
              fontSize = 14.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = SurfacePure
            )
          }
        }

        TextButton(
          onClick = onDismiss,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("dismiss_awaiting_payment_button")
        ) {
          Text(
            text = "Cancel & Change Method",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            color = CartMutedLabel
          )
        }
      }
    }
  }
}
