package com.example.ui.orders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.OrderQrEligibility
import com.example.data.firebase.OrderQrTokenDoc
import com.example.data.firebase.QrVerificationRepository
import com.example.model.ActiveOrder
import com.example.ui.components.AppErrorCard
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.NetworkConnectivityObserver
import com.example.util.QrCodeGenerator
import kotlinx.coroutines.flow.Flow

@Composable
fun OrderQrScreen(
  order: ActiveOrder,
  onBack: () -> Unit,
  tokenFlowProvider: ((String) -> Flow<Result<OrderQrTokenDoc?>>)? = null,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val resolvedOrderId = remember(order) { order.orderId.ifBlank { order.orderNumber } }
  val statusLabel = remember(order.status) { OrderQrEligibility.formatOrderStatusLabel(order.status) }

  var retryTrigger by remember { mutableIntStateOf(0) }
  var isLoading by remember { mutableStateOf(true) }
  var tokenDoc by remember { mutableStateOf<OrderQrTokenDoc?>(null) }
  var loadError by remember { mutableStateOf<AppError?>(null) }
  val isInternetAvailable by NetworkConnectivityObserver.rememberIsInternetAvailable()

  LaunchedEffect(resolvedOrderId, retryTrigger) {
    isLoading = true
    loadError = null
    try {
      val flow = tokenFlowProvider?.invoke(resolvedOrderId)
        ?: QrVerificationRepository(context).observeCustomerOrderQrToken(resolvedOrderId)
      flow.collect { result ->
        isLoading = false
        result
          .onSuccess { doc ->
            tokenDoc = doc
            loadError = null
          }
          .onFailure { throwable ->
            tokenDoc = null
            loadError = AppErrorMapper.fromThrowable(throwable, ErrorContext.QR_DISPLAY)
          }
      }
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (e: Exception) {
      isLoading = false
      tokenDoc = null
      loadError = AppErrorMapper.fromThrowable(e, ErrorContext.QR_DISPLAY)
    }
  }

  val qrBitmap = remember(tokenDoc?.token) {
    val raw = tokenDoc?.token.orEmpty()
    if (raw.isNotBlank()) QrCodeGenerator.generateQrImageBitmap(raw, sizePx = 640) else null
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("order_qr_screen_root")
  ) {
    // Top Branded Header with Back Button
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 0)
        .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Surface(
          shape = CircleShape,
          color = SurfacePure,
          border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
          modifier = Modifier.size(48.dp)
        ) {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .fillMaxSize()
              .testTag("order_qr_back_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Orders",
              tint = TextOnSurface,
              modifier = Modifier.size(20.dp)
            )
          }
        }

        Column {
          Text(
            text = "Order Verification",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            letterSpacing = (-0.4).sp
          )
          Text(
            text = "PETER CHAPATI",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = BrandBlue,
            letterSpacing = 1.sp
          )
        }
      }

      val scanCount = tokenDoc?.scanCount ?: 0
      if (scanCount > 0) {
        Surface(
          shape = CircleShape,
          color = Color(0xFF10B981),
          shadowElevation = 2.dp,
          border = BorderStroke(1.5.dp, Color.White),
          modifier = Modifier
            .defaultMinSize(minWidth = 38.dp, minHeight = 38.dp)
            .semantics { contentDescription = "Scanned $scanCount times" }
            .testTag("order_qr_scan_count_badge")
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Text(
              text = scanCount.toString(),
              fontSize = 14.sp,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
              textAlign = TextAlign.Center
            )
          }
        }
      } else {
        Surface(
          shape = CircleShape,
          color = SurfacePure,
          border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
          modifier = Modifier.size(42.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(5.dp)
          ) {
            Image(
              painter = painterResource(id = R.drawable.peter_chapati_splash_logo),
              contentDescription = "Peter Chapati Logo",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize()
            )
          }
        }
      }
    }

    val qrScrollState = rememberScrollState()
    ScrollRevealContainer(scrollState = qrScrollState) { viewportModifier ->
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .then(viewportModifier)
        .verticalScroll(qrScrollState)
        .padding(horizontal = 20.dp, vertical = 8.dp),
      contentAlignment = Alignment.TopCenter
    ) {
      Column(
        modifier = Modifier
          .widthIn(max = 520.dp)
          .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // Order Number & Cooking Status Summary Card (Zero PII displayed)
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
          modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index = 1)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "ORDER NUMBER",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = TextSubdued
              )
              Text(
                text = order.orderNumber,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextOnSurface,
                modifier = Modifier.testTag("order_qr_order_number")
              )
            }

            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = BrandBlue.copy(alpha = 0.12f)
            ) {
              Text(
                text = statusLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = BrandBlue,
                modifier = Modifier
                  .padding(horizontal = 12.dp, vertical = 6.dp)
                  .testTag("order_qr_status_label")
              )
            }
          }
        }

        when {
          isLoading -> {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 48.dp)
            ) {
              CircularProgressIndicator(
                color = BrandBlue,
                strokeWidth = 3.dp,
                modifier = Modifier
                  .size(36.dp)
                  .semantics { contentDescription = "Preparing verification code" }
                  .testTag("order_qr_loading_loader")
              )
            }
          }

          loadError != null -> {
            AppErrorCard(
              error = loadError!!,
              onPrimaryAction = { retryTrigger++ },
              secondaryActionLabel = "Go Back",
              onSecondaryAction = onBack,
              showSupportOption = true,
              cardTestTag = "order_qr_error_card",
              primaryActionTestTag = "order_qr_retry_button",
              modifier = Modifier.staggeredEntrance(index = 2, triggerKey = "qr_error")
            )
          }

          !isInternetAvailable && qrBitmap == null -> {
            AppErrorCard(
              error = AppError(
                title = "No Internet Connection",
                message = "Connect to the internet to load your order verification QR code.",
                category = ErrorCategory.NETWORK,
                actionLabel = "Try Again",
                canRetry = true
              ),
              onPrimaryAction = { retryTrigger++ },
              secondaryActionLabel = "Go Back",
              onSecondaryAction = onBack,
              showSupportOption = true,
              cardTestTag = "order_qr_error_card",
              primaryActionTestTag = "order_qr_retry_button",
              modifier = Modifier.staggeredEntrance(index = 2, triggerKey = "qr_offline")
            )
          }

          qrBitmap != null -> {
            Surface(
              shape = RoundedCornerShape(26.dp),
              color = SurfacePure,
              shadowElevation = 4.dp,
              border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(index = 2, triggerKey = tokenDoc?.token ?: "qr_ready")
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
              ) {
                // Large crisp white quiet-zone container for reliable camera scanning
                Surface(
                  shape = RoundedCornerShape(20.dp),
                  color = Color.White,
                  border = BorderStroke(1.5.dp, BorderMuted.copy(alpha = 0.45f)),
                  modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .widthIn(max = 260.dp)
                    .aspectRatio(1f)
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .fillMaxSize()
                      .padding(12.dp)
                  ) {
                    Image(
                      bitmap = qrBitmap,
                      contentDescription = "Order verification QR code for ${order.orderNumber}",
                      contentScale = ContentScale.Fit,
                      modifier = Modifier
                        .fillMaxSize()
                        .testTag("order_qr_image")
                    )
                  }
                }

                HorizontalDivider(color = BorderMuted.copy(alpha = 0.5f))

                Text(
                  text = "Show this QR code to the staff for verification.",
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Medium,
                  color = TextOnSurface,
                  textAlign = TextAlign.Center,
                  lineHeight = 20.sp,
                  modifier = Modifier.testTag("order_qr_instruction")
                )
              }
            }
          }

          else -> {
            // Order is Cooking, waiting briefly for admin-issued opaque token sync
            Surface(
              shape = RoundedCornerShape(24.dp),
              color = SurfacePure,
              border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(index = 2, triggerKey = "qr_pending")
                .testTag("order_qr_pending_card")
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Surface(
                  shape = CircleShape,
                  color = BrandBlue.copy(alpha = 0.1f),
                  modifier = Modifier.size(60.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Default.QrCode2,
                      contentDescription = "Verification code pending",
                      tint = BrandBlue,
                      modifier = Modifier.size(30.dp)
                    )
                  }
                }

                Text(
                  text = "Verification Code Pending",
                  fontSize = 17.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextOnSurface,
                  textAlign = TextAlign.Center
                )
                Text(
                  text = "Your order verification QR code is being prepared. Tap Refresh in a moment.",
                  fontSize = 13.5.sp,
                  color = TextSubdued,
                  textAlign = TextAlign.Center,
                  lineHeight = 19.sp
                )
                Button(
                  onClick = { retryTrigger++ },
                  shape = RoundedCornerShape(9999.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                  contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("order_qr_refresh_button")
                ) {
                  Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = SurfacePure,
                    modifier = Modifier.size(18.dp)
                  )
                  Text(
                    text = "  Refresh",
                    fontSize = 14.sp,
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
  }
}
