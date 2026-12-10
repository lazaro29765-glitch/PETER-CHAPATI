package com.example.ui.cart

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MobilePaymentNetwork
import com.example.data.UserSessionManager
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.CheckoutPaymentLogoTile
import com.example.ui.components.PancakeFlipLoader
import com.example.ui.components.PaymentNetworkIcon
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CartCanvasLight
import com.example.ui.theme.CartCurrencyAccent
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.CartMutedLabel
import com.example.ui.theme.CartSoftControlBg
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils
import kotlinx.coroutines.delay

@Composable
fun CheckoutView(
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
  onSelectProvider: (MobilePaymentProvider) -> Unit,
  senderPhoneInput: String,
  onSenderPhoneChange: (String) -> Unit,
  senderNameInput: String,
  onSenderNameChange: (String) -> Unit,
  showSenderDetails: Boolean,
  onToggleSenderDetails: () -> Unit,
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
  var showMenu by remember { mutableStateOf(false) }

  val addressParts = remember(defaultAddress) {
    val trimmed = defaultAddress.trim()
    val commaIdx = trimmed.indexOf(',')
    if (commaIdx > 0 && commaIdx < trimmed.length - 1) {
      trimmed.substring(0, commaIdx).trim() to trimmed.substring(commaIdx + 1).trim()
    } else {
      trimmed.ifBlank { "Current Location" } to "Dar es Salaam"
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(CartCanvasLight)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("checkout_screen_root")
  ) {
    // Top Header: Circular Back, Centered "Checkout", Circular Menu Button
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
          color = CartSoftControlBg,
          modifier = Modifier.size(42.dp)
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to cart",
              tint = CartInkPrimary,
              modifier = Modifier.size(19.dp)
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

      Box(modifier = Modifier.align(Alignment.CenterEnd)) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = !isSubmitting) { showMenu = true }
            .testTag("checkout_menu_button")
        ) {
          Surface(
            shape = CircleShape,
            color = CartSoftControlBg,
            modifier = Modifier.size(42.dp)
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
              Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Checkout options",
                tint = CartInkPrimary,
                modifier = Modifier.size(19.dp)
              )
            }
          }
        }

        DropdownMenu(
          expanded = showMenu,
          onDismissRequest = { showMenu = false }
        ) {
          DropdownMenuItem(
            text = { Text("Doorstep Delivery") },
            onClick = {
              showMenu = false
              onFulfillmentTypeChange(OrderFulfillmentType.DELIVERY)
            }
          )
          DropdownMenuItem(
            text = { Text("Reserve Early (6:00 PM+)") },
            onClick = {
              showMenu = false
              onFulfillmentTypeChange(OrderFulfillmentType.DINE_IN)
            }
          )
          DropdownMenuItem(
            text = { Text(if (showSenderDetails) "Hide Sender Number" else "Add / Edit Sender Number") },
            onClick = {
              showMenu = false
              onToggleSenderDetails()
            }
          )
        }
      }
    }

    // Scrollable Cards Container
    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // CARD 1: Payment Methods (Logo-only rows + radio circle + Add Payment Method button)
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfacePure,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1)
          .testTag("checkout_payment_methods_card")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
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
            val matchingSaved = savedMethods.firstOrNull { it.network == provider.network }

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  onSelectProvider(provider)
                  if (matchingSaved != null) {
                    onSenderPhoneChange(matchingSaved.phoneNumber)
                    if (matchingSaved.accountName.isNotBlank()) {
                      onSenderNameChange(matchingSaved.accountName)
                    }
                  }
                }
                .padding(horizontal = 4.dp, vertical = 6.dp)
                .testTag(rowTag),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              CheckoutPaymentLogoTile(
                network = provider.network,
                modifier = Modifier.testTag(logoTag)
              )

              Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd
              ) {
                if (matchingSaved != null) {
                  Text(
                    text = maskPhoneForDisplay(matchingSaved.phoneNumber),
                    fontSize = 13.sp,
                    color = CartMutedLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }

              // Circular Radio Indicator
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(24.dp)
                  .clip(CircleShape)
                  .background(if (isSelected) CartInkPrimary else Color.Transparent)
                  .border(
                    width = if (isSelected) 0.dp else 1.5.dp,
                    color = if (isSelected) Color.Transparent else Color(0xFFD1D5DB),
                    shape = CircleShape
                  )
              ) {
                if (isSelected) {
                  Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = SurfacePure,
                    modifier = Modifier.size(14.dp)
                  )
                }
              }
            }
          }

          // Copyable Company Pay Number revealed once a payment option logo is selected
          AnimatedVisibility(visible = selectedProvider != null) {
            selectedProvider?.let { chosen ->
              val lipaNumber = chosen.defaultCompanyNumber
              var copied by remember(chosen) { mutableStateOf(false) }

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
                border = BorderStroke(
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
                    border = BorderStroke(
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

          // "+ Add Payment Method" Soft Gray Action Button
          Surface(
            onClick = onToggleSenderDetails,
            shape = RoundedCornerShape(14.dp),
            color = CartSoftControlBg,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("add_payment_method_button")
          ) {
            Row(
              modifier = Modifier.fillMaxSize(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center
            ) {
              Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = CartInkPrimary,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.size(8.dp))
              Text(
                text = "Add Payment Method",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = CartInkPrimary
              )
            }
          }

          // Expandable Sender Details & Saved Numbers
          AnimatedVisibility(visible = showSenderDetails) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                      modifier = Modifier.padding(12.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                      PaymentNetworkIcon(
                        network = method.network,
                        size = 32.dp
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
      }

      // CARD 2: Delivery Address / Reserve Early
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfacePure,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 2)
          .testTag("fulfillment_card")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = if (fulfillmentType == OrderFulfillmentType.DELIVERY) "Delivery Address" else "Reserve Early",
              fontSize = 15.5.sp,
              fontWeight = FontWeight.Bold,
              color = CartInkPrimary
            )

            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              val isDelivery = fulfillmentType == OrderFulfillmentType.DELIVERY
              Surface(
                onClick = { onFulfillmentTypeChange(OrderFulfillmentType.DELIVERY) },
                shape = RoundedCornerShape(9999.dp),
                color = if (isDelivery) CartInkPrimary else CartSoftControlBg,
                modifier = Modifier.testTag("fulfillment_delivery_option")
              ) {
                Text(
                  text = "Delivery",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = if (isDelivery) SurfacePure else CartMutedLabel,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
              }

              val isDineIn = fulfillmentType == OrderFulfillmentType.DINE_IN
              Surface(
                onClick = { onFulfillmentTypeChange(OrderFulfillmentType.DINE_IN) },
                shape = RoundedCornerShape(9999.dp),
                color = if (isDineIn) CartInkPrimary else CartSoftControlBg,
                modifier = Modifier.testTag("fulfillment_dine_in_option")
              ) {
                Text(
                  text = "Reserve early",
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = if (isDineIn) SurfacePure else CartMutedLabel,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
              }
            }
          }

          if (fulfillmentType == OrderFulfillmentType.DELIVERY) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onFulfillmentTypeChange(OrderFulfillmentType.DINE_IN) },
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = "Delivery address",
                tint = CartInkPrimary,
                modifier = Modifier.size(22.dp)
              )

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = addressParts.first,
                  fontSize = 14.5.sp,
                  fontWeight = FontWeight.SemiBold,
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
          } else {
            val isReserveTimeValid = isValidEveningReservationTime(reservationTime)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Surface(
                  onClick = onPickDate,
                  shape = RoundedCornerShape(10.dp),
                  color = BackgroundCream,
                  border = BorderStroke(1.dp, BorderMuted),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("reservation_date_picker")
                ) {
                  Row(
                    modifier = Modifier.padding(8.dp),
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
                      Text(reservationDate, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }

                Surface(
                  onClick = onPickTime,
                  shape = RoundedCornerShape(10.dp),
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
                    modifier = Modifier.padding(8.dp),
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
                        fontSize = 12.sp,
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
                shape = RoundedCornerShape(10.dp),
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

      // CARD 3: Order Summary
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfacePure,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.04f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 3)
          .testTag("checkout_order_summary_card")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(
            text = "Order Summary",
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Order Amount",
              fontSize = 14.sp,
              color = CartMutedLabel
            )
            Text(
              text = "Tzs ${FormatUtils.formatNumber(subtotal)}",
              fontSize = 14.sp,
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
              text = "Tzs ${FormatUtils.formatNumber(deliveryFee.toInt())}",
              fontSize = 14.sp,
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
                text = "Tzs ${FormatUtils.formatNumber(serviceFee.toInt())}",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = CartInkPrimary
              )
            }
          }

          HorizontalDivider(color = Color.Black.copy(alpha = 0.06f))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Total Amount",
              fontSize = 15.5.sp,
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
                text = FormatUtils.formatNumber(total.toInt()),
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                color = CartInkPrimary
              )
            }
          }
        }
      }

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

      Spacer(modifier = Modifier.height(8.dp))
    }

    // Bottom Pinned Pay Now CTA
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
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
          .height(56.dp)
          .testTag("submit_order_button")
      ) {
        if (isSubmitting) {
          PancakeFlipLoader(
            loaderSize = 30.dp,
            handleAccentColor = Color(0xFFDBEAFE),
            eyeletColor = SurfacePure,
            contentDescriptionText = "Submitting order",
            modifier = Modifier.testTag("submit_order_loading_loader")
          )
        } else {
          Text(
            text = "Pay Now",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = SurfacePure
          )
        }
      }
    }
  }
}

private fun maskPhoneForDisplay(phone: String): String {
  val cleaned = phone.trim()
  if (cleaned.length <= 4) return cleaned
  return "**** ${cleaned.takeLast(4)}"
}
