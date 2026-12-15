package com.example.ui.product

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TakeoutDining
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.ProductServingUnit
import com.example.model.CartItem
import com.example.ui.components.AppPullToRefreshBox
import com.example.ui.components.LocalCartFlyController
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ServingPreference {
  DINE_IN,
  TAKEAWAY
}

data class JuiceFlavor(
  val id: String,
  val name: String,
  val description: String,
  val price: Int
)

@Composable
fun ProductDetailScreen(
  productId: String,
  onBack: () -> Unit,
  onAddToCart: (CartItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val liveMenuItems by com.example.data.MenuRepository.menuItemsFlow.collectAsState()
  val matchedMenuItem = remember(productId, liveMenuItems) {
    liveMenuItems.find { it.id.equals(productId, ignoreCase = true) }
  }

  var quantity by remember(productId) {
    mutableIntStateOf(if (productId in listOf("chapati", "beans", "milk")) 6 else 1)
  }
  var servingPreference by remember(productId) { mutableStateOf(ServingPreference.DINE_IN) }

  // Specific flavors for juice (Mango, Passion, Avocado at TZS 1,000)
  val juiceFlavors = remember {
    listOf(
      JuiceFlavor("mango", "Mango", "Sweet, velvety Dodo mango nectar", 1000),
      JuiceFlavor("passion", "Passion", "Zesty, refreshing passion fruit nectar", 1000),
      JuiceFlavor("avocado", "Avocado", "Thick & creamy avocado with a hint of lime", 1000)
    )
  }
  var selectedFlavor by remember(productId) { mutableStateOf(juiceFlavors[0]) }

  val isJuice = productId == "juice"

  val title = when {
    productId == "beans" && (matchedMenuItem == null || matchedMenuItem.name == "Beans") -> "Beans /Maharage"
    matchedMenuItem != null -> matchedMenuItem.name
    productId == "chapati" -> "Chapati"
    productId == "milk" -> "Hot milk"
    productId == "juice" -> "Fresh Juice"
    productId == "maini" -> "Maini Roast"
    else -> "Product"
  }

  val resolvedUnit = remember(
    productId,
    title,
    matchedMenuItem?.name,
    matchedMenuItem?.subtitle,
    matchedMenuItem?.servingUnit
  ) {
    ProductServingUnit.resolve(
      productId = productId,
      name = matchedMenuItem?.name ?: title,
      subtitle = matchedMenuItem?.subtitle.orEmpty(),
      explicitServingUnit = matchedMenuItem?.servingUnit
    )
  }

  val unitLabel = resolvedUnit.unitSuffix

  val basePrice = matchedMenuItem?.priceTzs ?: when (productId) {
    "chapati" -> 600
    "beans" -> 500
    "milk" -> 1000
    "juice" -> 1000
    "maini" -> 1500
    else -> 600
  }

  val description = matchedMenuItem?.subtitle?.takeIf { it.isNotBlank() } ?: when (productId) {
    "chapati" -> "Get your soft hot served chapati"
    "beans" -> "Get your delicious bowl of beans"
    "milk" -> "have fresh hot milk."
    "juice" -> "100% natural, freshly squeezed and blended tropical juices"
    "maini" -> "Tender pan-roasted liver cooked with fresh onions, sweet peppers and rich Swahili spices."
    else -> "Delicious authentic freshly made meal"
  }

  val heroImageRes = matchedMenuItem?.imageRes ?: when (productId) {
    "chapati" -> R.drawable.food_chapati
    "beans" -> R.drawable.food_beans
    "milk" -> R.drawable.cat_milk
    "juice" -> R.drawable.cat_juice
    "maini" -> R.drawable.cat_maini
    else -> R.drawable.food_chapati
  }
  val heroImageUrl = matchedMenuItem?.imageUrl

  val context = androidx.compose.ui.platform.LocalContext.current
  val localView = LocalView.current
  val cartFlyController = LocalCartFlyController.current
  var heroImageCoords by remember(productId) { mutableStateOf<LayoutCoordinates?>(null) }
  val coroutineScope = rememberCoroutineScope()
  var isRefreshing by remember { mutableStateOf(false) }
  val totalPrice = basePrice * quantity

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .testTag("product_detail_screen_$productId")
  ) {
    AppPullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = {
        if (isRefreshing) return@AppPullToRefreshBox
        isRefreshing = true
        coroutineScope.launch {
          val startMs = System.currentTimeMillis()
          try {
            com.example.data.MenuRepository.refreshMenuFromFirestore(context, force = true)
            val elapsed = System.currentTimeMillis() - startMs
            if (elapsed < 380L) delay(380L - elapsed)
          } finally {
            isRefreshing = false
          }
        }
      },
      indicatorModifier = Modifier.statusBarsPadding(),
      testTag = "product_detail_pull_to_refresh",
      modifier = Modifier.fillMaxSize()
    ) {
    val detailScrollState = rememberScrollState()
    ScrollRevealContainer(scrollState = detailScrollState) { viewportModifier ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .then(viewportModifier)
        .verticalScroll(detailScrollState)
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(bottom = 112.dp) // Clearance for fixed bottom checkout bar
    ) {
      // 1. Top Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 0)
          .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = SurfacePure,
            shadowElevation = 2.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier.size(40.dp)
          ) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.fillMaxSize().testTag("product_back_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Go back",
                tint = TextOnSurface,
                modifier = Modifier.size(20.dp)
              )
            }
          }

          Text(
            text = "Product",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        Surface(
          shape = CircleShape,
          color = SurfacePure,
          shadowElevation = 2.dp,
          border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
          modifier = Modifier.size(40.dp)
        ) {
          IconButton(
            onClick = {
              val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                putExtra(
                  android.content.Intent.EXTRA_TEXT,
                  "Order delicious $title from Peter Chapati! Fresh, flaky flatbreads and rich dishes prepared warm."
                )
                type = "text/plain"
              }
              context.startActivity(android.content.Intent.createChooser(sendIntent, "Share $title"))
            },
            modifier = Modifier.fillMaxSize().testTag("product_share_button")
          ) {
            Icon(
              imageVector = Icons.Default.Share,
              contentDescription = "Share",
              tint = TextOnSurface,
              modifier = Modifier.size(19.dp)
            )
          }
        }
      }

      // 2. Hero Image Container with Overlays
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1)
          .padding(horizontal = 20.dp, vertical = 8.dp)
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(if (isJuice) 224.dp else 256.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(SecondaryContainer)
            .onGloballyPositioned { coords ->
              heroImageCoords = coords
            }
        ) {
          com.example.ui.components.MenuFoodImage(
            imageRes = heroImageRes,
            imageUrl = heroImageUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )

          // Top Left Badge
          if (isJuice) {
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = SurfacePure.copy(alpha = 0.92f),
              shadowElevation = 2.dp,
              modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = Icons.Default.Eco,
                  contentDescription = null,
                  tint = Color(0xFF073E26),
                  modifier = Modifier.size(16.dp)
                )
                Text(
                  text = "100% Fresh Blended",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = TextOnSurface
                )
              }
            }

            // Top Right Rating
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = SurfacePure.copy(alpha = 0.92f),
              shadowElevation = 2.dp,
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Text(text = "★", fontSize = 13.sp, color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)
                Text(text = "4.9", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextOnSurface)
                Text(text = "(240+)", fontSize = 10.sp, color = TextSubdued)
              }
            }

            // Bottom Left Badge
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = SurfacePure.copy(alpha = 0.85f),
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
            ) {
              Text(
                text = "Chilled & Pure",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextOnSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
              )
            }
          } else {
            val isColdDrink = resolvedUnit == ProductServingUnit.GLASS || resolvedUnit == ProductServingUnit.BOTTLE
            val badgeText = resolvedUnit.defaultBadgeText
            Surface(
              shape = RoundedCornerShape(9999.dp),
              color = SurfacePure.copy(alpha = 0.95f),
              shadowElevation = 2.dp,
              modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  imageVector = if (isColdDrink) Icons.Default.Eco else Icons.Default.LocalFireDepartment,
                  contentDescription = null,
                  tint = if (isColdDrink) Color(0xFF073E26) else Color(0xFFEA580C),
                  modifier = Modifier.size(16.dp)
                )
                Text(
                  text = badgeText,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = Color(0xFF073E26),
                  modifier = Modifier.testTag("product_hero_badge_text")
                )
              }
            }

            if (productId == "milk") {
              Surface(
                shape = RoundedCornerShape(9999.dp),
                color = SurfacePure.copy(alpha = 0.95f),
                shadowElevation = 2.dp,
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .padding(12.dp)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Text(text = "★", fontSize = 13.sp, color = Color(0xFFF59E0B), fontWeight = FontWeight.Bold)
                  Text(text = "4.9", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextOnSurface)
                  Text(text = "(128)", fontSize = 10.sp, color = TextSubdued)
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      // 3. Primary Detail Content
      if (isJuice) {
        // JUICE: Choose Flavor List
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(
            text = "Choose Flavor",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            modifier = Modifier
              .staggeredEntrance(index = 2)
              .padding(start = 2.dp, bottom = 2.dp)
          )

          juiceFlavors.forEachIndexed { flavorIdx, flavor ->
            val isSelected = selectedFlavor.id == flavor.id
            Surface(
              onClick = { selectedFlavor = flavor },
              shape = RoundedCornerShape(18.dp),
              color = if (isSelected) Color(0xFF073E26).copy(alpha = 0.05f) else SurfacePure,
              shadowElevation = if (isSelected) 0.dp else 1.dp,
              border = androidx.compose.foundation.BorderStroke(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) Color(0xFF073E26) else BorderMuted.copy(alpha = 0.5f)
              ),
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(index = 3 + flavorIdx)
                .testTag("flavor_${flavor.id}")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  // Custom Radio Check Icon
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                      .size(22.dp)
                      .clip(CircleShape)
                      .background(if (isSelected) Color(0xFF073E26) else Color(0xFFECEFE8))
                  ) {
                    if (isSelected) {
                      Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = SurfacePure,
                        modifier = Modifier.size(14.dp)
                      )
                    }
                  }

                  Column {
                    Text(
                      text = flavor.name,
                      fontSize = 15.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = TextOnSurface
                    )
                    Text(
                      text = flavor.description,
                      fontSize = 12.sp,
                      color = TextSubdued,
                      modifier = Modifier.padding(top = 2.dp)
                    )
                  }
                }

                Text(
                  text = "TZS ${formatNumber(basePrice)}",
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextOnSurface
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(4.dp))

          // Quantity Row Card
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurfacePure,
            shadowElevation = 1.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = 3 + juiceFlavors.size)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column {
                Text(
                  text = "Quantity",
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextOnSurface
                )
                Text(
                  text = "Standard glass portion",
                  fontSize = 12.sp,
                  color = TextSubdued,
                  modifier = Modifier.padding(top = 2.dp)
                )
              }

              // Stepper
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                  .clip(RoundedCornerShape(9999.dp))
                  .background(Color(0xFFF2F5EE))
                  .padding(4.dp)
              ) {
                Surface(
                  onClick = { if (quantity > 1) quantity-- },
                  shape = CircleShape,
                  color = SurfacePure,
                  shadowElevation = 1.dp,
                  modifier = Modifier.size(36.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = Icons.Default.Remove, contentDescription = "Decrease", tint = TextOnSurface, modifier = Modifier.size(16.dp))
                  }
                }

                Text(
                  text = "$quantity",
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Bold,
                  color = TextOnSurface,
                  modifier = Modifier.width(20.dp),
                  textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )

                Surface(
                  onClick = { quantity++ },
                  shape = CircleShape,
                  color = BrandBlue,
                  shadowElevation = 1.dp,
                  modifier = Modifier.size(36.dp)
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Increase", tint = SurfacePure, modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          }
        }
      } else {
        // CHAPATI / BEANS / MILK Details
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          // Card 1: Title, Price, Description, Quantity
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfacePure,
            shadowElevation = 2.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = 2)
          ) {
            Column(modifier = Modifier.padding(18.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
              ) {
                Text(
                  text = title,
                  fontSize = 24.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = TextOnSurface
                )

                Column(horizontalAlignment = Alignment.End) {
                  Text(
                    text = "TZS ${formatNumber(basePrice)}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF073E26)
                  )
                  Text(
                    text = unitLabel,
                    fontSize = 11.sp,
                    color = TextSubdued,
                    modifier = Modifier.testTag("product_unit_label")
                  )
                }
              }

              Text(
                text = description,
                fontSize = 14.sp,
                color = TextSubdued,
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
              )

              // Divider
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(1.dp)
                  .background(BorderMuted.copy(alpha = 0.4f))
              )

              Spacer(modifier = Modifier.height(14.dp))

              // Quantity Stepper Row
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column {
                  Text(
                    text = "Quantity",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextOnSurface
                  )
                  Text(
                    text = resolvedUnit.quantityHint,
                    fontSize = 12.sp,
                    color = TextSubdued,
                    modifier = Modifier.testTag("product_quantity_hint")
                  )
                }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier
                    .clip(RoundedCornerShape(9999.dp))
                    .background(SecondaryContainer.copy(alpha = 0.8f))
                    .padding(4.dp)
                ) {
                  Surface(
                    onClick = { if (quantity > 1) quantity-- },
                    shape = CircleShape,
                    color = SurfacePure,
                    shadowElevation = 1.dp,
                    modifier = Modifier.size(36.dp)
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(imageVector = Icons.Default.Remove, contentDescription = "Decrease", tint = TextOnSurface, modifier = Modifier.size(16.dp))
                    }
                  }

                  Text(
                    text = "$quantity",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextOnSurface,
                    modifier = Modifier.width(26.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                  )

                  Surface(
                    onClick = { quantity++ },
                    shape = CircleShape,
                    color = SurfacePure,
                    shadowElevation = 1.dp,
                    modifier = Modifier.size(36.dp)
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(imageVector = Icons.Default.Add, contentDescription = "Increase", tint = TextOnSurface, modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            }
          }

          // Card 2: Serving Preference Segment
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = SurfacePure,
            shadowElevation = 2.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = 3)
          ) {
            Column(modifier = Modifier.padding(18.dp)) {
              Text(
                text = "Serving Preference",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextOnSurface,
                modifier = Modifier.padding(bottom = 12.dp)
              )

              // 2-Column Segmented Choice
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .background(SecondaryContainer)
                  .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                // Dine-in Option
                val isDineIn = servingPreference == ServingPreference.DINE_IN
                Surface(
                  onClick = { servingPreference = ServingPreference.DINE_IN },
                  shape = RoundedCornerShape(12.dp),
                  color = if (isDineIn) SurfacePure else Color.Transparent,
                  shadowElevation = if (isDineIn) 2.dp else 0.dp,
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("serving_option_dine_in")
                ) {
                  Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Icon(
                      imageVector = Icons.Default.Restaurant,
                      contentDescription = null,
                      tint = if (isDineIn) Color(0xFF073E26) else TextSubdued,
                      modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = resolvedUnit.servedLabel,
                      fontSize = 12.sp,
                      fontWeight = if (isDineIn) FontWeight.SemiBold else FontWeight.Medium,
                      color = if (isDineIn) TextOnSurface else TextSubdued
                    )
                  }
                }

                // Takeaway Option
                val isTakeaway = servingPreference == ServingPreference.TAKEAWAY
                Surface(
                  onClick = { servingPreference = ServingPreference.TAKEAWAY },
                  shape = RoundedCornerShape(12.dp),
                  color = if (isTakeaway) SurfacePure else Color.Transparent,
                  shadowElevation = if (isTakeaway) 2.dp else 0.dp,
                  modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("serving_option_takeaway")
                ) {
                  Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Icon(
                      imageVector = Icons.Default.TakeoutDining,
                      contentDescription = null,
                      tint = if (isTakeaway) Color(0xFF073E26) else TextSubdued,
                      modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = resolvedUnit.takeawayLabel,
                      fontSize = 12.sp,
                      fontWeight = if (isTakeaway) FontWeight.SemiBold else FontWeight.Medium,
                      color = if (isTakeaway) TextOnSurface else TextSubdued
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
    }
    }

    // Fixed Bottom Checkout Bar
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = SurfacePure.copy(alpha = 0.96f),
      shadowElevation = 14.dp,
      border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(bottom = 12.dp, start = 16.dp, end = 16.dp)
        .fillMaxWidth()
        .staggeredEntrance(index = if (isJuice) 4 + juiceFlavors.size else 4)
        .testTag("product_bottom_bar")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = if (isJuice) "TOTAL AMOUNT" else "TOTAL PRICE",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = TextSubdued,
            letterSpacing = 1.sp
          )
          Text(
            text = "TZS ${formatNumber(totalPrice)}",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextOnSurface
          )
        }

        Surface(
          onClick = {
            val isServedBowl = productId == "beans" || productId == "maini" || resolvedUnit.isBowl
            val optionStr = if (isJuice) {
              selectedFlavor.name
            } else if (isServedBowl) {
              if (servingPreference == ServingPreference.DINE_IN) "Served" else "Packaged"
            } else {
              null
            }

            val finalId = if (isJuice) {
              "juice_${selectedFlavor.id}"
            } else if (isServedBowl) {
              "${productId}_${if (servingPreference == ServingPreference.DINE_IN) "served" else "packaged"}"
            } else {
              productId
            }

            val finalTitle = if (isJuice) {
              "Fresh Juice (${selectedFlavor.name})"
            } else if (productId == "beans") {
              "Beans (${if (servingPreference == ServingPreference.DINE_IN) "Served" else "Packaged"})"
            } else if (isServedBowl) {
              "$title (${if (servingPreference == ServingPreference.DINE_IN) "Served" else "Packaged"})"
            } else {
              title
            }

            val heroStartRect = cartFlyController?.captureRectInOverlay(heroImageCoords, localView)
            cartFlyController?.launchFly(
              imageRes = heroImageRes,
              imageUrl = heroImageUrl,
              contentDescription = title,
              startRectInOverlay = heroStartRect,
              startCornerRadius = 26.dp
            )

            onAddToCart(
              CartItem(
                id = finalId,
                menuItemCode = productId,
                name = finalTitle,
                description = if (isJuice) selectedFlavor.description else description,
                unitPrice = basePrice,
                quantity = quantity,
                imageRes = heroImageRes,
                selectedOption = optionStr,
                imageUrl = heroImageUrl
              )
            )
            onBack()
          },
          shape = RoundedCornerShape(9999.dp),
          color = BrandBlue,
          shadowElevation = 4.dp,
          modifier = Modifier.testTag("add_to_cart_cta")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Default.ShoppingBag,
              contentDescription = null,
              tint = SurfacePure,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = if (isJuice) "Add to Order" else "Add to cart",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = SurfacePure
            )
          }
        }
      }
    }
  }
}

private fun formatNumber(number: Int): String = FormatUtils.formatNumber(number)
