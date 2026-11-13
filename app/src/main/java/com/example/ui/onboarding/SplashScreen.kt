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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.delay

const val MONARCH_LOGO_URL = "https://lh3.googleusercontent.com/aida-public/AB6AXuA98fCXD-6OYW2sebbQu3wirkTuGMQYtNg0GZ64cwi0ZoBXlWvV7EWsdTfDbd1WN3xjYvDMgYpuoATtElu2RveuWZyZ7QfK60kbZLJD1RLXle1-EwmdBS9GkRhXN2D9O3eXTtw3XmPH0C34GGKykiM8YnJM2ooYz-mTgQ_oDyEqrmgBrkrEDAK4oG-UhSL5fQkjUrb_H_x899RTjEjRptXBoQGsddfGhB0TLgdc6JfhJbCNNVyNcr8Y"

@Composable
fun SplashScreen(
  onSplashFinished: () -> Unit,
  modifier: Modifier = Modifier
) {
  val scaleAnim = remember { Animatable(0.85f) }
  val alphaAnim = remember { Animatable(0f) }

  LaunchedEffect(Unit) {
    // Smooth entry animation
    alphaAnim.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
    )
    scaleAnim.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
    )
    // Display splash longer then advance to main app
    delay(3400)
    onSplashFinished()
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .background(Color.White)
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
        .scale(scaleAnim.value)
        .alpha(alphaAnim.value)
        .testTag("splash_peter_chapati_logo")
    )
  }
}
