package com.example.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.CartCanvasLight
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
  onSplashFinished: () -> Unit,
  modifier: Modifier = Modifier
) {
  val scaleAnim = remember { Animatable(0.88f) }
  val alphaAnim = remember { Animatable(0f) }

  LaunchedEffect(Unit) {
    coroutineScope {
      launch {
        alphaAnim.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
        )
      }
      launch {
        scaleAnim.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
        )
      }
    }
    delay(180L)
    onSplashFinished()
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .background(CartCanvasLight)
      .statusBarsPadding()
      .navigationBarsPadding()
      .clickable(onClick = onSplashFinished)
      .testTag("splash_screen_root")
  ) {
    Image(
      painter = painterResource(id = R.drawable.peter_chapati_splash_logo),
      contentDescription = "Peter Chapati",
      contentScale = ContentScale.Fit,
      modifier = Modifier
        .size(280.dp)
        .graphicsLayer {
          val s = scaleAnim.value
          scaleX = s
          scaleY = s
          alpha = alphaAnim.value
        }
        .testTag("splash_peter_chapati_logo")
    )
  }
}
