package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.home.NavigationTab
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextSubdued

private val CartBadgeRed = Color(0xFFEF4444)
private val CartBadgeTextStyle = TextStyle(
  fontSize = 10.sp,
  lineHeight = 10.sp,
  fontWeight = FontWeight.Bold,
  color = Color.White,
  textAlign = TextAlign.Center,
  platformStyle = PlatformTextStyle(includeFontPadding = false)
)

/**
 * Floating bottom navigation bar with exact arrangement:
 * 1. Home
 * 2. Cart (with dynamic real-time numerical badge, hidden when cart is empty)
 * 3. Orders
 * 4. Account
 */
@Composable
fun AppFloatingBottomBar(
  selectedTab: NavigationTab,
  onSelectTab: (NavigationTab) -> Unit,
  cartItemCount: Int = 0,
  modifier: Modifier = Modifier,
) {
  val cartFlyController = LocalCartFlyController.current
  val localView = LocalView.current
  val cartPulseTrigger = cartFlyController?.cartPulseTrigger ?: 0
  val cartPulseScale = remember { Animatable(1f) }

  LaunchedEffect(cartPulseTrigger) {
    if (cartPulseTrigger > 0) {
      try {
        cartPulseScale.animateTo(
          targetValue = 1.28f,
          animationSpec = tween(durationMillis = 85, easing = FastOutSlowInEasing)
        )
        cartPulseScale.animateTo(
          targetValue = 0.94f,
          animationSpec = tween(durationMillis = 80, easing = FastOutSlowInEasing)
        )
        cartPulseScale.animateTo(
          targetValue = 1f,
          animationSpec = tween(durationMillis = 115, easing = FastOutSlowInEasing)
        )
      } finally {
        cartPulseScale.snapTo(1f)
      }
    }
  }

  val cartBoxPulseModifier = Modifier.graphicsLayer {
    val scale = cartPulseScale.value
    scaleX = scale
    scaleY = scale
  }
  val cartIconPositionModifier = Modifier.onGloballyPositioned { coords ->
    cartFlyController?.updateCartTarget(coords, localView)
  }

  Surface(
    shape = RoundedCornerShape(9999.dp),
    color = SurfacePure.copy(alpha = 0.96f),
    shadowElevation = 10.dp,
    border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.05f)),
    modifier = modifier
      .fillMaxWidth()
      .height(64.dp)
      .testTag("floating_bottom_bar")
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 8.dp),
      horizontalArrangement = Arrangement.SpaceAround,
      verticalAlignment = Alignment.CenterVertically
    ) {
      // 1. Home
      if (selectedTab == NavigationTab.HOME) {
        ActiveNavPill(
          icon = Icons.Outlined.Home,
          label = "Home",
          onClick = { onSelectTab(NavigationTab.HOME) },
          testTag = "nav_home_active"
        )
      } else {
        NavTabItem(
          icon = Icons.Outlined.Home,
          label = "Home",
          onClick = { onSelectTab(NavigationTab.HOME) },
          testTag = "nav_home"
        )
      }

      // 2. Cart (With dynamic numerical badge + arrival pulse + live coordinate tracking)
      if (selectedTab == NavigationTab.CART) {
        ActiveNavPill(
          icon = Icons.Outlined.ShoppingCart,
          label = "Cart",
          badgeCount = cartItemCount,
          onClick = { onSelectTab(NavigationTab.CART) },
          testTag = "nav_cart_active",
          iconBoxModifier = cartBoxPulseModifier,
          iconModifier = cartIconPositionModifier
        )
      } else {
        NavTabItem(
          icon = Icons.Outlined.ShoppingCart,
          label = "Cart",
          badgeCount = cartItemCount,
          onClick = { onSelectTab(NavigationTab.CART) },
          testTag = "nav_cart",
          iconBoxModifier = cartBoxPulseModifier,
          iconModifier = cartIconPositionModifier
        )
      }

      // 3. Orders
      if (selectedTab == NavigationTab.ORDERS) {
        ActiveNavPill(
          icon = Icons.Outlined.Description,
          label = "Orders",
          onClick = { onSelectTab(NavigationTab.ORDERS) },
          testTag = "nav_orders_active"
        )
      } else {
        NavTabItem(
          icon = Icons.Outlined.Description,
          label = "Orders",
          onClick = { onSelectTab(NavigationTab.ORDERS) },
          testTag = "nav_orders"
        )
      }

      // 4. Account
      if (selectedTab == NavigationTab.ACCOUNT) {
        ActiveNavPill(
          icon = Icons.Outlined.AccountCircle,
          label = "Account",
          onClick = { onSelectTab(NavigationTab.ACCOUNT) },
          testTag = "nav_account_active"
        )
      } else {
        NavTabItem(
          icon = Icons.Outlined.AccountCircle,
          label = "Account",
          onClick = { onSelectTab(NavigationTab.ACCOUNT) },
          testTag = "nav_account"
        )
      }
    }
  }
}

@Composable
internal fun NavCountBadge(
  badgeCount: Int,
  borderColor: Color,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val label = if (badgeCount > 9) "9+" else badgeCount.toString()
  val horizontalPad = if (badgeCount > 9) 5.dp else 4.dp
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .defaultMinSize(minWidth = 19.dp, minHeight = 19.dp)
      .clip(RoundedCornerShape(9999.dp))
      .background(CartBadgeRed)
      .border(1.dp, borderColor, RoundedCornerShape(9999.dp))
      .padding(horizontal = horizontalPad, vertical = 2.dp)
      .testTag(testTag)
  ) {
    Text(
      text = label,
      style = CartBadgeTextStyle,
      maxLines = 1,
      softWrap = false
    )
  }
}

@Composable
private fun ActiveNavPill(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  testTag: String,
  badgeCount: Int = 0,
  iconBoxModifier: Modifier = Modifier,
  iconModifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(9999.dp),
    color = BrandBlue,
    shadowElevation = 4.dp,
    modifier = Modifier.testTag(testTag)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Box(
        modifier = iconBoxModifier
          .width(if (badgeCount > 0) 34.dp else 22.dp)
          .height(28.dp)
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = SurfacePure,
          modifier = iconModifier
            .size(20.dp)
            .align(if (badgeCount > 0) Alignment.CenterStart else Alignment.Center)
        )
        if (badgeCount > 0) {
          NavCountBadge(
            badgeCount = badgeCount,
            borderColor = BrandBlue,
            testTag = "nav_badge_pill_active",
            modifier = Modifier.align(Alignment.TopEnd)
          )
        }
      }
      Text(
        text = label,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = SurfacePure
      )
    }
  }
}

@Composable
private fun NavTabItem(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  testTag: String,
  badgeCount: Int = 0,
  iconBoxModifier: Modifier = Modifier,
  iconModifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = Modifier
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 4.dp)
      .testTag(testTag)
  ) {
    Box(
      modifier = iconBoxModifier
        .width(36.dp)
        .height(28.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = TextSubdued,
        modifier = iconModifier
          .size(22.dp)
          .align(Alignment.Center)
      )
      if (badgeCount > 0) {
        NavCountBadge(
          badgeCount = badgeCount,
          borderColor = SurfacePure,
          testTag = "cart_badge_indicator",
          modifier = Modifier.align(Alignment.TopEnd)
        )
      }
    }
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = label,
      fontSize = 11.sp,
      fontWeight = FontWeight.Medium,
      color = TextSubdued
    )
  }
}
