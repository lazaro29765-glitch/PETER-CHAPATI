package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MobilePaymentNetwork
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.MixxYellowBg
import com.example.ui.theme.SurfacePure

/**
 * Renders the dedicated drawable icon for a Tanzanian mobile money network.
 */
@Composable
fun PaymentNetworkIcon(
  network: MobilePaymentNetwork,
  size: Dp = 36.dp,
  modifier: Modifier = Modifier
) {
  when (network) {
    MobilePaymentNetwork.MIXX_BY_YAS -> {
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = MixxYellowBg,
        modifier = modifier.size(size)
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_payment_mixx_by_yas),
          contentDescription = "${network.displayName} logo",
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .fillMaxSize()
            .padding(2.dp)
        )
      }
    }

    MobilePaymentNetwork.MPESA -> {
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = SurfacePure,
        border = BorderStroke(0.5.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = modifier.size(size)
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_payment_mpesa),
          contentDescription = "${network.displayName} logo",
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .fillMaxSize()
            .padding(2.dp)
        )
      }
    }

    MobilePaymentNetwork.HALOPESA -> {
      Image(
        painter = painterResource(id = R.drawable.ic_network_halopesa),
        contentDescription = "${network.displayName} icon",
        contentScale = ContentScale.Crop,
        modifier = modifier
          .size(size)
          .clip(CircleShape)
      )
    }

    MobilePaymentNetwork.AIRTEL_MONEY -> {
      Image(
        painter = painterResource(id = R.drawable.ic_network_airtel_money),
        contentDescription = "${network.displayName} icon",
        contentScale = ContentScale.Crop,
        modifier = modifier
          .size(size)
          .clip(CircleShape)
      )
    }
  }
}

/**
 * Prominent rectangular brand logo card for Cart payment option selection (Mixx by Yas and M-Pesa).
 */
@Composable
fun CartPaymentOptionLogo(
  network: MobilePaymentNetwork,
  modifier: Modifier = Modifier
) {
  val (logoRes, bgColor, hasLightBorder) = when (network) {
    MobilePaymentNetwork.MIXX_BY_YAS -> Triple(R.drawable.ic_payment_mixx_by_yas, MixxYellowBg, false)
    MobilePaymentNetwork.MPESA -> Triple(R.drawable.ic_payment_mpesa, SurfacePure, true)
    MobilePaymentNetwork.HALOPESA -> Triple(R.drawable.ic_network_halopesa, SurfacePure, true)
    MobilePaymentNetwork.AIRTEL_MONEY -> Triple(R.drawable.ic_network_airtel_money, SurfacePure, true)
  }

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = bgColor,
    border = if (hasLightBorder) BorderStroke(0.75.dp, BorderMuted.copy(alpha = 0.55f)) else null,
    modifier = modifier
      .fillMaxWidth()
      .height(52.dp)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .fillMaxSize()
        .background(bgColor)
        .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
      Image(
        painter = painterResource(id = logoRes),
        contentDescription = "${network.displayName} logo",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
      )
    }
  }
}

