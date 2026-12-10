package com.example.ui.admin

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.firebase.AppError
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.QrVerificationOutcome
import com.example.data.firebase.QrVerificationRepository
import com.example.data.firebase.VerifiedOrderResult
import com.example.ui.components.AppErrorCard
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils
import com.example.util.NetworkConnectivityObserver
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

sealed interface AdminScannerUiState {
  data object CheckingPermission : AdminScannerUiState
  data object PermissionDenied : AdminScannerUiState
  data object Scanning : AdminScannerUiState
  data object Verifying : AdminScannerUiState
  data class Verified(val result: VerifiedOrderResult) : AdminScannerUiState
  data class VerificationError(val error: AppError) : AdminScannerUiState
}

@Composable
fun AdminQrScannerScreen(
  onBack: () -> Unit,
  initialUiState: AdminScannerUiState? = null,
  verifyTokenAction: (suspend (String) -> QrVerificationOutcome)? = null,
  skipCameraPreviewForTest: Boolean = false,
  onPlayVerifiedSound: (() -> Unit)? = null,
  onPlayAlreadyUsedSound: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val isInternetAvailable by NetworkConnectivityObserver.rememberIsInternetAvailable()

  var uiState by remember {
    mutableStateOf(
      initialUiState ?: if (
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
      ) {
        AdminScannerUiState.Scanning
      } else {
        AdminScannerUiState.CheckingPermission
      }
    )
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    uiState = if (granted) {
      AdminScannerUiState.Scanning
    } else {
      AdminScannerUiState.PermissionDenied
    }
  }

  LaunchedEffect(Unit) {
    if (uiState is AdminScannerUiState.CheckingPermission) {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  fun handleScannedRawToken(rawToken: String) {
    if (uiState !is AdminScannerUiState.Scanning) return
    if (!NetworkConnectivityObserver.isNetworkAvailable(context)) {
      uiState = AdminScannerUiState.VerificationError(
        AppError(
          title = "No Internet Connection",
          message = "Connect to the internet to verify and confirm this order QR code.",
          category = ErrorCategory.NETWORK,
          actionLabel = "Scan Again",
          canRetry = true
        )
      )
      return
    }
    uiState = AdminScannerUiState.Verifying
    coroutineScope.launch {
      val outcome = try {
        verifyTokenAction?.invoke(rawToken)
          ?: QrVerificationRepository(context).verifyOrderQrTokenAsAdmin(rawToken)
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: Exception) {
        QrVerificationOutcome.Failed(
          com.example.data.firebase.AppErrorMapper.fromThrowable(
            e,
            com.example.data.firebase.ErrorContext.QR_SCANNER
          )
        )
      }
      uiState = when (outcome) {
        is QrVerificationOutcome.Verified -> AdminScannerUiState.Verified(outcome.result)
        is QrVerificationOutcome.Failed -> AdminScannerUiState.VerificationError(outcome.error)
      }
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .statusBarsPadding()
      .navigationBarsPadding()
      .testTag("admin_qr_scanner_screen_root")
  ) {
    // Top Branded Bar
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
              .testTag("admin_qr_scanner_back_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = TextOnSurface,
              modifier = Modifier.size(20.dp)
            )
          }
        }

        Column {
          Text(
            text = when (val state = uiState) {
              is AdminScannerUiState.Verified ->
                if (state.result.isRepeatedScan) "QR Code Used" else "Order Verification"
              else -> "Scan Order QR"
            },
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = "PETER CHAPATI ADMIN",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = BrandBlue,
            letterSpacing = 0.8.sp
          )
        }
      }

      val verifiedState = uiState as? AdminScannerUiState.Verified
      if (verifiedState != null && verifiedState.result.scanCount > 0) {
        ScanCountNumberBadge(
          scanCount = verifiedState.result.scanCount,
          isWarning = verifiedState.result.isRepeatedScan,
          testTag = "verified_scan_count_badge"
        )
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
              contentScale = androidx.compose.ui.layout.ContentScale.Fit,
              modifier = Modifier.fillMaxSize()
            )
          }
        }
      }
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .padding(horizontal = 20.dp, vertical = 8.dp),
      contentAlignment = Alignment.Center
    ) {
      when (val state = uiState) {
        AdminScannerUiState.CheckingPermission -> {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(24.dp)
          ) {
            CircularProgressIndicator(
              color = BrandBlue,
              strokeWidth = 3.dp,
              modifier = Modifier
                .size(36.dp)
                .semantics { contentDescription = "Preparing QR scanner" }
                .testTag("qr_scanner_permission_loader")
            )
          }
        }

        AdminScannerUiState.PermissionDenied -> {
          AppErrorCard(
            error = AppError(
              title = "Camera Permission Required",
              message = "Please allow camera access to scan customer order QR codes.",
              category = ErrorCategory.CAMERA,
              actionLabel = "Allow Camera",
              canRetry = true
            ),
            onPrimaryAction = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
            secondaryActionLabel = "Go Back",
            onSecondaryAction = onBack,
            cardTestTag = "scanner_permission_error_card",
            primaryActionTestTag = "scanner_grant_camera_button",
            modifier = Modifier.widthIn(max = 520.dp)
          )
        }

        AdminScannerUiState.Scanning -> {
          Column(
            modifier = Modifier
              .widthIn(max = 540.dp)
              .fillMaxSize()
              .staggeredEntrance(index = 1, triggerKey = "scanner_live"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
          ) {
            if (!isInternetAvailable) {
              AppInlineErrorBanner(
                title = "No Internet Connection",
                message = "Connect to the internet to verify and confirm customer QR codes.",
                isNetworkError = true,
                testTag = "scanner_offline_banner"
              )
            }
            Surface(
              shape = RoundedCornerShape(24.dp),
              color = Color.Black,
              border = BorderStroke(2.dp, BrandBlue),
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .testTag("camera_qr_preview_container")
            ) {
              Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
              ) {
                if (!skipCameraPreviewForTest) {
                  CameraQrAnalyzerPreview(
                    onQrDetected = { raw -> handleScannedRawToken(raw) },
                    onCameraFailure = { err ->
                      uiState = AdminScannerUiState.VerificationError(err)
                    }
                  )
                }

                // Clean scanner target frame
                Box(
                  modifier = Modifier
                    .size(220.dp)
                    .border(
                      width = 2.5.dp,
                      color = Color.White.copy(alpha = 0.9f),
                      shape = RoundedCornerShape(20.dp)
                    )
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = SurfacePure,
              border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.QrCodeScanner,
                  contentDescription = null,
                  tint = BrandBlue,
                  modifier = Modifier.size(24.dp)
                )
                Text(
                  text = "Center the customer's Order QR code inside the frame to verify.",
                  fontSize = 13.sp,
                  color = TextOnSurface,
                  lineHeight = 18.sp
                )
              }
            }
          }
        }

        AdminScannerUiState.Verifying -> {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(24.dp)
          ) {
            CircularProgressIndicator(
              color = BrandBlue,
              strokeWidth = 3.5.dp,
              modifier = Modifier
                .size(44.dp)
                .semantics { contentDescription = "Verifying customer order" }
                .testTag("qr_scanner_verifying_loader")
            )
          }
        }

        is AdminScannerUiState.Verified -> {
          val resetToScanner = {
            uiState = if (
              skipCameraPreviewForTest ||
              ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            ) {
              AdminScannerUiState.Scanning
            } else {
              AdminScannerUiState.CheckingPermission
            }
          }
          if (state.result.isRepeatedScan) {
            AdminQrAlreadyUsedView(
              result = state.result,
              showTopRightScanBadge = false,
              onAlreadyUsedSound = {
                if (onPlayAlreadyUsedSound != null) {
                  onPlayAlreadyUsedSound()
                } else {
                  com.example.util.SoundFeedbackHelper.playQrAlreadyUsedWarning(context)
                }
              },
              onScanAnother = resetToScanner,
              onBackToOrders = onBack,
              modifier = Modifier.widthIn(max = 520.dp)
            )
          } else {
            AdminQrVerifiedView(
              result = state.result,
              showTopRightScanBadge = false,
              onVerifiedSound = {
                if (onPlayVerifiedSound != null) {
                  onPlayVerifiedSound()
                } else {
                  com.example.util.SoundFeedbackHelper.playVerifiedBell(context)
                }
              },
              onScanAnother = resetToScanner,
              onBackToOrders = onBack,
              modifier = Modifier.widthIn(max = 520.dp)
            )
          }
        }

        is AdminScannerUiState.VerificationError -> {
          AppErrorCard(
            error = state.error,
            onPrimaryAction = if (state.error.canRetry) {
              {
                uiState = if (
                  skipCameraPreviewForTest ||
                  ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                ) {
                  AdminScannerUiState.Scanning
                } else {
                  AdminScannerUiState.CheckingPermission
                }
              }
            } else {
              onBack
            },
            secondaryActionLabel = if (state.error.canRetry) "Go Back" else null,
            onSecondaryAction = if (state.error.canRetry) onBack else null,
            showSupportOption = true,
            cardTestTag = "scanner_verification_error_card",
            primaryActionTestTag = "scanner_error_retry_button",
            modifier = Modifier.widthIn(max = 520.dp)
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraQrAnalyzerPreview(
  onQrDetected: (String) -> Unit,
  onCameraFailure: (AppError) -> Unit
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val hasTriggeredScan = remember { AtomicBoolean(false) }

  val previewView = remember(context) {
    PreviewView(context).apply {
      implementationMode = PreviewView.ImplementationMode.COMPATIBLE
    }
  }
  val scanner = remember {
    BarcodeScanning.getClient(
      BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .build()
    )
  }
  val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
  var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

  DisposableEffect(lifecycleOwner) {
    var isDisposed = false
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
    val mainExecutor = ContextCompat.getMainExecutor(context)

    cameraProviderFuture.addListener(
      {
        try {
          val cameraProvider = cameraProviderFuture.get()
          if (isDisposed || analysisExecutor.isShutdown) {
            cameraProvider.unbindAll()
            return@addListener
          }
          boundProvider = cameraProvider

          val preview = Preview.Builder().build().apply {
            surfaceProvider = previewView.surfaceProvider
          }

          val imageAnalysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()

          imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
            val mediaImage = imageProxy.image
            if (mediaImage == null || isDisposed || hasTriggeredScan.get()) {
              imageProxy.close()
              return@setAnalyzer
            }

            val inputImage = InputImage.fromMediaImage(
              mediaImage,
              imageProxy.imageInfo.rotationDegrees
            )

            scanner.process(inputImage)
              .addOnSuccessListener { barcodes ->
                val rawValue = barcodes.firstNotNullOfOrNull { it.rawValue?.trim() }
                  ?.takeIf { it.isNotBlank() }
                if (rawValue != null && !isDisposed && hasTriggeredScan.compareAndSet(false, true)) {
                  onQrDetected(rawValue)
                }
              }
              .addOnCompleteListener {
                imageProxy.close()
              }
          }

          cameraProvider.unbindAll()
          cameraProvider.bindToLifecycle(
            lifecycleOwner,
            CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            imageAnalysis
          )
        } catch (_: Exception) {
          if (!isDisposed) {
            onCameraFailure(
              AppError(
                title = "Camera Unavailable",
                message = "We couldn't start the camera right now. Please check camera access and try again.",
                category = ErrorCategory.CAMERA,
                actionLabel = "Try Again",
                canRetry = true
              )
            )
          }
        }
      },
      mainExecutor
    )

    onDispose {
      isDisposed = true
      try {
        boundProvider?.unbindAll()
      } catch (_: Exception) {
      }
      try {
        scanner.close()
      } catch (_: Exception) {
      }
      try {
        analysisExecutor.shutdownNow()
      } catch (_: Exception) {
      }
    }
  }

  AndroidView(
    factory = { previewView },
    modifier = Modifier.fillMaxSize()
  )
}

@Composable
private fun ScanCountNumberBadge(
  scanCount: Int,
  isWarning: Boolean = false,
  testTag: String,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = CircleShape,
    color = if (isWarning) Color(0xFFDC2626) else Color(0xFF10B981),
    shadowElevation = 3.dp,
    border = BorderStroke(1.5.dp, Color.White),
    modifier = modifier
      .defaultMinSize(minWidth = 38.dp, minHeight = 38.dp)
      .semantics { contentDescription = "Scanned $scanCount times" }
      .testTag(testTag)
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
}

@Composable
fun AdminQrVerifiedView(
  result: VerifiedOrderResult,
  onScanAnother: () -> Unit,
  onBackToOrders: () -> Unit,
  onVerifiedSound: () -> Unit = {},
  showTopRightScanBadge: Boolean = true,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
  val checkProgress = remember(result.orderId, result.scanCount) {
    Animatable(if (reduceMotion) 1f else 0f)
  }
  val badgeScale = remember(result.orderId, result.scanCount) {
    Animatable(if (reduceMotion) 1f else 0.72f)
  }

  LaunchedEffect(result.orderId, result.scanCount) {
    onVerifiedSound()
  }

  LaunchedEffect(result.orderId, result.scanCount, reduceMotion) {
    if (reduceMotion) {
      badgeScale.snapTo(1f)
      checkProgress.snapTo(1f)
    } else {
      badgeScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMediumLow
        )
      )
    }
  }

  LaunchedEffect(result.orderId, result.scanCount, reduceMotion) {
    if (!reduceMotion) {
      checkProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(
          durationMillis = 460,
          delayMillis = 90,
          easing = FastOutSlowInEasing
        )
      )
    }
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_qr_verified_screen")
  ) {
    if (showTopRightScanBadge && result.scanCount > 0) {
      ScanCountNumberBadge(
        scanCount = result.scanCount,
        testTag = "verified_scan_count_badge",
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 2.dp)
      )
    }

    val verifiedScrollState = rememberScrollState()
    ScrollRevealContainer(scrollState = verifiedScrollState) { viewportModifier ->
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .then(viewportModifier)
          .verticalScroll(verifiedScrollState),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
      ) {
      Spacer(modifier = Modifier.height(6.dp))

      // Smooth Animated Green Verification Tick
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(104.dp)
          .graphicsLayer {
            scaleX = badgeScale.value
            scaleY = badgeScale.value
          }
          .clip(CircleShape)
          .background(Color(0xFF10B981).copy(alpha = 0.14f))
          .testTag("verified_tick_animation")
      ) {
        Canvas(modifier = Modifier.size(72.dp)) {
          val radius = size.minDimension / 2f
          drawCircle(
            color = Color(0xFF10B981),
            radius = radius
          )

          val fullCheckPath = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.67f)
            lineTo(size.width * 0.74f, size.height * 0.35f)
          }
          val pathMeasure = PathMeasure().apply { setPath(fullCheckPath, false) }
          val animatedPath = Path()
          pathMeasure.getSegment(
            startDistance = 0f,
            stopDistance = pathMeasure.length * checkProgress.value.coerceIn(0.05f, 1f),
            destination = animatedPath,
            startWithMoveTo = true
          )
          drawPath(
            path = animatedPath,
            color = Color.White,
            style = Stroke(
              width = 7.dp.toPx(),
              cap = StrokeCap.Round,
              join = StrokeJoin.Round,
              pathEffect = PathEffect.cornerPathEffect(4.dp.toPx())
            )
          )
        }
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.staggeredEntrance(index = 0, triggerKey = result.orderId)
      ) {
        Text(
          text = "Verified Customer",
          fontSize = 24.sp,
          fontWeight = FontWeight.ExtraBold,
          color = TextOnSurface,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("verified_customer_heading")
        )
        Text(
          text = "Order successfully verified.",
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
          color = Color(0xFF047857),
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("verified_customer_subtitle")
        )
      }

      // Summary Card: Order Number, Full Name, Order Date & Time, and Amount
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfacePure,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.65f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1, triggerKey = result.orderId)
          .testTag("verified_customer_details_card")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Order Number",
              fontSize = 13.sp,
              color = TextSubdued
            )
            Text(
              text = result.orderNumber,
              fontSize = 17.sp,
              fontWeight = FontWeight.ExtraBold,
              color = TextOnSurface,
              modifier = Modifier.testTag("verified_order_number")
            )
          }

          HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Full Name",
              fontSize = 13.sp,
              color = TextSubdued
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = result.customerFullName.ifBlank { "Customer" },
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface,
              textAlign = TextAlign.End,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("verified_customer_full_name")
            )
          }

          HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Order Date & Time",
              fontSize = 13.sp,
              color = TextSubdued
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = result.dateOrderedFormatted.ifBlank { "Recently ordered" },
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface,
              textAlign = TextAlign.End,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("verified_order_date_time")
            )
          }

          HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Amount",
              fontSize = 13.sp,
              color = TextSubdued
            )
            Text(
              text = FormatUtils.formatTzs(result.amountTzs),
              fontSize = 18.sp,
              fontWeight = FontWeight.ExtraBold,
              color = BrandBlue,
              modifier = Modifier.testTag("verified_order_amount")
            )
          }
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 2, triggerKey = result.orderId),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Button(
          onClick = onScanAnother,
          shape = RoundedCornerShape(9999.dp),
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("scan_another_qr_button")
        ) {
          Icon(
            imageVector = Icons.Default.QrCodeScanner,
            contentDescription = null,
            tint = SurfacePure,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Scan Another Order",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = SurfacePure
          )
        }

        OutlinedButton(
          onClick = onBackToOrders,
          shape = RoundedCornerShape(9999.dp),
          border = BorderStroke(1.dp, BorderMuted),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("verified_back_to_orders_button")
        ) {
          Text(
            text = "Back to Orders",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface
          )
        }
      }
    }
    }
  }
}

@Composable
fun AdminQrAlreadyUsedView(
  result: VerifiedOrderResult,
  onScanAnother: () -> Unit,
  onBackToOrders: () -> Unit,
  onAlreadyUsedSound: () -> Unit = {},
  showTopRightScanBadge: Boolean = true,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
  val badgeScale = remember(result.orderId, result.scanCount) {
    Animatable(if (reduceMotion) 1f else 0.72f)
  }

  LaunchedEffect(result.orderId, result.scanCount) {
    onAlreadyUsedSound()
  }

  LaunchedEffect(result.orderId, result.scanCount, reduceMotion) {
    if (reduceMotion) {
      badgeScale.snapTo(1f)
    } else {
      badgeScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMediumLow
        )
      )
    }
  }

  val warningRed = Color(0xFFDC2626)
  val usedWhenText = result.usedAtFormatted.ifBlank { "Previously scanned" }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .testTag("admin_qr_already_used_screen")
  ) {
    if (showTopRightScanBadge && result.scanCount > 0) {
      ScanCountNumberBadge(
        scanCount = result.scanCount,
        isWarning = true,
        testTag = "verified_scan_count_badge",
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = 2.dp)
      )
    }

    val usedScrollState = rememberScrollState()
    ScrollRevealContainer(scrollState = usedScrollState) { viewportModifier ->
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .then(viewportModifier)
          .verticalScroll(usedScrollState),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
      ) {
      Spacer(modifier = Modifier.height(6.dp))

      // Crimson Block Sign Badge (replaces Verified Checkmark on duplicate scans)
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(104.dp)
          .graphicsLayer {
            scaleX = badgeScale.value
            scaleY = badgeScale.value
          }
          .clip(CircleShape)
          .background(warningRed.copy(alpha = 0.14f))
          .testTag("qr_used_block_icon")
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(warningRed)
        ) {
          Icon(
            imageVector = Icons.Default.Block,
            contentDescription = "QR code blocked because it was already used",
            tint = Color.White,
            modifier = Modifier.size(44.dp)
          )
        }
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.staggeredEntrance(index = 0, triggerKey = "${result.orderId}_used_${result.scanCount}")
      ) {
        Text(
          text = "QR Used",
          fontSize = 24.sp,
          fontWeight = FontWeight.ExtraBold,
          color = warningRed,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("qr_used_heading")
        )
        Text(
          text = "This QR code has already been scanned.",
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
          color = Color(0xFF991B1B),
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("qr_used_subtitle")
        )
      }

      // Timestamp banner directly below heading showing when QR was used
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFFFEF2F2),
        border = BorderStroke(1.dp, warningRed.copy(alpha = 0.35f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1, triggerKey = "${result.orderId}_used_${result.scanCount}")
          .testTag("qr_used_timestamp_card")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = warningRed.copy(alpha = 0.12f),
            modifier = Modifier.size(40.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = null,
                tint = warningRed,
                modifier = Modifier.size(20.dp)
              )
            }
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "First Scanned / Used On",
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              color = Color(0xFF991B1B)
            )
            Text(
              text = usedWhenText,
              fontSize = 15.sp,
              fontWeight = FontWeight.ExtraBold,
              color = Color(0xFF7F1D1D),
              modifier = Modifier.testTag("qr_used_timestamp_text")
            )
          }
        }
      }

      // Summary Reference Card
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfacePure,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.65f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 2, triggerKey = "${result.orderId}_used_${result.scanCount}")
          .testTag("qr_used_order_details_card")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Order Number",
              fontSize = 13.sp,
              color = TextSubdued
            )
            Text(
              text = result.orderNumber,
              fontSize = 16.sp,
              fontWeight = FontWeight.ExtraBold,
              color = TextOnSurface,
              modifier = Modifier.testTag("qr_used_order_number")
            )
          }

          HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Full Name",
              fontSize = 13.sp,
              color = TextSubdued
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = result.customerFullName.ifBlank { "Customer" },
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface,
              textAlign = TextAlign.End,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }

          HorizontalDivider(color = BorderMuted.copy(alpha = 0.45f))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Order Date & Time",
              fontSize = 13.sp,
              color = TextSubdued
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = result.dateOrderedFormatted.ifBlank { "Recently ordered" },
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface,
              textAlign = TextAlign.End,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 3, triggerKey = "${result.orderId}_used_${result.scanCount}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Button(
          onClick = onScanAnother,
          shape = RoundedCornerShape(9999.dp),
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("scan_another_qr_button")
        ) {
          Icon(
            imageVector = Icons.Default.QrCodeScanner,
            contentDescription = null,
            tint = SurfacePure,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "Scan Another Order",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = SurfacePure
          )
        }

        OutlinedButton(
          onClick = onBackToOrders,
          shape = RoundedCornerShape(9999.dp),
          border = BorderStroke(1.dp, BorderMuted),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("verified_back_to_orders_button")
        ) {
          Text(
            text = "Back to Orders",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface
          )
        }
      }
    }
    }
  }
}
