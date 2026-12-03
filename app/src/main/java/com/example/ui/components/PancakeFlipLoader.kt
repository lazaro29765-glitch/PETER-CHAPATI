package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BrandBlue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Animated skillet & flipping golden pancake/chapati loader inspired by PancakeSwap.
 * Uses pure Compose Canvas geometry with smooth anticipation, toss, 180-degree 3D-projected flip,
 * and cushioned pan catch. Respects Android reduced-motion settings.
 */
@Composable
fun PancakeFlipLoader(
  modifier: Modifier = Modifier,
  loaderSize: Dp = 128.dp,
  contentDescriptionText: String = "Loading",
  manualPhase: Float? = null,
  handleAccentColor: Color = BrandBlue,
  eyeletColor: Color = BackgroundCream
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }

  val phase = when {
    reduceMotion -> 0.45f
    manualPhase != null -> manualPhase.coerceIn(0f, 1f)
    else -> {
      val transition = rememberInfiniteTransition(label = "pancake_flip_loader")
      val animatedPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
          animation = tween(durationMillis = 1150, easing = LinearEasing),
          repeatMode = RepeatMode.Restart
        ),
        label = "pancake_flip_phase"
      )
      animatedPhase
    }
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(loaderSize)
      .semantics { contentDescription = contentDescriptionText }
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height

      // Phase decomposition:
      // 0.00..0.14 -> pan dips with anticipation
      // 0.14..0.78 -> pancake launches, flips 180 deg in midair, lands cleanly back in skillet
      // 0.78..0.90 -> pan cushions the landing bounce
      // 0.90..1.00 -> brief settled rest
      val panDipY: Float
      val panTiltDeg: Float
      val pancakeSquashX: Float

      when {
        phase < 0.14f -> {
          val u = phase / 0.14f
          val s = sin(u * (PI / 2.0)).toFloat()
          panDipY = 0.028f * h * s
          panTiltDeg = 6.5f * s
          pancakeSquashX = 1f + 0.04f * s
        }
        phase < 0.25f -> {
          val u = (phase - 0.14f) / 0.11f
          val easeOut = 1f - (1f - u).pow(3)
          panDipY = lerpFloat(0.028f * h, -0.024f * h, easeOut)
          panTiltDeg = lerpFloat(6.5f, -12.5f, easeOut)
          pancakeSquashX = 1f
        }
        phase < 0.48f -> {
          val u = (phase - 0.25f) / 0.23f
          val easeOut = 1f - (1f - u).pow(2)
          panDipY = lerpFloat(-0.024f * h, 0f, easeOut)
          panTiltDeg = lerpFloat(-12.5f, 0f, easeOut)
          pancakeSquashX = 1f
        }
        phase < 0.78f -> {
          panDipY = 0f
          panTiltDeg = 0f
          pancakeSquashX = 1f
        }
        phase < 0.90f -> {
          val u = (phase - 0.78f) / 0.12f
          val bounce = sin(u * PI).toFloat()
          panDipY = 0.030f * h * bounce
          panTiltDeg = 5.5f * bounce
          pancakeSquashX = 1f + 0.08f * bounce
        }
        else -> {
          panDipY = 0f
          panTiltDeg = 0f
          pancakeSquashX = 1f
        }
      }

      val airPhase = ((phase - 0.14f) / 0.64f).coerceIn(0f, 1f)
      val isAirborne = phase in 0.14f..0.78f
      val heightCurve = if (isAirborne) sin(airPhase * PI).toFloat().pow(0.86f) else 0f
      val pancakeLiftY = 0.36f * h * heightCurve
      val flipEase = airPhase * airPhase * (3f - 2f * airPhase)
      val flipAngleDeg = if (isAirborne) 180f * flipEase else 0f

      val panCenterX = w * 0.38f
      val panBaseY = h * 0.72f + panDipY
      val bowlHalfTopW = w * 0.255f
      val bowlHalfBottomW = w * 0.195f
      val bowlHeight = h * 0.115f
      val pivot = Offset(panCenterX + bowlHalfTopW * 0.85f, panBaseY)

      // 1. Subtle motion wisps around peak flip
      if (heightCurve > 0.22f) {
        val wispAlpha = ((heightCurve - 0.22f) / 0.78f).coerceIn(0f, 1f) * 0.55f
        val wispColor = Color(0xFFF59E0B).copy(alpha = wispAlpha)
        val strokeW = w * 0.022f

        val leftWisp = Path().apply {
          moveTo(panCenterX - w * 0.24f, panBaseY - pancakeLiftY + h * 0.02f)
          quadraticTo(
            panCenterX - w * 0.28f,
            panBaseY - pancakeLiftY - h * 0.05f,
            panCenterX - w * 0.23f,
            panBaseY - pancakeLiftY - h * 0.10f
          )
        }
        drawPath(
          path = leftWisp,
          color = wispColor,
          style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )

        val rightWisp = Path().apply {
          moveTo(panCenterX + w * 0.24f, panBaseY - pancakeLiftY + h * 0.02f)
          quadraticTo(
            panCenterX + w * 0.28f,
            panBaseY - pancakeLiftY - h * 0.05f,
            panCenterX + w * 0.23f,
            panBaseY - pancakeLiftY - h * 0.10f
          )
        }
        drawPath(
          path = rightWisp,
          color = wispColor,
          style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )
      }

      // 2. Frying Pan / Skillet rotated smoothly on launch & catch
      rotate(degrees = panTiltDeg, pivot = pivot) {
        val panDark = Color(0xFF283044)
        val panSlate = Color(0xFF3E4A66)
        val panRim = Color(0xFF64748B)

        // Pan handle angled slightly upward to the right
        val handleStart = Offset(panCenterX + bowlHalfTopW - w * 0.02f, panBaseY + h * 0.015f)
        val handleLength = w * 0.31f
        val handleThickness = h * 0.055f
        rotate(degrees = -10f, pivot = handleStart) {
          drawRoundRect(
            color = panDark,
            topLeft = Offset(handleStart.x, handleStart.y - handleThickness / 2f),
            size = Size(handleLength, handleThickness),
            cornerRadius = CornerRadius(handleThickness / 2f, handleThickness / 2f)
          )
          // Accent grip sleeve
          drawRoundRect(
            color = handleAccentColor,
            topLeft = Offset(handleStart.x + handleLength * 0.42f, handleStart.y - handleThickness * 0.54f),
            size = Size(handleLength * 0.58f, handleThickness * 1.08f),
            cornerRadius = CornerRadius(handleThickness / 2f, handleThickness / 2f)
          )
          // Eyelet hole
          drawCircle(
            color = eyeletColor,
            radius = handleThickness * 0.20f,
            center = Offset(handleStart.x + handleLength * 0.87f, handleStart.y)
          )
        }

        // Skillet bowl silhouette (flat golden-ready base with sloped edges)
        val bowlPath = Path().apply {
          moveTo(panCenterX - bowlHalfTopW, panBaseY)
          lineTo(panCenterX + bowlHalfTopW, panBaseY)
          lineTo(panCenterX + bowlHalfBottomW, panBaseY + bowlHeight)
          quadraticTo(
            panCenterX,
            panBaseY + bowlHeight + h * 0.022f,
            panCenterX - bowlHalfBottomW,
            panBaseY + bowlHeight
          )
          close()
        }
        drawPath(
          path = bowlPath,
          brush = Brush.verticalGradient(
            colors = listOf(panSlate, panDark),
            startY = panBaseY,
            endY = panBaseY + bowlHeight
          )
        )

        // Crisp metallic top lip of the skillet
        drawRoundRect(
          color = panRim,
          topLeft = Offset(panCenterX - bowlHalfTopW - w * 0.01f, panBaseY - h * 0.014f),
          size = Size((bowlHalfTopW + w * 0.01f) * 2f, h * 0.026f),
          cornerRadius = CornerRadius(h * 0.013f, h * 0.013f)
        )

        // Contact shadow inside skillet that shrinks & softens as pancake climbs
        val shadowFactor = (1f - heightCurve * 0.85f).coerceIn(0.15f, 1f)
        val shadowW = w * 0.30f * shadowFactor
        val shadowH = h * 0.026f
        drawOval(
          color = Color.Black.copy(alpha = 0.24f * shadowFactor),
          topLeft = Offset(panCenterX - shadowW / 2f, panBaseY - shadowH * 0.65f),
          size = Size(shadowW, shadowH)
        )
      }

      // 3. 3D-Projected Flipping Golden Pancake
      val rad = Math.toRadians(flipAngleDeg.toDouble())
      val absCos = abs(cos(rad)).toFloat()

      val discWidth = w * 0.36f * pancakeSquashX
      val discHeight = (w * 0.115f * absCos).coerceAtLeast(w * 0.008f)
      val rimThickness = w * (0.028f + 0.024f * (1f - absCos))

      // Subtle tilt offset while rotating in pan before lifting cleanly
      val restHeightOffset = if (!isAirborne) -h * 0.022f else -h * 0.022f - pancakeLiftY
      val pancakeCenter = Offset(panCenterX, panBaseY + restHeightOffset)

      val crustGolden = Color(0xFFD97706)
      val crustDeep = Color(0xFFB45309)
      val faceTopWarm = Color(0xFFFBBF24)
      val faceHighlight = Color(0xFFFDE68A)
      val butterColor = Color(0xFFFFFBEB)

      // Bottom oval & vertical golden edge thickness
      drawOval(
        color = crustDeep,
        topLeft = Offset(pancakeCenter.x - discWidth / 2f, pancakeCenter.y + rimThickness * 0.5f - discHeight / 2f),
        size = Size(discWidth, discHeight)
      )
      drawRect(
        brush = Brush.horizontalGradient(
          colors = listOf(crustDeep, crustGolden, crustDeep),
          startX = pancakeCenter.x - discWidth / 2f,
          endX = pancakeCenter.x + discWidth / 2f
        ),
        topLeft = Offset(pancakeCenter.x - discWidth / 2f, pancakeCenter.y - rimThickness * 0.5f),
        size = Size(discWidth, rimThickness)
      )

      // Top/main pancake surface with warm toasted gradient
      drawOval(
        brush = Brush.radialGradient(
          colors = listOf(faceHighlight, faceTopWarm, crustGolden),
          center = Offset(pancakeCenter.x - discWidth * 0.12f, pancakeCenter.y - rimThickness * 0.5f),
          radius = discWidth * 0.68f
        ),
        topLeft = Offset(pancakeCenter.x - discWidth / 2f, pancakeCenter.y - rimThickness * 0.5f - discHeight / 2f),
        size = Size(discWidth, discHeight)
      )

      // Warm toasted inner swirl/butter highlight when face is visible
      if (absCos > 0.25f) {
        val innerAlpha = ((absCos - 0.25f) / 0.75f).coerceIn(0f, 1f)
        val innerW = discWidth * 0.34f
        val innerH = discHeight * 0.38f
        drawOval(
          color = butterColor.copy(alpha = 0.65f * innerAlpha),
          topLeft = Offset(pancakeCenter.x - innerW / 2f, pancakeCenter.y - rimThickness * 0.5f - innerH / 2f),
          size = Size(innerW, innerH)
        )
      }
    }
  }
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float {
  return start + (stop - start) * fraction
}
