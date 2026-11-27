package com.example.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val SmoothStaggerEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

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
 * Applies a lightweight, GPU-backed staggered entrance animation (smooth fade-in + subtle upward
 * translation) without altering layout measurements, spacing, or visual styling.
 *
 * Fail-safe guarantees:
 * - Always snaps to full visibility (`alpha = 1f`, `translationY = 0f`) in a `finally` block so
 *   content never remains invisible if animation coroutines are interrupted or cancelled.
 * - Immediately renders at final resting state when the user has enabled system reduced motion
 *   (`ANIMATOR_DURATION_SCALE == 0f`) or in Compose Preview inspection mode.
 */
fun Modifier.staggeredEntrance(
  index: Int,
  stepDelayMs: Long = 90L,
  durationMs: Int = 280,
  offsetY: Dp = 14.dp,
  maxStaggerIndex: Int = 5,
  triggerKey: Any? = Unit
): Modifier = composed {
  val isInspection = LocalInspectionMode.current
  val context = LocalContext.current
  val reducedMotion = if (isInspection) true else remember(context) { isReducedMotionEnabled(context) }

  if (reducedMotion) {
    return@composed this
  }

  val offsetPx = with(LocalDensity.current) { offsetY.toPx() }
  val progress = remember(triggerKey) { Animatable(0f) }

  LaunchedEffect(triggerKey) {
    try {
      val clampedDelay = index.coerceIn(0, maxStaggerIndex) * stepDelayMs
      if (clampedDelay > 0L) {
        delay(clampedDelay)
      }
      progress.animateTo(
        targetValue = 1f,
        animationSpec = tween(
          durationMillis = durationMs,
          easing = SmoothStaggerEaseOut
        )
      )
    } finally {
      if (progress.value < 1f) {
        progress.snapTo(1f)
      }
    }
  }

  this.graphicsLayer {
    val p = progress.value.coerceIn(0f, 1f)
    alpha = p
    translationY = (1f - p) * offsetPx
  }
}
