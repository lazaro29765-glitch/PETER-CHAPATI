package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SplashScreen(
  modifier: Modifier = Modifier,
) {
  var animationKey by remember { mutableIntStateOf(0) }

  // Choreographed animation states
  val cartOffsetX = remember { Animatable(-100f) }
  val cartRotation = remember { Animatable(-16f) }
  val cartScale = remember { Animatable(0.7f) }
  val cartAlpha = remember { Animatable(0f) }

  val textOffsetX = remember { Animatable(28f) }
  val textAlpha = remember { Animatable(0f) }
  val textScale = remember { Animatable(0.92f) }

  // Continuous subtle breathing pulse after initial reveal
  val infiniteTransition = rememberInfiniteTransition(label = "pulse")
  val breathScale by infiniteTransition.animateFloat(
    initialValue = 1f,
    targetValue = 1.025f,
    animationSpec = infiniteRepeatable(
      animation = tween(2000, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "breath"
  )

  // Run the smooth choreographed animation
  LaunchedEffect(animationKey) {
    cartOffsetX.snapTo(-100f)
    cartRotation.snapTo(-16f)
    cartScale.snapTo(0.7f)
    cartAlpha.snapTo(0f)

    textOffsetX.snapTo(28f)
    textAlpha.snapTo(0f)
    textScale.snapTo(0.92f)

    // Phase 1: Cart glides in with momentum and natural spring settling
    launch {
      cartAlpha.animateTo(1f, tween(300, easing = LinearEasing))
    }
    launch {
      cartOffsetX.animateTo(
        targetValue = 0f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioLowBouncy,
          stiffness = Spring.StiffnessLow
        )
      )
    }
    launch {
      cartRotation.animateTo(
        targetValue = 0f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium
        )
      )
    }
    launch {
      cartScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessLow
        )
      )
    }

    // Phase 2: Wordmark slides in seamlessly with smooth alpha
    delay(260)
    launch {
      textAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }
    launch {
      textOffsetX.animateTo(
        targetValue = 0f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioLowBouncy,
          stiffness = Spring.StiffnessMediumLow
        )
      )
    }
    launch {
      textScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioNoBouncy,
          stiffness = Spring.StiffnessLow
        )
      )
    }
  }

  // Pure clean white canvas, tap anywhere to replay animation smoothly
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color.White)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null
      ) {
        animationKey++
      }
      .testTag("splash_screen_root"),
    contentAlignment = Alignment.Center
  ) {
    // Only the Logo centered on the screen with smooth animation
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier
        .scale(breathScale)
        .testTag("splash_logo_container")
    ) {
      // Shopping Cart Icon
      Box(
        modifier = Modifier
          .offset { IntOffset(cartOffsetX.value.roundToInt(), 0) }
          .rotate(cartRotation.value)
          .scale(cartScale.value)
          .alpha(cartAlpha.value)
      ) {
        Image(
          painter = painterResource(id = R.drawable.splash_cart),
          contentDescription = "Monarch Shopping Cart",
          modifier = Modifier
            .size(width = 80.dp, height = 82.dp)
            .testTag("splash_cart_image")
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      // Monarch Wordmark
      Box(
        modifier = Modifier
          .offset { IntOffset(textOffsetX.value.roundToInt(), 0) }
          .scale(textScale.value)
          .alpha(textAlpha.value)
      ) {
        Image(
          painter = painterResource(id = R.drawable.splash_text),
          contentDescription = "Monarch Wordmark",
          modifier = Modifier
            .height(56.dp)
            .width(235.dp)
            .testTag("splash_text_image")
        )
      }
    }
  }
}
