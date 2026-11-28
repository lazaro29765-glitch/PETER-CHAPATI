package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MobilePaymentNetwork

/**
 * Renders the dedicated drawable icon for a Tanzanian mobile money network.
 */
@Composable
fun PaymentNetworkIcon(
  network: MobilePaymentNetwork,
  size: Dp = 36.dp,
  modifier: Modifier = Modifier
) {
  val iconRes = when (network) {
    MobilePaymentNetwork.MIXX_BY_YAS -> R.drawable.ic_network_mixx_by_yas
    MobilePaymentNetwork.HALOPESA -> R.drawable.ic_network_halopesa
    MobilePaymentNetwork.MPESA -> R.drawable.ic_network_mpesa
    MobilePaymentNetwork.AIRTEL_MONEY -> R.drawable.ic_network_airtel_money
  }

  Image(
    painter = painterResource(id = iconRes),
    contentDescription = "${network.displayName} icon",
    contentScale = ContentScale.Crop,
    modifier = modifier
      .size(size)
      .clip(CircleShape)
  )
}
