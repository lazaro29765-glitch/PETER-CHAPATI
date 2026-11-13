package com.example.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

/**
 * Minimalist, elegant Portal Selector shown after Splash Screen.
 * Allows instant selection between Customer App and Staff/Admin App.
 */
@Composable
fun PortalSelectionScreen(
  onSelectCustomer: () -> Unit,
  onSelectAdmin: () -> Unit,
  onOpenLogin: () -> Unit,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .statusBarsPadding()
      .testTag("portal_selection_screen")
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Header Section
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(top = 16.dp)
      ) {
        Surface(
          shape = CircleShape,
          color = SurfacePure,
          shadowElevation = 3.dp,
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
          modifier = Modifier.size(72.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Image(
              painter = painterResource(id = R.drawable.splash_logo),
              contentDescription = "Peter Chapati Logo",
              modifier = Modifier.size(52.dp)
            )
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
          text = "Peter Chapati",
          fontSize = 26.sp,
          fontWeight = FontWeight.ExtraBold,
          color = TextOnSurface,
          letterSpacing = (-0.5).sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = "Choose your destination portal to get started",
          fontSize = 13.5.sp,
          color = TextSubdued,
          textAlign = TextAlign.Center
        )
      }

      Spacer(modifier = Modifier.height(28.dp))

      // 2 Portal Cards
      Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        // Option 1: Customer App
        PortalCard(
          title = "Customer App",
          subtitle = "Order signature handmade flaky chapati, coconut yellow beans, fresh juices, and reserve dine-in seating.",
          badge = "Browse & Order",
          badgeBg = BrandBlue.copy(alpha = 0.1f),
          badgeText = BrandBlue,
          icon = Icons.Outlined.Storefront,
          buttonText = "Enter as Customer",
          buttonColor = BrandBlue,
          onClick = onSelectCustomer,
          testTag = "select_customer_portal_button"
        )

        // Option 2: Admin App
        PortalCard(
          title = "Staff & Admin Portal",
          subtitle = "Verify incoming mobile money payments, manage the live kitchen queue, take counter orders & scan customer slips.",
          badge = "Operations & Kitchen",
          badgeBg = Color(0xFFD97706).copy(alpha = 0.12f),
          badgeText = Color(0xFFD97706),
          icon = Icons.Outlined.AdminPanelSettings,
          buttonText = "Open Admin App",
          buttonColor = Color(0xFF1E293B),
          onClick = onSelectAdmin,
          testTag = "select_admin_portal_button"
        )
      }

      Spacer(modifier = Modifier.height(28.dp))

      // Footer: Direct Login Link
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable { onOpenLogin() }
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text(
          text = "Have an account with assigned privileges?",
          fontSize = 12.5.sp,
          color = TextSubdued
        )
        Text(
          text = "Sign In",
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Bold,
          color = BrandBlue
        )
      }
    }
  }
}

@Composable
private fun PortalCard(
  title: String,
  subtitle: String,
  badge: String,
  badgeBg: Color,
  badgeText: Color,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  buttonText: String,
  buttonColor: Color,
  onClick: () -> Unit,
  testTag: String
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onClick() }
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = badgeBg,
            modifier = Modifier.size(38.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = icon,
                contentDescription = null,
                tint = badgeText,
                modifier = Modifier.size(20.dp)
              )
            }
          }

          Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = badgeBg
        ) {
          Text(
            text = badge,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = badgeText,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
          )
        }
      }

      Text(
        text = subtitle,
        fontSize = 12.5.sp,
        color = TextSubdued,
        lineHeight = 17.sp
      )

      Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(46.dp)
          .testTag(testTag)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center
        ) {
          Text(
            text = buttonText,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
          Spacer(modifier = Modifier.width(6.dp))
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
          )
        }
      }
    }
  }
}
