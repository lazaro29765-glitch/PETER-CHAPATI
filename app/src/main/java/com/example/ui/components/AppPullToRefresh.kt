package com.example.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure

/**
 * Instagram-style responsive pull-to-refresh wrapper using Material 3 PullToRefreshBox.
 * Shows a crisp spinning loading indicator at the top when the user drags down from near the top.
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
      PullToRefreshDefaults.Indicator(
        state = state,
        isRefreshing = isRefreshing,
        containerColor = SurfacePure,
        color = BrandBlue,
        modifier = indicatorModifier
          .align(Alignment.TopCenter)
          .testTag("${testTag}_indicator")
      )
    },
    content = content
  )
}
