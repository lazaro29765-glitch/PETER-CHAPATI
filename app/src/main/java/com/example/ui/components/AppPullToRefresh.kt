package com.example.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure

/**
 * Responsive pull-to-refresh wrapper used across both Customer and Admin screens.
 * Uses the standard Material 3 circular pull-to-refresh indicator and replays nested
 * staggered entrance animations once each refresh cycle completes.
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
  val parentEpoch = LocalStaggerReplayEpoch.current
  val refreshTracker = remember {
    object {
      var wasRefreshing: Boolean = isRefreshing
      var epoch: Int = 0
    }
  }
  if (refreshTracker.wasRefreshing != isRefreshing) {
    if (refreshTracker.wasRefreshing && !isRefreshing) {
      refreshTracker.epoch++
    }
    refreshTracker.wasRefreshing = isRefreshing
  }

  val effectiveEpoch = parentEpoch + refreshTracker.epoch

  CompositionLocalProvider(LocalStaggerReplayEpoch provides effectiveEpoch) {
    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = onRefresh,
      state = state,
      modifier = modifier.testTag(testTag),
      indicator = {
        PullToRefreshDefaults.Indicator(
          state = state,
          isRefreshing = isRefreshing,
          containerColor = SurfacePure,
          color = BrandBlue,
          modifier = indicatorModifier
            .align(Alignment.TopCenter)
            .semantics { contentDescription = "Refreshing" }
            .testTag("${testTag}_indicator")
        )
      },
      content = content
    )
  }
}
