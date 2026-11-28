package com.example.ui.components

import android.view.View
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

private val CartFlyBezierEasing = CubicBezierEasing(0.28f, 0.04f, 0.20f, 1.0f)
private const val CART_FLY_DURATION_MS = 560
private const val MAX_CONCURRENT_FLIGHTS = 12

@Immutable
data class FlyingCartProduct(
  val id: Long,
  @param:DrawableRes val imageRes: Int,
  val imageUrl: String?,
  val contentDescription: String,
  val startRectInOverlay: Rect,
  val startCornerRadius: Dp
)

@Stable
class CartFlyController {
  private var nextId = 1L

  internal var overlayRootCoords by mutableStateOf<LayoutCoordinates?>(null)
    private set
  internal var overlayRootView by mutableStateOf<View?>(null)
    private set

  var cartTargetRectInOverlay by mutableStateOf<Rect?>(null)
    private set

  var cartPulseTrigger by mutableIntStateOf(0)
    private set

  val activeFlights = mutableStateListOf<FlyingCartProduct>()

  fun updateOverlayRoot(coords: LayoutCoordinates, view: View) {
    overlayRootCoords = coords
    overlayRootView = view
  }

  fun updateCartTarget(coords: LayoutCoordinates, view: View) {
    val converted = toOverlayRect(coords, view) ?: return
    if (converted.width > 0f && converted.height > 0f) {
      cartTargetRectInOverlay = converted
    }
  }

  fun captureRectInOverlay(coords: LayoutCoordinates?, view: View?): Rect? {
    if (coords == null || view == null) return null
    return toOverlayRect(coords, view)
  }

  fun launchFly(
    @DrawableRes imageRes: Int,
    imageUrl: String?,
    contentDescription: String,
    startRectInOverlay: Rect?,
    startCornerRadius: Dp = 12.dp
  ) {
    if (startRectInOverlay == null ||
      startRectInOverlay.width <= 0f ||
      startRectInOverlay.height <= 0f
    ) {
      return
    }
    if (activeFlights.size >= MAX_CONCURRENT_FLIGHTS) {
      activeFlights.removeAt(0)
    }
    activeFlights.add(
      FlyingCartProduct(
        id = nextId++,
        imageRes = imageRes,
        imageUrl = imageUrl,
        contentDescription = contentDescription,
        startRectInOverlay = startRectInOverlay,
        startCornerRadius = startCornerRadius
      )
    )
  }

  internal fun onFlightArrived(flightId: Long) {
    cartPulseTrigger++
    activeFlights.removeAll { it.id == flightId }
  }

  private fun toOverlayRect(coords: LayoutCoordinates, sourceView: View): Rect? {
    if (!coords.isAttached) return null
    val rootCoords = overlayRootCoords
    val rootView = overlayRootView
    val sourceWindowBounds = coords.boundsInWindow()
    if (rootCoords == null || !rootCoords.isAttached || rootView == null) {
      return sourceWindowBounds
    }

    val rootWindowTopLeft = rootCoords.positionInWindow()
    if (sourceView.rootView === rootView.rootView) {
      return sourceWindowBounds.translate(-rootWindowTopLeft.x, -rootWindowTopLeft.y)
    }

    val sourceLoc = IntArray(2)
    val rootLoc = IntArray(2)
    sourceView.rootView.getLocationOnScreen(sourceLoc)
    rootView.rootView.getLocationOnScreen(rootLoc)

    val offsetX = (sourceLoc[0] - rootLoc[0]).toFloat() - rootWindowTopLeft.x
    val offsetY = (sourceLoc[1] - rootLoc[1]).toFloat() - rootWindowTopLeft.y
    return sourceWindowBounds.translate(offsetX, offsetY)
  }
}

val LocalCartFlyController = compositionLocalOf<CartFlyController?> { null }

@Composable
fun rememberCartFlyController(): CartFlyController = remember { CartFlyController() }

/**
 * Purely visual overlay layer rendering temporary flying product thumbnails from their exact
 * source coordinates along a curved quadratic Bézier trajectory into the shopping cart icon.
 * Does not intercept touch events or trigger any cart state updates.
 */
@Composable
fun CartFlyOverlayLayer(
  controller: CartFlyController,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .zIndex(99f)
  ) {
    controller.activeFlights.forEach { flight ->
      key(flight.id) {
        FlyingProductClone(
          flight = flight,
          targetRectProvider = { controller.cartTargetRectInOverlay },
          onFinished = { controller.onFlightArrived(flight.id) }
        )
      }
    }
  }
}

@Composable
private fun FlyingProductClone(
  flight: FlyingCartProduct,
  targetRectProvider: () -> Rect?,
  onFinished: () -> Unit
) {
  val density = LocalDensity.current
  val progress = remember(flight.id) { Animatable(0f) }

  LaunchedEffect(flight.id) {
    try {
      progress.animateTo(
        targetValue = 1f,
        animationSpec = tween(
          durationMillis = CART_FLY_DURATION_MS,
          easing = CartFlyBezierEasing
        )
      )
    } finally {
      onFinished()
    }
  }

  val startRect = flight.startRectInOverlay
  val startWidthDp = with(density) { startRect.width.toDp() }
  val startHeightDp = with(density) { startRect.height.toDp() }
  val startCornerPx = with(density) { flight.startCornerRadius.toPx() }
  val minTargetSizePx = with(density) { 20.dp.toPx() }
  val liftMinPx = with(density) { 44.dp.toPx() }
  val liftMaxPx = with(density) { 92.dp.toPx() }
  val smallHorizontalBowPx = with(density) { 44.dp.toPx() }
  val horizontalThresholdPx = with(density) { 28.dp.toPx() }
  val elevationMaxPx = with(density) { 10.dp.toPx() }
  val defaultFallbackBottomOffsetPx = with(density) { 56.dp.toPx() }
  val minStartDim = min(startRect.width, startRect.height).coerceAtLeast(1f)
  val targetScale = (minTargetSizePx / minStartDim).coerceIn(0.14f, 0.48f)

  Box(
    modifier = Modifier
      .size(width = startWidthDp, height = startHeightDp)
      .graphicsLayer {
        val t = progress.value.coerceIn(0f, 1f)
        val targetRect = targetRectProvider() ?: Rect(
          offset = Offset(
            x = startRect.center.x,
            y = startRect.bottom + defaultFallbackBottomOffsetPx
          ),
          size = androidx.compose.ui.geometry.Size(minTargetSizePx, minTargetSizePx)
        )

        val startCenter = startRect.center
        val endCenter = targetRect.center
        val dx = endCenter.x - startCenter.x
        val dy = endCenter.y - startCenter.y

        val midX = (startCenter.x + endCenter.x) * 0.5f
        val arcLiftY = (abs(dy) * 0.16f).coerceIn(liftMinPx, liftMaxPx)
        val controlY = min(startCenter.y, endCenter.y) - arcLiftY
        val horizontalBow = if (abs(dx) < horizontalThresholdPx) {
          -smallHorizontalBowPx
        } else {
          -dx * 0.22f
        }
        val controlX = midX + horizontalBow

        val oneMinusT = 1f - t
        val currentCenterX =
          (oneMinusT * oneMinusT * startCenter.x) +
            (2f * oneMinusT * t * controlX) +
            (t * t * endCenter.x)
        val currentCenterY =
          (oneMinusT * oneMinusT * startCenter.y) +
            (2f * oneMinusT * t * controlY) +
            (t * t * endCenter.y)

        val swellOffset = ((1f - t) * sin(t * PI).toFloat()) * 0.05f
        val currentScale = (lerp(1f, targetScale, t) + swellOffset).coerceAtLeast(0.08f)

        val fadeAlpha = if (t < 0.72f) {
          1f
        } else {
          (1f - ((t - 0.72f) / 0.28f)).coerceIn(0f, 1f)
        }

        val cornerPx = lerp(startCornerPx, minStartDim * 0.5f, t)

        translationX = currentCenterX - startRect.width * 0.5f
        translationY = currentCenterY - startRect.height * 0.5f
        scaleX = currentScale
        scaleY = currentScale
        alpha = fadeAlpha
        shadowElevation = elevationMaxPx * (1f - t * 0.75f)
        shape = RoundedCornerShape(cornerPx)
        clip = true
      }
      .testTag("flying_cart_product_${flight.id}")
  ) {
    MenuFoodImage(
      imageRes = flight.imageRes,
      imageUrl = flight.imageUrl,
      contentDescription = flight.contentDescription,
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize()
    )
  }
}
