package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Responsive pull-to-refresh wrapper used across both Customer and Admin screens.
 * Renders the frameless chapati-flipping skillet animation directly at top-center
 * while pulling down and while refreshing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPullToRefreshBox(
  isRefreshing: Boolean,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
  indicatorModifier: Modifier = Modifier,
  testTag: String = "pull_to_refresh_box",
  content: @Composable BoxScope.() -> Unit
) {
  val state = rememberPullToRefreshState()

  PullToRefreshBox(
    isRefreshing = isRefreshing,
    onRefresh = onRefresh,
    state = state,
    modifier = modifier.testTag(testTag),
    indicator = {
      ChapatiPullToRefreshIndicator(
        state = state,
        isRefreshing = isRefreshing,
        modifier = indicatorModifier
          .align(Alignment.TopCenter)
          .testTag("${testTag}_indicator")
      )
    },
    content = content
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChapatiPullToRefreshIndicator(
  state: PullToRefreshState,
  isRefreshing: Boolean,
  modifier: Modifier = Modifier
) {
  val pullFraction = state.distanceFraction.coerceIn(0f, 1.35f)
  val isVisible = isRefreshing || pullFraction > 0.02f
  if (!isVisible) return

  val refreshAlpha by animateFloatAsState(
    targetValue = if (isRefreshing) 1f else (pullFraction / 0.32f).coerceIn(0f, 1f),
    animationSpec = tween(durationMillis = 120),
    label = "pull_refresh_alpha"
  )
  val targetScale = if (isRefreshing) 1f else (0.58f + 0.42f * pullFraction.coerceIn(0f, 1f))
  val animatedScale by animateFloatAsState(
    targetValue = targetScale,
    animationSpec = tween(durationMillis = 100),
    label = "pull_refresh_scale"
  )

  val topOffsetDp = if (isRefreshing) {
    12.dp
  } else {
    (-20f + 36f * pullFraction.coerceIn(0f, 1.15f)).dp
  }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = modifier
      .fillMaxWidth()
      .offset { IntOffset(0, topOffsetDp.roundToPx()) }
      .graphicsLayer {
        alpha = refreshAlpha
        scaleX = animatedScale
        scaleY = animatedScale
      }
  ) {
    PancakeFlipLoader(
      loaderSize = 72.dp,
      contentDescriptionText = "Refreshing",
      manualPhase = if (isRefreshing) null else (pullFraction * 0.44f).coerceIn(0f, 0.48f)
    )
  }
}
