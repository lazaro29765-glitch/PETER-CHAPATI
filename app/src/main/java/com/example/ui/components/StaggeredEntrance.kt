package com.example.ui.components

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.min

private val SmoothStaggerEaseOut = CubicBezierEasing(0.22f, 0.68f, 0.34f, 1f)
private val SmoothScrollExitEase = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)

internal class ScrollRevealChildRef(
  val targetRevealed: MutableState<Boolean> = mutableStateOf(false),
  var coords: LayoutCoordinates? = null,
  var hasEvaluatedOnce: Boolean = false,
  var snapImmediateOnFirstReveal: Boolean = false
)

/**
 * Coordinates bidirectional scroll-triggered reveal & exit animations across an enclosing
 * scrollable viewport (`ScrollState` or `LazyListState`) without triggering layout passes
 * or recomposition on scroll frames.
 */
@Stable
class ScrollRevealViewportController(
  private val initialEnterThresholdPx: Float,
  private val scrollEnterThresholdPx: Float,
  private val maxExitThresholdPx: Float
) {
  internal var viewportCoords: LayoutCoordinates? = null
    private set
  internal var scrollDirection: Int = 0 // +1 = scrolling down (revealing), -1 = scrolling up (hiding bottom)
    private set
  internal var hasUserScrolled: Boolean = false
    private set

  private val children = linkedSetOf<ScrollRevealChildRef>()
  private var batchStartMs: Long = 0L
  private var batchCount: Int = 0
  private var lastScrollPosition: Int? = null
  private var lastLazyIndex: Int? = null
  private var lastLazyOffset: Int? = null

  fun onViewportPositioned(coords: LayoutCoordinates) {
    if (!coords.isAttached) return
    viewportCoords = coords
    evaluateAllChildren()
  }

  fun syncScrollPosition(currentPosition: Int) {
    val prev = lastScrollPosition
    if (prev == null) {
      lastScrollPosition = currentPosition
      return
    }
    val delta = currentPosition - prev
    if (delta != 0) {
      lastScrollPosition = currentPosition
      updateScrollDelta(delta)
    }
  }

  fun syncLazyScrollPosition(index: Int, offset: Int) {
    val prevIdx = lastLazyIndex
    val prevOff = lastLazyOffset
    if (prevIdx == null || prevOff == null) {
      lastLazyIndex = index
      lastLazyOffset = offset
      return
    }
    val delta = when {
      index > prevIdx -> 1
      index < prevIdx -> -1
      else -> offset - prevOff
    }
    if (delta != 0) {
      lastLazyIndex = index
      lastLazyOffset = offset
      updateScrollDelta(delta)
    }
  }

  fun updateScrollDelta(delta: Int) {
    if (delta == 0) return
    hasUserScrolled = true
    val newDirection = if (delta > 0) 1 else -1
    if (newDirection != scrollDirection) {
      scrollDirection = newDirection
      batchStartMs = 0L
      batchCount = 0
    }
    evaluateAllChildren()
  }

  internal fun registerChild(ref: ScrollRevealChildRef) {
    children.add(ref)
    evaluateChild(ref)
  }

  internal fun unregisterChild(ref: ScrollRevealChildRef) {
    children.remove(ref)
  }

  internal fun onChildPositioned(ref: ScrollRevealChildRef, coords: LayoutCoordinates) {
    ref.coords = coords
    evaluateChild(ref)
  }

  internal fun claimScrollStaggerDelayMs(
    stepMs: Long = 120L,
    maxDelayMs: Long = 720L
  ): Int {
    val now = SystemClock.uptimeMillis()
    if (now - batchStartMs > 150L) {
      batchStartMs = now
      batchCount = 0
    }
    val delay = (batchCount * stepMs).coerceAtMost(maxDelayMs).toInt()
    batchCount++
    return delay
  }

  internal fun evaluateAllChildren() {
    if (children.isEmpty()) return
    val snapshot = children.toList()
    for (ref in snapshot) {
      evaluateChild(ref)
    }
  }

  internal fun resetForReplay() {
    hasUserScrolled = false
    scrollDirection = 0
    batchStartMs = 0L
    batchCount = 0
    lastScrollPosition = null
    lastLazyIndex = null
    lastLazyOffset = null
    val snapshot = children.toList()
    for (ref in snapshot) {
      ref.hasEvaluatedOnce = false
      ref.snapImmediateOnFirstReveal = false
      ref.targetRevealed.value = false
    }
    evaluateAllChildren()
  }

  internal fun childRevealedStates(): List<Boolean> = children.map { it.targetRevealed.value }

  private fun evaluateChild(ref: ScrollRevealChildRef) {
    val vp = viewportCoords ?: return
    val child = ref.coords ?: return
    if (!vp.isAttached || !child.isAttached) return

    val vpHeight = vp.size.height.toFloat()
    if (vpHeight <= 0f) return

    val box = try {
      vp.localBoundingBoxOf(child, clipBounds = false)
    } catch (_: Throwable) {
      return
    }

    val elemTop = box.top
    val elemBottom = box.bottom
    val elemHeight = (elemBottom - elemTop).coerceAtLeast(0f)

    val effectiveInitialInset = if (elemHeight > 0f) {
      min(initialEnterThresholdPx, min(elemHeight * 0.16f, vpHeight * 0.16f))
    } else {
      0f
    }
    val effectiveScrollEnterInset = if (elemHeight > 0f) {
      min(scrollEnterThresholdPx, min(elemHeight * 0.28f, vpHeight * 0.22f))
    } else {
      0f
    }
    val effectiveExitInset = if (elemHeight > 0f) {
      min(maxExitThresholdPx, min(elemHeight * 0.18f, vpHeight * 0.14f))
        .coerceAtMost((effectiveScrollEnterInset * 0.72f).coerceAtLeast(1f))
    } else {
      0f
    }

    if (!ref.hasEvaluatedOnce) {
      ref.hasEvaluatedOnce = true
      val threshold = if (hasUserScrolled) effectiveScrollEnterInset else effectiveInitialInset
      val isInitiallyVisibleOrAbove = elemTop <= vpHeight - threshold
      val reEnteringFromTopWhileScrollingUp =
        scrollDirection < 0 && elemTop < vpHeight * 0.45f && elemBottom > 0f
      if (reEnteringFromTopWhileScrollingUp) {
        ref.snapImmediateOnFirstReveal = true
        ref.targetRevealed.value = true
      } else {
        ref.targetRevealed.value = isInitiallyVisibleOrAbove
      }
      return
    }

    val currentRevealed = ref.targetRevealed.value

    // Completely below the visible bottom edge -> reset so scrolling down reveals it again
    if (elemTop >= vpHeight - 1f) {
      if (currentRevealed) {
        ref.targetRevealed.value = false
      }
      return
    }

    val nextRevealed = when {
      scrollDirection < 0 && currentRevealed && elemTop >= vpHeight - effectiveExitInset -> false
      scrollDirection < 0 && !currentRevealed -> false
      elemTop <= vpHeight - effectiveScrollEnterInset -> true
      else -> currentRevealed
    }

    if (nextRevealed != currentRevealed) {
      ref.targetRevealed.value = nextRevealed
    }
  }
}

val LocalScrollRevealController = compositionLocalOf<ScrollRevealViewportController?> { null }
val LocalStaggerReplayEpoch = compositionLocalOf { 0 }

@Composable
fun rememberScrollRevealController(scrollState: ScrollState): ScrollRevealViewportController {
  val density = LocalDensity.current
  val initialEnterPx = with(density) { 36.dp.toPx() }
  val scrollEnterPx = with(density) { 84.dp.toPx() }
  val exitPx = with(density) { 48.dp.toPx() }
  val controller = remember(initialEnterPx, scrollEnterPx, exitPx) {
    ScrollRevealViewportController(
      initialEnterThresholdPx = initialEnterPx,
      scrollEnterThresholdPx = scrollEnterPx,
      maxExitThresholdPx = exitPx
    )
  }

  LaunchedEffect(controller, scrollState) {
    snapshotFlow { scrollState.value }.collect { current ->
      controller.syncScrollPosition(current)
    }
  }

  return controller
}

@Composable
fun rememberScrollRevealController(listState: LazyListState): ScrollRevealViewportController {
  val density = LocalDensity.current
  val initialEnterPx = with(density) { 36.dp.toPx() }
  val scrollEnterPx = with(density) { 84.dp.toPx() }
  val exitPx = with(density) { 48.dp.toPx() }
  val controller = remember(initialEnterPx, scrollEnterPx, exitPx) {
    ScrollRevealViewportController(
      initialEnterThresholdPx = initialEnterPx,
      scrollEnterThresholdPx = scrollEnterPx,
      maxExitThresholdPx = exitPx
    )
  }

  LaunchedEffect(controller, listState) {
    snapshotFlow {
      listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
    }.collect { (idx, offset) ->
      controller.syncLazyScrollPosition(idx, offset)
    }
  }

  return controller
}

/**
 * Provides a bidirectional scroll-reveal viewport context without introducing any visual wrapper
 * or altering layout, spacing, or styling. Attach the supplied `viewportModifier` directly to the
 * scrollable container (`Column` with `verticalScroll` or `LazyColumn`).
 */
@Composable
fun ScrollRevealContainer(
  scrollState: ScrollState,
  content: @Composable (viewportModifier: Modifier) -> Unit
) {
  val controller = rememberScrollRevealController(scrollState)
  val replayEpoch = LocalStaggerReplayEpoch.current
  var lastHandledEpoch by remember(controller) { mutableIntStateOf(replayEpoch) }
  LaunchedEffect(controller, replayEpoch) {
    if (replayEpoch != lastHandledEpoch) {
      lastHandledEpoch = replayEpoch
      controller.resetForReplay()
    }
  }
  val viewportModifier = remember(controller, scrollState) {
    Modifier.onGloballyPositioned { coords ->
      controller.syncScrollPosition(scrollState.value)
      controller.onViewportPositioned(coords)
    }
  }
  CompositionLocalProvider(LocalScrollRevealController provides controller) {
    content(viewportModifier)
  }
}

/**
 * LazyList overload of [ScrollRevealContainer].
 */
@Composable
fun ScrollRevealContainer(
  listState: LazyListState,
  content: @Composable (viewportModifier: Modifier) -> Unit
) {
  val controller = rememberScrollRevealController(listState)
  val replayEpoch = LocalStaggerReplayEpoch.current
  var lastHandledEpoch by remember(controller) { mutableIntStateOf(replayEpoch) }
  LaunchedEffect(controller, replayEpoch) {
    if (replayEpoch != lastHandledEpoch) {
      lastHandledEpoch = replayEpoch
      controller.resetForReplay()
    }
  }
  val viewportModifier = remember(controller, listState) {
    Modifier.onGloballyPositioned { coords ->
      controller.syncLazyScrollPosition(
        listState.firstVisibleItemIndex,
        listState.firstVisibleItemScrollOffset
      )
      controller.onViewportPositioned(coords)
    }
  }
  CompositionLocalProvider(LocalScrollRevealController provides controller) {
    content(viewportModifier)
  }
}

/**
 * Checks Android's system reduced-motion setting (`ANIMATOR_DURATION_SCALE == 0f`).
 */
internal fun isReducedMotionEnabled(context: Context): Boolean {
  return try {
    Settings.Global.getFloat(
      context.contentResolver,
      Settings.Global.ANIMATOR_DURATION_SCALE,
      1f
    ) == 0f
  } catch (_: Throwable) {
    false
  }
}

@Composable
fun rememberReducedMotionEnabled(): Boolean {
  if (LocalInspectionMode.current) return true
  val context = LocalContext.current
  return remember(context) { isReducedMotionEnabled(context) }
}

/**
 * Applies a lightweight, GPU-backed bidirectional scroll-reveal and staggered entrance animation
 * (subtle fade-in + upward translation when entering/scrolling down, smooth fade-out + downward
 * motion when scrolling back up out of view) without altering layout measurements, spacing, or
 * visual styling.
 *
 * Fail-safe guarantees:
 * - Always snaps to full visibility (`alpha = 1f`, `translationY = 0f`) in a `finally` block when
 *   intended to be revealed so visible content never remains stuck faded out if interrupted.
 * - Immediately renders at final resting state when the user has enabled system reduced motion
 *   (`ANIMATOR_DURATION_SCALE == 0f`) or in Compose Preview inspection mode.
 * - Works seamlessly both inside [ScrollRevealContainer] viewports and on non-scrollable views.
 */
fun Modifier.staggeredEntrance(
  index: Int,
  stepDelayMs: Long = 140L,
  durationMs: Int = 340,
  offsetY: Dp = 26.dp,
  maxStaggerIndex: Int = 12,
  triggerKey: Any? = Unit
): Modifier = composed {
  val isInspection = LocalInspectionMode.current
  val context = LocalContext.current
  val reducedMotion = if (isInspection) true else remember(context) { isReducedMotionEnabled(context) }

  if (reducedMotion) {
    return@composed this
  }

  val scrollController = LocalScrollRevealController.current
  val replayEpoch = LocalStaggerReplayEpoch.current
  val effectiveTriggerKey = remember(triggerKey, replayEpoch) { triggerKey to replayEpoch }
  val offsetPx = with(LocalDensity.current) { offsetY.toPx() }
  val childRef = remember(triggerKey, scrollController) {
    ScrollRevealChildRef(
      targetRevealed = mutableStateOf(scrollController == null)
    )
  }
  val progress = remember(effectiveTriggerKey) { Animatable(0f) }

  if (scrollController != null) {
    DisposableEffect(scrollController, childRef) {
      scrollController.registerChild(childRef)
      onDispose {
        scrollController.unregisterChild(childRef)
      }
    }
  }

  LaunchedEffect(effectiveTriggerKey, scrollController) {
    try {
      snapshotFlow { childRef.targetRevealed.value }.collectLatest { revealed ->
        if (revealed) {
          if (childRef.snapImmediateOnFirstReveal) {
            childRef.snapImmediateOnFirstReveal = false
            progress.snapTo(1f)
          } else {
            val delayMs = if (scrollController != null && scrollController.hasUserScrolled) {
              scrollController.claimScrollStaggerDelayMs()
            } else {
              (index.coerceIn(0, maxStaggerIndex) * stepDelayMs).toInt()
            }
            progress.animateTo(
              targetValue = 1f,
              animationSpec = tween(
                durationMillis = durationMs,
                delayMillis = delayMs,
                easing = SmoothStaggerEaseOut
              )
            )
          }
        } else if (progress.value > 0f) {
          progress.animateTo(
            targetValue = 0f,
            animationSpec = tween(
              durationMillis = (durationMs * 0.72f).toInt().coerceAtLeast(180),
              delayMillis = 0,
              easing = SmoothScrollExitEase
            )
          )
        }
      }
    } finally {
      if (childRef.targetRevealed.value && progress.value < 1f) {
        progress.snapTo(1f)
      }
    }
  }

  val positionedModifier = if (scrollController != null) {
    this.onGloballyPositioned { coords ->
      scrollController.onChildPositioned(childRef, coords)
    }
  } else {
    this
  }

  positionedModifier.graphicsLayer {
    val p = progress.value.coerceIn(0f, 1f)
    alpha = p
    translationY = (1f - p) * offsetPx
  }
}
