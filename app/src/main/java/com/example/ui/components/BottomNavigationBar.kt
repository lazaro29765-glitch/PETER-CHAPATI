package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.home.NavigationTab
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextSubdued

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
  Surface(
    shape = RoundedCornerShape(9999.dp),
    color = SurfacePure.copy(alpha = 0.96f),
    shadowElevation = 10.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, Color.Black.copy(alpha = 0.05f)),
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

      // 2. Cart (With dynamic numerical badge)
      if (selectedTab == NavigationTab.CART) {
        ActiveNavPill(
          icon = Icons.Outlined.ShoppingCart,
          label = "Cart",
          badgeCount = cartItemCount,
          onClick = { onSelectTab(NavigationTab.CART) },
          testTag = "nav_cart_active"
        )
      } else {
        NavTabItem(
          icon = Icons.Outlined.ShoppingCart,
          label = "Cart",
          badgeCount = cartItemCount,
          onClick = { onSelectTab(NavigationTab.CART) },
          testTag = "nav_cart"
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
private fun ActiveNavPill(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
  testTag: String,
  badgeCount: Int = 0,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(9999.dp),
    color = BrandBlue,
    shadowElevation = 4.dp,
    modifier = Modifier.testTag(testTag)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = SurfacePure,
          modifier = Modifier.size(20.dp)
        )
        if (badgeCount > 0) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .offset(x = 10.dp, y = (-7).dp)
              .clip(CircleShape)
              .background(Color(0xFFEF4444))
              .size(16.dp)
              .testTag("nav_badge_pill_active")
          ) {
            Text(
              text = if (badgeCount > 9) "9+" else "$badgeCount",
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White
            )
          }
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
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = Modifier
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 6.dp)
      .testTag(testTag)
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = TextSubdued,
        modifier = Modifier.size(22.dp)
      )
      if (badgeCount > 0) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .offset(x = 10.dp, y = (-7).dp)
            .clip(CircleShape)
            .background(Color(0xFFEF4444))
            .size(16.dp)
            .testTag("cart_badge_indicator")
        ) {
          Text(
            text = if (badgeCount > 9) "9+" else "$badgeCount",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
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
