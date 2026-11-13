package com.example.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.NeutralDotInactive
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDark
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.ui.theme.WarmBeige
import kotlinx.coroutines.delay

/**
 * Onboarding screen data representing Screens 1, 2, and 3
 * as specified in the HTML attachments.
 */
data class OnboardingStep(
  val stepNumber: Int,
  val imageUrl: String,
  val imageAlt: String,
  val prefixText: String,
  val highlightedWord: String,
  val suffixText: String,
  val subtitle: String,
  val buttonText: String
)

val onboardingSteps = listOf(
  // Screen 1: Fast delivery, easy tracking
  OnboardingStep(
    stepNumber = 1,
    imageUrl = "https://lh3.googleusercontent.com/aida-public/AB6AXuDyyQWD9I98SiQoAPCtAU8tAF8HWAiViB8J_WSswrTR0ABnaFqHmTdKAlulV3mhJLlq57bXGhi7OTZ7rjozneay1RwVi-WdjJZH6z8wQLH3Q4agaEYGLWUnYLK80nvHQkPVx2GmNu9JPCn4xkAG1IBBsbxkJF260FMuC-ei9mb19i9-RIa75NsgYu6FOaraFmqSfUsnRM5-P2G-Y5QLdEW6XpFLVOkglp5voehvGkI",
    imageAlt = "High quality food delivery scooter bike",
    prefixText = "Fast delivery, ",
    highlightedWord = "easy",
    suffixText = " tracking",
    subtitle = "Track every step of your meal's journey, from the kitchen to your door.",
    buttonText = "Get started"
  ),
  // Screen 2: Order in seconds, delight
  OnboardingStep(
    stepNumber = 2,
    imageUrl = "https://lh3.googleusercontent.com/aida-public/AB6AXuAaROHb2meoEWkR3_yZVKxjam0nk-xehpH3WhfoDbhnxXj-4aASe62Ht5Wv2cXrKZdMsYFFptsaV_5PLpcneg8gtXZclQ9cn8Yf_AZKyx-hENvsiujBlwN2CkInjw-REkiQnqkXB1qj1EU40P1pffEwoU9vABdsDG6g8vD2KFYdWCytIgr8AhrAPvdEtCJsTc3e9CZ-sdNPuD6mxGwvcRmaBjsoUHzSWtd98S424B0",
    imageAlt = "Cold fresh smoothie juice in a clear glass",
    prefixText = "Order in seconds, ",
    highlightedWord = "delight",
    suffixText = "",
    subtitle = "Track every step of your meal's journey, from the kitchen to your door.",
    buttonText = "Continue" // User requirement: "alsoin sceen 2 and 3 ensure the buttons are blue"
  ),
  // Screen 3: Craving in just a few taps.
  OnboardingStep(
    stepNumber = 3,
    imageUrl = "https://lh3.googleusercontent.com/aida-public/AB6AXuDSCdTdVwb2LwKOhvvrRxfEXv0jocUHq8cd1xgLaB2u3NpUK27w3a0N4-X1Ab6nAQVKZPNz6G_U-Wb1wSWgFtkIfUPhv2HCOdN6d3J46RZM66iKwY2aYc9NUxTlihyH_vn2GcD_rGkHdvLhqzUXmVwM1OcCPQO577SCoNdP5ANSgLfDP44cQ9uXloxC6aDjhAJdN8KMU4xGLuwCkbSGCRXjLG6WCPpOIUgdx3VbZr8",
    imageAlt = "Roasted vegetable medley skillet",
    prefixText = "",
    highlightedWord = "Craving",
    suffixText = " in just a few taps.",
    subtitle = "Track every step of your meal's journey, from the kitchen to your door.",
    buttonText = "Create account" // User requirement: "screen 3 the sign up. alsoin sceen 2 and 3 ensure the buttons are blue"
  )
)

/**
 * Onboarding screen composable displaying Screen 1, Screen 2, Screen 3
 * in strict accordance with the HTML mockups.
 */
@Composable
fun OnboardingScreen(
  onFinishOnboardingToSignUp: () -> Unit,
  onSkipToHome: () -> Unit,
  modifier: Modifier = Modifier
) {
  var currentStepIndex by remember { mutableIntStateOf(0) }
  val currentStep = onboardingSteps[currentStepIndex]

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color.White)
      .testTag("onboarding_screen_root")
  ) {
    AnimatedContent(
      targetState = currentStep,
      transitionSpec = {
        fadeIn(animationSpec = tween(280)) togetherWith fadeOut(animationSpec = tween(280))
      },
      label = "onboarding_step_transition"
    ) { step ->
      Column(
        modifier = Modifier.fillMaxSize()
      ) {
        // Top Hero Image Area (52% height with soft gradient fade to white)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.52f)
            .background(Color.Black)
        ) {
          AsyncImage(
            model = step.imageUrl,
            contentDescription = step.imageAlt,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )

          // Soft gradient overlays blending smoothly to white
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  0f to Color.Black.copy(alpha = 0.35f),
                  0.35f to Color.Transparent,
                  0.75f to Color.White.copy(alpha = 0.45f),
                  1f to Color.White
                )
              )
          )

          // Top Header: Back button (if step > 0) and Skip to Browse button
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .statusBarsPadding()
              .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            if (currentStepIndex > 0) {
              Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.9f),
                shadowElevation = 2.dp,
                modifier = Modifier.size(38.dp)
              ) {
                IconButton(
                  onClick = { currentStepIndex-- },
                  modifier = Modifier.testTag("onboarding_back_button")
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Previous step",
                    tint = TextOnSurface,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            } else {
              Spacer(modifier = Modifier.size(38.dp))
            }

            Surface(
              shape = RoundedCornerShape(20.dp),
              color = Color.White.copy(alpha = 0.92f),
              shadowElevation = 1.dp,
              modifier = Modifier.clickable(onClick = onSkipToHome)
            ) {
              Text(
                text = "Skip",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = RoyalBlue,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
              )
            }
          }
        }

        // Bottom Content Area (48% height)
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .background(Color.White)
            .padding(horizontal = 28.dp, vertical = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          // Title with stylized keyword and curved underline
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 8.dp)
          ) {
            Row(
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.Bottom,
              modifier = Modifier.fillMaxWidth()
            ) {
              if (step.prefixText.isNotEmpty()) {
                Text(
                  text = step.prefixText,
                  fontSize = 26.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextOnSurface,
                  letterSpacing = (-0.5).sp
                )
              }

              // Highlighted keyword with curved blue underline
              Column(
                horizontalAlignment = Alignment.CenterHorizontally
              ) {
                Text(
                  text = step.highlightedWord,
                  fontSize = 26.sp,
                  fontWeight = FontWeight.Bold,
                  color = RoyalBlue,
                  letterSpacing = (-0.5).sp
                )
                // Curved hand-drawn underline matching SVG
                Canvas(
                  modifier = Modifier
                    .width(if (step.highlightedWord.length <= 4) 48.dp else 68.dp)
                    .height(6.dp)
                    .padding(top = 1.dp)
                ) {
                  val path = Path().apply {
                    moveTo(2.dp.toPx(), 4.dp.toPx())
                    cubicTo(
                      size.width * 0.25f, 1.dp.toPx(),
                      size.width * 0.75f, 1.dp.toPx(),
                      size.width - 2.dp.toPx(), 4.dp.toPx()
                    )
                  }
                  drawPath(
                    path = path,
                    color = RoyalBlue,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                  )
                }
              }

              if (step.suffixText.isNotEmpty()) {
                Text(
                  text = step.suffixText,
                  fontSize = 26.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextOnSurface,
                  letterSpacing = (-0.5).sp
                )
              }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Subtitle
            Text(
              text = step.subtitle,
              fontSize = 14.5.sp,
              color = Color(0xFF6B7280),
              textAlign = TextAlign.Center,
              lineHeight = 22.sp,
              modifier = Modifier.padding(horizontal = 12.dp)
            )
          }

          // Bottom Action Section: Pagination Dots & Blue CTA Button
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
              .fillMaxWidth()
              .navigationBarsPadding()
              .padding(bottom = 16.dp)
          ) {
            // 3-dot pagination indicator
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .padding(bottom = 26.dp)
                .testTag("onboarding_pagination_dots")
            ) {
              onboardingSteps.forEachIndexed { index, _ ->
                val isActive = index == currentStepIndex
                Box(
                  modifier = Modifier
                    .size(if (isActive) 10.dp else 7.dp)
                    .clip(CircleShape)
                    .background(if (isActive) RoyalBlue else NeutralDotInactive)
                )
              }
            }

            // Primary Action Button (Blue #2563EB for all screens!)
            Button(
              onClick = {
                if (currentStepIndex < onboardingSteps.size - 1) {
                  currentStepIndex++
                } else {
                  // Screen 3 "Create account" leads to Sign Up
                  onFinishOnboardingToSignUp()
                }
              },
              shape = RoundedCornerShape(16.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = RoyalBlue,
                contentColor = Color.White
              ),
              elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("onboarding_cta_button_${step.stepNumber}")
            ) {
              Text(
                text = step.buttonText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
              )
            }
          }
        }
      }
    }
  }
}
