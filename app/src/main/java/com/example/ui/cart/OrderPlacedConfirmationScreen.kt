package com.example.ui.cart

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.R
import com.example.model.ActiveOrder
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

@Composable
fun OrderPlacedConfirmationScreen(
  order: ActiveOrder,
  onCheckProgress: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onCheckProgress)

  val context = LocalContext.current
  val reduceMotion = remember(context) { isReducedMotionEnabled(context) }

  val composition by rememberLottieComposition(
    LottieCompositionSpec.RawRes(R.raw.order_placed_success)
  )
  val animatedProgress by animateLottieCompositionAsState(
    composition = composition,
    iterations = 1,
    isPlaying = !reduceMotion
  )
  val displayProgress = if (reduceMotion) 1f else animatedProgress

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(horizontal = 28.dp)
      .testTag("order_placed_screen_root")
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier
        .widthIn(max = 420.dp)
        .fillMaxWidth()
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(210.dp)
          .semantics { contentDescription = "Order placed animation" }
          .testTag("order_placed_lottie_animation")
      ) {
        LottieAnimation(
          composition = composition,
          progress = { displayProgress },
          modifier = Modifier.fillMaxSize()
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      Text(
        text = "Order placed",
        fontSize = 26.sp,
        fontWeight = FontWeight.ExtraBold,
        color = TextOnSurface,
        textAlign = TextAlign.Center,
        letterSpacing = (-0.5).sp,
        modifier = Modifier.testTag("order_placed_title")
      )

      if (order.orderNumber.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = order.orderNumber,
          fontSize = 13.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextSubdued,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("order_placed_order_number")
        )
      }

      Spacer(modifier = Modifier.height(28.dp))

      Button(
        onClick = onCheckProgress,
        shape = RoundedCornerShape(9999.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
        modifier = Modifier
          .widthIn(min = 168.dp)
          .heightIn(min = 48.dp)
          .testTag("order_placed_check_progress_button")
      ) {
        Text(
          text = "Check Progress",
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = SurfacePure
        )
      }
    }
  }
}
