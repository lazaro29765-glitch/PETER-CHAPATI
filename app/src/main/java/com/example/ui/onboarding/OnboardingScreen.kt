package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.ui.auth.AuthLightBlueTokens
import com.example.ui.auth.AuthPillCtaButton
import com.example.ui.auth.AuthTopBackPillButton
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.components.staggeredEntrance
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

data class OnboardingPageSpec(
  val stepNumber: Int,
  @param:DrawableRes val imageRes: Int? = null,
  @param:RawRes val lottieRawRes: Int? = null,
  val imageContentDescription: String,
  val title: String,
  val description: String,
  val ctaText: String
)

private val onboardingPages = listOf(
  OnboardingPageSpec(
    stepNumber = 1,
    imageRes = R.drawable.onboarding_delicious_meals,
    imageContentDescription = "Stack of freshly cooked golden chapatis on a terracotta plate",
    title = "Delicious meals",
    description = "Eat today live another memorable day with wholesome and nutrient-rich dishes.",
    ctaText = "Next"
  ),
  OnboardingPageSpec(
    stepNumber = 2,
    imageRes = R.drawable.onboarding_healthy_refreshing,
    imageContentDescription = "Refreshing glass of orange juice with splash and fresh fruits",
    title = "Healthy & Refreshing",
    description = "Have a mind relaxing drinks from juices to smoothies and many more",
    ctaText = "Next"
  ),
  OnboardingPageSpec(
    stepNumber = 3,
    imageRes = R.drawable.onboarding_nutritious_yummy,
    imageContentDescription = "Nutritious braised meat dish garnished with fresh herbs",
    title = "Nutritious & Yummy",
    description = "Eat today live another memorable day with wholesome and nutrient-rich dishes.",
    ctaText = "Next"
  ),
  OnboardingPageSpec(
    stepNumber = 4,
    lottieRawRes = R.raw.onboarding_delivery_cart,
    imageContentDescription = "Animated rolling delivery cart loaded with food parcels",
    title = "Fast & Reliable Delivery",
    description = "Get your fresh chapatis, meals, and drinks delivered hot right to your doorstep.",
    ctaText = "Get Started"
  )
)

@Composable
fun OnboardingScreen(
  onFinishOnboardingToSignUp: () -> Unit,
  onSkipToSignUp: () -> Unit = onFinishOnboardingToSignUp,
  initialPage: Int = 0,
  modifier: Modifier = Modifier
) {
  val safeInitialPage = initialPage.coerceIn(0, onboardingPages.lastIndex)
  val pagerState = rememberPagerState(
    initialPage = safeInitialPage,
    pageCount = { onboardingPages.size }
  )
  val coroutineScope = rememberCoroutineScope()

  BackHandler(enabled = pagerState.currentPage > 0) {
    coroutineScope.launch {
      pagerState.animateScrollToPage(pagerState.currentPage - 1)
    }
  }

  val infiniteTransition = rememberInfiniteTransition(label = "plate_glow_pulse")
  val glowScale by infiniteTransition.animateFloat(
    initialValue = 0.96f,
    targetValue = 1.07f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "glow_scale"
  )

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(brush = AuthLightBlueTokens.SkyGradient)
      .testTag("onboarding_screen_root")
  ) {
    BoxWithConstraints(
      contentAlignment = Alignment.TopCenter,
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
    ) {
      val maxHeroSize = (maxHeight * 0.42f).coerceIn(210.dp, 310.dp)

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 540.dp)
      ) {
        // Top Bar: Back button (steps 2 to 4) and Skip button
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index = 0)
            .padding(horizontal = 20.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (pagerState.currentPage > 0) {
            AuthTopBackPillButton(
              onClick = {
                coroutineScope.launch {
                  pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                }
              },
              testTag = "onboarding_back_button"
            )
          } else {
            Spacer(modifier = Modifier.height(48.dp))
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .clip(CircleShape)
              .clickable(onClick = onSkipToSignUp)
              .padding(horizontal = 16.dp, vertical = 10.dp)
              .testTag("onboarding_skip_button")
          ) {
            Text(
              text = "Skip",
              fontFamily = AuthLightBlueTokens.FontFamily,
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              color = AuthLightBlueTokens.TopActionNavy
            )
          }
        }

        // Swipeable Pager Content
        HorizontalPager(
          state = pagerState,
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
        ) { pageIndex ->
          val page = onboardingPages[pageIndex]
          val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).absoluteValue
          val parallaxScale = (1f - (pageOffset * 0.14f)).coerceIn(0.86f, 1f)
          val contentAlpha = (1f - (pageOffset * 0.45f)).coerceIn(0.4f, 1f)

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 28.dp)
              .graphicsLayer { alpha = contentAlpha }
          ) {
            // Hero Dish Presentation with ambient radial light glow & soft drop shadow
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .staggeredEntrance(index = 1, triggerKey = pageIndex)
            ) {
              // Radial ambient white glow behind plate
              Box(
                modifier = Modifier
                  .size(maxHeroSize * 0.96f)
                  .graphicsLayer {
                    scaleX = glowScale
                    scaleY = glowScale
                  }
                  .background(
                    brush = Brush.radialGradient(
                      colors = listOf(
                        Color.White.copy(alpha = 0.78f),
                        Color.White.copy(alpha = 0.30f),
                        Color.Transparent
                      )
                    ),
                    shape = CircleShape
                  )
              )

              // Soft natural under-plate shadow
              Box(
                modifier = Modifier
                  .padding(top = maxHeroSize * 0.56f)
                  .width(maxHeroSize * 0.62f)
                  .height(26.dp)
                  .background(
                    brush = Brush.radialGradient(
                      colors = listOf(
                        Color(0xFF141414).copy(alpha = 0.16f),
                        Color.Transparent
                      )
                    ),
                    shape = CircleShape
                  )
              )

              val lottieRawRes = page.lottieRawRes
              val imageRes = page.imageRes
              if (lottieRawRes != null) {
                val context = LocalContext.current
                val reduceMotion = remember(context) { isReducedMotionEnabled(context) }
                val composition by rememberLottieComposition(
                  LottieCompositionSpec.RawRes(lottieRawRes)
                )
                val animatedProgress by animateLottieCompositionAsState(
                  composition = composition,
                  iterations = LottieConstants.IterateForever,
                  isPlaying = !reduceMotion && pagerState.currentPage == pageIndex
                )
                val displayProgress = if (reduceMotion) 0.45f else animatedProgress

                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(maxHeroSize)
                    .graphicsLayer {
                      scaleX = parallaxScale
                      scaleY = parallaxScale
                    }
                    .semantics { contentDescription = page.imageContentDescription }
                    .testTag("onboarding_delivery_lottie")
                ) {
                  LottieAnimation(
                    composition = composition,
                    progress = { displayProgress },
                    modifier = Modifier.fillMaxSize()
                  )
                }
              } else if (imageRes != null) {
                Image(
                  painter = painterResource(id = imageRes),
                  contentDescription = page.imageContentDescription,
                  contentScale = ContentScale.Fit,
                  modifier = Modifier
                    .size(maxHeroSize)
                    .graphicsLayer {
                      scaleX = parallaxScale
                      scaleY = parallaxScale
                    }
                    .testTag("onboarding_hero_image_${page.stepNumber}")
                )
              }
            }

            // Headline & Subtitle
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(index = 2, triggerKey = pageIndex)
                .padding(bottom = 20.dp)
            ) {
              Text(
                text = page.title,
                fontFamily = AuthLightBlueTokens.FontFamily,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AuthLightBlueTokens.TitleSlate,
                textAlign = TextAlign.Center,
                letterSpacing = (-0.5).sp,
                lineHeight = 34.sp
              )
              Spacer(modifier = Modifier.height(12.dp))
              Text(
                text = page.description,
                fontFamily = AuthLightBlueTokens.FontFamily,
                fontSize = 14.5.sp,
                color = AuthLightBlueTokens.BodySlate,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
                modifier = Modifier.widthIn(max = 280.dp)
              )
            }
          }
        }

        // Bottom Controls: Animated Pagination Dots & Pill CTA
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(index = 3)
            .padding(horizontal = 24.dp)
            .padding(top = 6.dp, bottom = 26.dp)
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .padding(bottom = 24.dp)
              .testTag("onboarding_pagination_dots")
          ) {
            onboardingPages.forEachIndexed { index, _ ->
              val isSelected = index == pagerState.currentPage
              val dotWidth by animateDpAsState(
                targetValue = if (isSelected) 28.dp else 8.dp,
                animationSpec = tween(durationMillis = 240),
                label = "dot_width_$index"
              )
              val dotColor by animateColorAsState(
                targetValue = if (isSelected) {
                  AuthLightBlueTokens.PrimaryBlueDark
                } else {
                  AuthLightBlueTokens.DotInactive
                },
                animationSpec = tween(durationMillis = 240),
                label = "dot_color_$index"
              )

              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(width = if (isSelected) 36.dp else 20.dp, height = 28.dp)
                  .clip(CircleShape)
                  .clickable {
                    coroutineScope.launch {
                      pagerState.animateScrollToPage(index)
                    }
                  }
                  .testTag("onboarding_dot_$index")
              ) {
                Box(
                  modifier = Modifier
                    .width(dotWidth)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                )
              }
            }
          }

          val activePage = onboardingPages[pagerState.currentPage]
          AuthPillCtaButton(
            text = activePage.ctaText,
            onClick = {
              if (pagerState.currentPage < onboardingPages.lastIndex) {
                coroutineScope.launch {
                  pagerState.animateScrollToPage(pagerState.currentPage + 1)
                }
              } else {
                onFinishOnboardingToSignUp()
              }
            },
            showArrow = true,
            modifier = Modifier.testTag("onboarding_cta_button_${activePage.stepNumber}")
          )
        }
      }
    }
  }
}
