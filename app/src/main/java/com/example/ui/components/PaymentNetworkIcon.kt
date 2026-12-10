package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MobilePaymentNetwork
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.HaloPesaOrangeBg
import com.example.ui.theme.MixxYellowBg
import com.example.ui.theme.SurfacePure

data class PaymentBrandVisuals(
  @param:DrawableRes val logoRes: Int,
  val backgroundColor: Color,
  val hasLightBorder: Boolean
)

fun paymentBrandVisuals(network: MobilePaymentNetwork): PaymentBrandVisuals {
  return when (network) {
    MobilePaymentNetwork.MIXX_BY_YAS -> PaymentBrandVisuals(
      logoRes = R.drawable.ic_payment_mixx_by_yas,
      backgroundColor = MixxYellowBg,
      hasLightBorder = false
    )
    MobilePaymentNetwork.MPESA -> PaymentBrandVisuals(
      logoRes = R.drawable.ic_payment_mpesa,
      backgroundColor = SurfacePure,
      hasLightBorder = true
    )
    MobilePaymentNetwork.HALOPESA -> PaymentBrandVisuals(
      logoRes = R.drawable.ic_payment_halopesa,
      backgroundColor = HaloPesaOrangeBg,
      hasLightBorder = false
    )
    MobilePaymentNetwork.AIRTEL_MONEY -> PaymentBrandVisuals(
      logoRes = R.drawable.ic_payment_airtel_money,
      backgroundColor = SurfacePure,
      hasLightBorder = true
    )
  }
}

/**
 * Renders the official brand logo icon for a Tanzanian mobile money network.
 */
@Composable
fun PaymentNetworkIcon(
  network: MobilePaymentNetwork,
  size: Dp = 36.dp,
  modifier: Modifier = Modifier
) {
  val visuals = paymentBrandVisuals(network)
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = visuals.backgroundColor,
    border = if (visuals.hasLightBorder) BorderStroke(0.5.dp, BorderMuted.copy(alpha = 0.6f)) else null,
    modifier = modifier.size(size)
  ) {
    Image(
      painter = painterResource(id = visuals.logoRes),
      contentDescription = "${network.displayName} logo",
      contentScale = ContentScale.Fit,
      modifier = Modifier
        .fillMaxSize()
        .padding(2.dp)
    )
  }
}

/**
 * Prominent rectangular brand logo tile for Cart payment option selection (logo-only, no text labels).
 */
@Composable
fun CartPaymentOptionLogo(
  network: MobilePaymentNetwork,
  modifier: Modifier = Modifier
) {
  val visuals = paymentBrandVisuals(network)
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxWidth()
      .height(68.dp)
      .background(visuals.backgroundColor)
      .padding(horizontal = 12.dp, vertical = 8.dp)
  ) {
    Image(
      painter = painterResource(id = visuals.logoRes),
      contentDescription = "${network.displayName} logo",
      contentScale = ContentScale.Fit,
      modifier = Modifier.fillMaxSize()
    )
  }
}

/**
 * Compact rounded logo tile used inside the Checkout payment method rows (logo-only, no text labels).
 */
@Composable
fun CheckoutPaymentLogoTile(
  network: MobilePaymentNetwork,
  modifier: Modifier = Modifier
) {
  val visuals = paymentBrandVisuals(network)
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = visuals.backgroundColor,
    border = if (visuals.hasLightBorder) BorderStroke(1.dp, BorderMuted.copy(alpha = 0.7f)) else null,
    modifier = modifier.size(width = 104.dp, height = 42.dp)
  ) {
    Image(
      painter = painterResource(id = visuals.logoRes),
      contentDescription = "${network.displayName} logo",
      contentScale = ContentScale.Fit,
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 8.dp, vertical = 5.dp)
    )
  }
}
