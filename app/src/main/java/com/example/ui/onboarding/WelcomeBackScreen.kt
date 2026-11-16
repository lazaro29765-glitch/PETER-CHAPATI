package com.example.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.auth.AuthLightBlueTokens
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Brief branded post-splash greeting shown to returning signed-in users before entering Home/Admin.
 */
@Composable
fun WelcomeBackScreen(
  userName: String,
  onContinue: () -> Unit,
  modifier: Modifier = Modifier
) {
  val displayName = userName.trim().ifBlank { "Valued Customer" }
  val scaleAnim = remember { Animatable(0.95f) }
  val alphaAnim = remember { Animatable(0.5f) }
  val hasContinued = remember { booleanArrayOf(false) }

  fun continueOnce() {
    if (!hasContinued[0]) {
      hasContinued[0] = true
      onContinue()
    }
  }

  LaunchedEffect(Unit) {
    coroutineScope {
      launch {
        alphaAnim.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
        )
      }
      launch {
        scaleAnim.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
        )
      }
    }
    delay(2000)
    continueOnce()
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .background(Color.White)
      .statusBarsPadding()
      .navigationBarsPadding()
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = { continueOnce() }
        )
        .testTag("welcome_back_screen_root")
    )

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier
        .padding(horizontal = 32.dp)
        .scale(scaleAnim.value)
        .alpha(alphaAnim.value)
    ) {
      Image(
        painter = painterResource(id = R.drawable.peter_chapati_splash_logo),
        contentDescription = "Peter Chapati",
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .size(210.dp)
          .testTag("welcome_back_logo")
      )

      Spacer(modifier = Modifier.height(18.dp))

      Text(
        text = "Welcome back $displayName",
        fontFamily = AuthLightBlueTokens.FontFamily,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        color = AuthLightBlueTokens.TitleSlate,
        textAlign = TextAlign.Center,
        lineHeight = 28.sp,
        modifier = Modifier.testTag("welcome_back_greeting_text")
      )

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = "Loading your fresh menu...",
        fontFamily = AuthLightBlueTokens.FontFamily,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Normal,
        color = AuthLightBlueTokens.MutedSlate,
        textAlign = TextAlign.Center
      )
    }
  }
}
