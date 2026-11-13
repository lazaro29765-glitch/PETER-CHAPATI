package com.example.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CategoryChipBg
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued

enum class OrderMode {
  DELIVERY,
  PICKUP
}

enum class NavigationTab {
  HOME,
  ORDERS,
  CART,
  ACCOUNT
}

data class CategoryItem(
  val id: String,
  val name: String,
  val imageRes: Int,
  val isBold: Boolean = false
)

data class MenuItem(
  val id: String,
  val name: String,
  val subtitle: String,
  val priceTzs: Int,
  val imageRes: Int
)

@Composable
fun HomeScreen(
  selectedNavTab: NavigationTab = NavigationTab.HOME,
  onNavigateTab: (NavigationTab) -> Unit = {},
  onAddItemToCart: (MenuItem) -> Unit = {},
  onSelectCategory: (String) -> Unit = {},
  currentLocationAddress: String = "Prinsengracht 512, Dar es Salaam",
  onRefreshLocation: () -> Unit = {},
  onUpdateLocation: (String) -> Unit = {},
  cartItemCount: Int = 0,
  userName: String = "Valued Customer",
  isLoggedIn: Boolean = false,
  activeOrder: com.example.model.ActiveOrder? = null,
  activeOrders: List<com.example.model.ActiveOrder> = emptyList(),
  modifier: Modifier = Modifier,
) {
  val currentActiveOrders = remember(activeOrders, activeOrder) {
    if (activeOrders.isNotEmpty()) activeOrders
    else if (activeOrder != null) listOf(activeOrder)
    else emptyList()
  }

  var showLocationPicker by remember { mutableStateOf(false) }
  var showNotificationsDialog by remember { mutableStateOf(false) }
  var showSearchDialog by remember { mutableStateOf(false) }
  var toastMessage by remember { mutableStateOf<String?>(null) }

  val context = androidx.compose.ui.platform.LocalContext.current
  val categories = remember { com.example.data.MenuRepository.getCategories() }
  var menuItems by remember { mutableStateOf<List<MenuItem>>(com.example.data.MenuRepository.getSignatureKitchenMenu()) }
  var isLoadingMenu by remember { mutableStateOf(false) }
  var menuError by remember { mutableStateOf<String?>(null) }
  var retryMenuTrigger by remember { mutableIntStateOf(0) }

  LaunchedEffect(retryMenuTrigger) {
    isLoadingMenu = menuItems.isEmpty()
    val result = com.example.data.MenuRepository.refreshMenuFromFirestore(context)
    if (result.isSuccess) {
      val items = result.getOrNull().orEmpty()
      if (items.isNotEmpty()) {
        menuItems = items
        menuError = null
      }
    } else if (menuItems.isEmpty()) {
      menuError = result.exceptionOrNull()?.localizedMessage ?: "Failed to load menu from Cloud Firestore."
    }
    isLoadingMenu = false
  }

  val promoBanners = remember {
    listOf(
      PromoBannerItem(
        id = "banner_chapati",
        title = "Tired of long wait line ?",
        subtitle = "Order early at any time to have your meal prepared without delay.",
        imageRes = R.drawable.food_chapati,
        targetItemId = "chapati"
      ),
      PromoBannerItem(
        id = "banner_delivery",
        title = "Delivered to Your Doorstep",
        subtitle = "Hot & fresh meals delivered swiftly to your home or office in Dar es Salaam.",
        imageRes = R.drawable.banner_delivery,
        targetItemId = "chapati"
      ),
      PromoBannerItem(
        id = "banner_maini",
        title = "New Menu: Maini Roast!",
        subtitle = "Tender pan-roasted spiced liver cooked with fresh onions & peppers.",
        imageRes = R.drawable.banner_maini,
        targetItemId = "maini"
      )
    )
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .testTag("home_screen_root")
  ) {
    // Main Scrollable Body
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .statusBarsPadding()
        .padding(bottom = 110.dp) // Clearance for floating navigation bar
    ) {
      // 1. TOP HEADER & PROFILE (Clean, well-arranged, no delivery/pickup bar)
      HomeTopHeader(
        currentLocation = currentLocationAddress,
        userName = userName,
        isLoggedIn = isLoggedIn,
        onOpenLocationPicker = { showLocationPicker = true },
        onOpenNotifications = { showNotificationsDialog = true },
        onOpenSearch = { showSearchDialog = true },
        onProfileClick = { onNavigateTab(NavigationTab.ACCOUNT) }
      )

      Spacer(modifier = Modifier.height(16.dp))

      // 2. EQUALLY SPACED CATEGORIES (Chapati, Beans, Juice, Milk, Livers)
      CategoriesRow(
        categories = categories,
        onSelectCategory = onSelectCategory
      )

      Spacer(modifier = Modifier.height(20.dp))

      // 3. FEATURED PROMO BANNER CAROUSEL (3 Banners, changes every 3s, swipeable, pure blue, white Order Now button)
      PromoBannerCarousel(
        banners = promoBanners,
        onOrderNowClick = { banner ->
          val targetItem = menuItems.find { it.id == banner.targetItemId } ?: menuItems.firstOrNull()
          if (targetItem != null) {
            onAddItemToCart(targetItem)
            onNavigateTab(NavigationTab.CART)
          } else {
            toastMessage = "Connecting to database menu..."
          }
        }
      )

      Spacer(modifier = Modifier.height(24.dp))

      // 4. SIGNATURE KITCHEN MENU SECTION (Real Supabase Menu with Error & Retry)
      MenuSection(
        menuItems = menuItems,
        isLoading = isLoadingMenu,
        errorMessage = menuError,
        onRetry = { retryMenuTrigger++ },
        onAddItem = {
          onAddItemToCart(it)
          toastMessage = "Added ${it.name} to cart"
        },
        onSelectItem = { itemId ->
          onSelectCategory(itemId)
        }
      )

      Spacer(modifier = Modifier.height(20.dp))
    }

    // Quick Toast Notification
    if (toastMessage != null) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF1E293B),
        shadowElevation = 8.dp,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .statusBarsPadding()
          .padding(top = 16.dp)
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(text = "✓", color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
          Text(text = toastMessage!!, color = SurfacePure, fontSize = 13.sp, fontWeight = FontWeight.Medium)
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = "✕",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp,
            modifier = Modifier.clickable { toastMessage = null }
          )
        }
      }
    }

    // Location Picker Dialog
    if (showLocationPicker) {
      LocationPickerDialog(
        currentLocation = currentLocationAddress,
        onDismiss = { showLocationPicker = false },
        onUseGps = {
          onRefreshLocation()
          toastMessage = "Detecting current location..."
          showLocationPicker = false
        },
        onSelectAddress = {
          onUpdateLocation(it)
          showLocationPicker = false
        }
      )
    }

    // Notifications Dialog with genuine active order telemetry
    if (showNotificationsDialog) {
      NotificationsDialog(
        currentLocation = currentLocationAddress,
        activeOrders = currentActiveOrders,
        activeOrder = currentActiveOrders.firstOrNull(),
        onDismiss = { showNotificationsDialog = false },
        onViewOrders = {
          showNotificationsDialog = false
          onNavigateTab(NavigationTab.ORDERS)
        }
      )
    }

    // Search Dialog
    if (showSearchDialog) {
      SearchFoodDialog(
        onDismiss = { showSearchDialog = false },
        onSelectItem = { itemId ->
          showSearchDialog = false
          onSelectCategory(itemId)
        },
        onAddToCart = { item ->
          onAddItemToCart(item)
          toastMessage = "Added ${item.name} to cart"
        }
      )
    }

    // 5. FLOATING DOCKED BOTTOM NAVIGATION BAR WITH REARRANGED ORDER & DYNAMIC BADGE
    com.example.ui.components.AppFloatingBottomBar(
      selectedTab = selectedNavTab,
      onSelectTab = onNavigateTab,
      cartItemCount = cartItemCount,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 12.dp)
    )
  }
}

@Composable
fun HomeTopHeader(
  currentLocation: String = "Prinsengracht 512, Dar es Salaam",
  userName: String = "Valued Customer",
  isLoggedIn: Boolean = false,
  onOpenLocationPicker: () -> Unit = {},
  onOpenNotifications: () -> Unit = {},
  onOpenSearch: () -> Unit = {},
  onProfileClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = androidx.compose.ui.platform.LocalContext.current

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 6.dp)
  ) {
    // 1. Top row: Profile & Greeting on left, Admin + Search & Notification icons on right
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable { onProfileClick() }
          .testTag("profile_header_card")
      ) {
        Image(
          painter = painterResource(id = R.drawable.user_avatar),
          contentDescription = "Profile avatar",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
        )

        Column {
          Text(
            text = if (isLoggedIn) "Welcome Back" else "Welcome",
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = TextSubdued,
            lineHeight = 14.sp
          )
          Text(
            text = if (isLoggedIn && userName.isNotBlank()) "Hello, $userName" else "Peter Chapati",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      // Action Buttons (Admin Switcher, Search & Notifications)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = BrandBlue.copy(alpha = 0.1f),
          border = androidx.compose.foundation.BorderStroke(1.dp, BrandBlue.copy(alpha = 0.3f)),
          modifier = Modifier
            .clickable {
              val intent = android.content.Intent(context, com.example.AdminActivity::class.java)
              context.startActivity(intent)
            }
            .testTag("admin_shortcut_header_button")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
          ) {
            Icon(
              imageVector = Icons.Default.VerifiedUser,
              contentDescription = "Admin",
              tint = BrandBlue,
              modifier = Modifier.size(13.dp)
            )
            Text(
              text = "ADMIN",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = BrandBlue
            )
          }
        }

        IconButton(
          onClick = { onOpenSearch() },
          modifier = Modifier.size(38.dp).testTag("search_icon_button")
        ) {
          Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "Search",
            tint = TextOnSurface,
            modifier = Modifier.size(20.dp)
          )
        }

        IconButton(
          onClick = { onOpenNotifications() },
          modifier = Modifier.size(38.dp).testTag("notification_button")
        ) {
          Icon(
            imageVector = Icons.Outlined.Notifications,
            contentDescription = "Notifications",
            tint = TextOnSurface,
            modifier = Modifier.size(22.dp)
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // 2. Deliver to location address bar (clean, sleek, clickable card)
    Surface(
      onClick = { onOpenLocationPicker() },
      shape = RoundedCornerShape(14.dp),
      color = SurfacePure,
      shadowElevation = 1.dp,
      border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("location_selector_row")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f)
        ) {
          Column {
            Text(
              text = "Delivering to",
              fontSize = 10.sp,
              fontWeight = FontWeight.Medium,
              color = TextSubdued,
              lineHeight = 12.sp
            )
            Text(
              text = currentLocation,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        Icon(
          imageVector = Icons.Default.ExpandMore,
          contentDescription = "Change location",
          tint = TextSubdued,
          modifier = Modifier.size(20.dp)
        )
      }
    }
  }
}

@Composable
fun CategoriesRow(
  categories: List<CategoryItem>,
  onSelectCategory: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  // Equally spaced across screen with comfortable touch targets for 5 categories (including Livers)
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    categories.forEach { category ->
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
          ) { onSelectCategory(category.id) }
          .testTag("category_${category.id}")
      ) {
        Box(
          modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(CategoryChipBg)
            .border(1.dp, Color.Black.copy(alpha = 0.05f), CircleShape)
        ) {
          Image(
            painter = painterResource(id = category.imageRes),
            contentDescription = category.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        }

        Text(
          text = category.name,
          fontSize = 11.5.sp,
          fontWeight = if (category.isBold) FontWeight.SemiBold else FontWeight.Medium,
          color = TextOnSurface
        )
      }
    }
  }
}

data class PromoBannerItem(
  val id: String,
  val title: String,
  val subtitle: String,
  val imageRes: Int,
  val targetItemId: String
)

@Composable
fun PromoBannerCarousel(
  banners: List<PromoBannerItem>,
  onOrderNowClick: (PromoBannerItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  var currentIndex by remember { mutableIntStateOf(0) }
  var isInteracting by remember { mutableStateOf(false) }

  // Auto-scroll every 3 seconds: all contents move in 1 direction (always sliding to the left)
  LaunchedEffect(banners.size, isInteracting) {
    if (banners.size > 1 && !isInteracting) {
      while (true) {
        delay(3000L)
        currentIndex = (currentIndex + 1) % banners.size
      }
    }
  }

  var dragTotal by remember { mutableFloatStateOf(0f) }

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // 1. THE FIXED BLUE BANNER (Container stays completely stationary in place)
    Box(
      modifier = Modifier
        .padding(horizontal = 20.dp)
        .fillMaxWidth()
        .height(160.dp)
        .clip(RoundedCornerShape(24.dp))
        .background(Color(0xFF1A66FF)) // Pure solid blue interior
        .pointerInput(banners.size) {
          detectHorizontalDragGestures(
            onDragStart = {
              isInteracting = true
              dragTotal = 0f
            },
            onDragEnd = {
              if (dragTotal < -40f) {
                // Swiped left -> move to next banner
                currentIndex = (currentIndex + 1) % banners.size
              } else if (dragTotal > 40f) {
                // Swiped right -> previous banner
                currentIndex = if (currentIndex - 1 < 0) banners.size - 1 else currentIndex - 1
              }
              isInteracting = false
            },
            onDragCancel = {
              isInteracting = false
            },
            onHorizontalDrag = { _, dragAmount ->
              dragTotal += dragAmount
            }
          )
        }
        .testTag("promo_banner_fixed_container")
    ) {
      // 2. CONTENTS CHANGE IN 1 DIRECTION (Always smoothly sliding to the left)
      AnimatedContent(
        targetState = currentIndex,
        transitionSpec = {
          // Slide in from right (+width), slide out to left (-width)
          slideInHorizontally(
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            initialOffsetX = { fullWidth -> fullWidth }
          ) + fadeIn(
            animationSpec = tween(durationMillis = 350)
          ) togetherWith slideOutHorizontally(
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth -> -fullWidth }
          ) + fadeOut(
            animationSpec = tween(durationMillis = 350)
          )
        },
        label = "banner_contents_one_direction_slide"
      ) { targetIndex ->
        val banner = banners[targetIndex % banners.size]
        Box(
          modifier = Modifier
            .fillMaxSize()
            .testTag("promo_banner_${banner.id}")
        ) {
          // Left Content: Title, subtitle, and pure white Order now button
          Column(
            modifier = Modifier
              .align(Alignment.CenterStart)
              .fillMaxWidth(0.63f)
              .padding(start = 20.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
            verticalArrangement = Arrangement.Center
          ) {
            Text(
              text = banner.title,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
              lineHeight = 22.sp,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )

            Text(
              text = banner.subtitle,
              fontSize = 11.sp,
              fontWeight = FontWeight.Normal,
              color = Color.White.copy(alpha = 0.92f),
              lineHeight = 15.sp,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Clean white pill button with bold blue text "Order now"
            Button(
              onClick = { onOrderNowClick(banner) },
              shape = RoundedCornerShape(9999.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color(0xFF1A66FF)
              ),
              elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 3.dp,
                pressedElevation = 6.dp
              ),
              contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
              modifier = Modifier
                .height(36.dp)
                .testTag("order_now_button_${banner.id}")
            ) {
              Text(
                text = "Order now",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1A66FF)
              )
            }
          }

          // Right Content: Circular appetizing image overlapping edge
          Box(
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .offset(x = 18.dp)
              .size(150.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.12f))
          ) {
            Image(
              painter = painterResource(id = banner.imageRes),
              contentDescription = banner.title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize()
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Interactive Page Indicator Dots
    Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      banners.indices.forEach { index ->
        val isSelected = currentIndex == index
        Box(
          modifier = Modifier
            .height(5.dp)
            .width(if (isSelected) 18.dp else 6.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(
              if (isSelected) Color(0xFF1A66FF) else Color(0xFFCBD5E1)
            )
            .clickable { currentIndex = index }
        )
      }
    }
  }
}

@Composable
fun MenuSection(
  menuItems: List<MenuItem>,
  onAddItem: (MenuItem) -> Unit,
  onSelectItem: (String) -> Unit = {},
  isLoading: Boolean = false,
  errorMessage: String? = null,
  onRetry: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(bottom = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Signature Kitchen Menu",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface
      )
      if (menuItems.isNotEmpty()) {
        Text(
          text = "${menuItems.size} items",
          fontSize = 12.sp,
          color = TextSubdued,
          fontWeight = FontWeight.Medium
        )
      }
    }

    if (isLoading) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 12.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          androidx.compose.material3.CircularProgressIndicator(
            color = BrandBlue,
            modifier = Modifier.size(36.dp)
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = "Connecting to PETER CHAPATI menu...",
            fontSize = 13.5.sp,
            color = TextSubdued
          )
        }
      }
    } else if (errorMessage != null && menuItems.isEmpty()) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfacePure,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 12.dp)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Icon(
            imageVector = Icons.Default.Close,
            contentDescription = null,
            tint = Color(0xFFDC2626),
            modifier = Modifier.size(32.dp)
          )
          Text(
            text = "Menu Unavailable",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = errorMessage,
            fontSize = 12.5.sp,
            color = TextSubdued,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
          )
          Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
            shape = RoundedCornerShape(9999.dp),
            modifier = Modifier.padding(top = 4.dp).testTag("retry_menu_button")
          ) {
            Text("Retry Connection", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    } else {
      // 2 cards in 1 line; viewers can scroll down to view remaining cards
      val rows = menuItems.chunked(2)
      Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        rows.forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            rowItems.forEach { item ->
              ProductCard(
                item = item,
                onAdd = { onAddItem(item) },
                onCardClick = { onSelectItem(item.id) },
                modifier = Modifier.weight(1f)
              )
            }
            // If odd number of items, maintain 50% width balance
            if (rowItems.size == 1) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
}

@Composable
fun ProductCard(
  item: MenuItem,
  onAdd: () -> Unit,
  onCardClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onCardClick,
    shape = RoundedCornerShape(16.dp),
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.4f)),
    modifier = modifier.testTag("product_card_${item.id}")
  ) {
    Column(
      modifier = Modifier.padding(10.dp)
    ) {
      // 4:3 Aspect Ratio Food Image
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(4f / 3f)
          .clip(RoundedCornerShape(12.dp))
          .background(CategoryChipBg)
      ) {
        Image(
          painter = painterResource(id = item.imageRes),
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Dish Title
      Text(
        text = item.name,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )

      // Subtitle
      Text(
        text = item.subtitle,
        fontSize = 11.sp,
        fontWeight = FontWeight.Normal,
        color = TextSubdued,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp)
      )

      Spacer(modifier = Modifier.height(8.dp))

      // Price & Add Button Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.Bottom) {
          Text(
            text = "TZS",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSubdued,
            modifier = Modifier.padding(end = 3.dp, bottom = 1.dp)
          )
          Text(
            text = "${item.priceTzs}",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        Surface(
          onClick = onAdd,
          shape = CircleShape,
          color = BrandBlue,
          modifier = Modifier
            .size(28.dp)
            .testTag("add_button_${item.id}")
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              imageVector = Icons.Default.Add,
              contentDescription = "Add ${item.name}",
              tint = SurfacePure,
              modifier = Modifier.size(16.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
fun FloatingBottomBar(
  selectedTab: NavigationTab,
  onSelectTab: (NavigationTab) -> Unit,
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
      NavDestinationItem(
        icon = Icons.Outlined.Home,
        label = "Home",
        isSelected = selectedTab == NavigationTab.HOME,
        onClick = { onSelectTab(NavigationTab.HOME) },
        testTag = "nav_home"
      )

      // 2. Orders
      NavDestinationItem(
        icon = Icons.Outlined.Description,
        label = "Orders",
        isSelected = selectedTab == NavigationTab.ORDERS,
        onClick = { onSelectTab(NavigationTab.ORDERS) },
        testTag = "nav_orders"
      )

      // 3. Cart (Active Highlighted Blue Pill)
      Surface(
        onClick = { onSelectTab(NavigationTab.CART) },
        shape = RoundedCornerShape(9999.dp),
        color = BrandBlue,
        shadowElevation = 2.dp,
        modifier = Modifier.testTag("nav_cart")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Icon(
            imageVector = Icons.Outlined.ShoppingCart,
            contentDescription = "Cart",
            tint = SurfacePure,
            modifier = Modifier.size(20.dp)
          )
          Text(
            text = "Cart",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = SurfacePure
          )
        }
      }

      // 4. Account
      NavDestinationItem(
        icon = Icons.Outlined.AccountCircle,
        label = "Account",
        isSelected = selectedTab == NavigationTab.ACCOUNT,
        onClick = { onSelectTab(NavigationTab.ACCOUNT) },
        testTag = "nav_account"
      )
    }
  }
}

@Composable
fun NavDestinationItem(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  isSelected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 6.dp)
      .testTag(testTag)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = TextOnSurface,
      modifier = Modifier.size(24.dp)
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = label,
      fontSize = 12.sp,
      fontWeight = FontWeight.Medium,
      color = TextOnSurface
    )
  }
}

@Composable
fun LocationPickerDialog(
  currentLocation: String,
  onDismiss: () -> Unit,
  onUseGps: () -> Unit,
  onSelectAddress: (String) -> Unit
) {
  var customAddress by remember { mutableStateOf(currentLocation) }
  val savedLocations = remember {
    listOf(
      "Prinsengracht 512, Dar es Salaam",
      "Msasani Peninsula, Haile Selassie Rd",
      "Masaki, Chole Road",
      "Oysterbay, Toure Drive",
      "Mikocheni B, Rose Garden"
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(20.dp),
    containerColor = SurfacePure,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.LocationOn,
          contentDescription = null,
          tint = BrandBlue
        )
        Text(
          text = "Delivery Location",
          fontWeight = FontWeight.Bold,
          fontSize = 18.sp,
          color = TextOnSurface
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Button(
          onClick = onUseGps,
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("use_gps_location_button")
        ) {
          Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Use Current GPS Location", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }

        Text(
          text = "Or choose a saved neighborhood:",
          fontSize = 12.sp,
          color = TextSubdued,
          fontWeight = FontWeight.Medium
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          savedLocations.forEach { address ->
            val isSelected = address.equals(currentLocation, ignoreCase = true)
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = if (isSelected) SecondaryContainer else Color.Transparent,
              border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, BrandBlue) else androidx.compose.foundation.BorderStroke(1.dp, BorderMuted),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectAddress(address) }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text(
                  text = address,
                  fontSize = 13.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                  color = TextOnSurface,
                  modifier = Modifier.weight(1f)
                )
                if (isSelected) {
                  Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = BrandBlue,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }
            }
          }
        }

        OutlinedTextField(
          value = customAddress,
          onValueChange = { customAddress = it },
          label = { Text("Custom Address", fontSize = 12.sp) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("custom_address_field"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          )
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (customAddress.isNotBlank()) {
            onSelectAddress(customAddress.trim())
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.testTag("save_address_button")
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = TextSubdued)
      }
    }
  )
}

@Composable
fun NotificationsDialog(
  currentLocation: String,
  activeOrders: List<com.example.model.ActiveOrder> = emptyList(),
  activeOrder: com.example.model.ActiveOrder? = null,
  onDismiss: () -> Unit,
  onViewOrders: () -> Unit
) {
  val ordersList = if (activeOrders.isNotEmpty()) activeOrders else if (activeOrder != null) listOf(activeOrder) else emptyList()

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(20.dp),
    containerColor = SurfacePure,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Default.Notifications,
          contentDescription = null,
          tint = BrandBlue
        )
        Text(
          text = "Notifications",
          fontWeight = FontWeight.Bold,
          fontSize = 18.sp,
          color = TextOnSurface
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (ordersList.isNotEmpty()) {
          ordersList.forEach { order ->
            val customerName = order.senderName?.ifBlank { null } ?: "Customer"
            val notificationTitle: String
            val notificationBody: String

            when {
              order.status in listOf("READY", "OUT_FOR_DELIVERY") -> {
                notificationTitle = "Order Ready"
                notificationBody = "Dear $customerName your order is ready"
              }
              order.paymentStatus == "VERIFIED" || order.status in listOf("ACCEPTED", "PREPARING", "PAYMENT_VERIFIED") -> {
                notificationTitle = "Order Accepted"
                notificationBody = "$customerName your order has been accepted you will be notified when is ready"
              }
              else -> {
                notificationTitle = "Order Received"
                notificationBody = "Order ${order.orderNumber} is placed and awaiting review."
              }
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = SecondaryContainer,
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = notificationTitle,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = BrandBlue
                  )
                  Text(
                    text = order.orderNumber,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSubdued
                  )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = notificationBody,
                  fontSize = 12.5.sp,
                  color = TextOnSurface,
                  lineHeight = 17.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "Status: ${order.status} · ${order.orderedTime}",
                  fontSize = 11.sp,
                  color = TextSubdued
                )
              }
            }
          }
        } else {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = SecondaryContainer,
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Text(
                text = "No new notifications",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "When you place an order, live cooking and delivery tracking alerts will appear here.",
                fontSize = 12.sp,
                color = TextSubdued,
                lineHeight = 16.sp
              )
            }
          }
        }
      }
    },
    confirmButton = {
      if (ordersList.isNotEmpty()) {
        Button(
          onClick = onViewOrders,
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("view_orders_notification_button")
        ) {
          Text(if (ordersList.size > 1) "View All Orders (${ordersList.size})" else "View Order")
        }
      } else {
        Button(
          onClick = onDismiss,
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          shape = RoundedCornerShape(10.dp)
        ) {
          Text("Close")
        }
      }
    },
    dismissButton = {
      if (ordersList.isNotEmpty()) {
        TextButton(onClick = onDismiss) {
          Text("Close", color = TextSubdued)
        }
      }
    }
  )
}

@Composable
fun SearchFoodDialog(
  onDismiss: () -> Unit,
  onSelectItem: (String) -> Unit,
  onAddToCart: (MenuItem) -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }
  val allMenuItems = remember { com.example.data.MenuRepository.getSignatureKitchenMenu() }

  val filteredItems = remember(searchQuery) {
    if (searchQuery.isBlank()) {
      allMenuItems
    } else {
      allMenuItems.filter {
        it.name.contains(searchQuery, ignoreCase = true) ||
        it.subtitle.contains(searchQuery, ignoreCase = true)
      }
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(20.dp),
    containerColor = SurfacePure,
    title = {
      Text(
        text = "Search Menu",
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        color = TextOnSurface
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search chapati, beans, juice...", fontSize = 13.sp) },
          leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null, tint = TextSubdued)
          },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSubdued)
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("search_food_input"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          )
        )

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          filteredItems.forEach { item ->
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = SecondaryContainer,
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectItem(item.id) }
                .testTag("search_item_${item.id}")
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Image(
                  painter = painterResource(id = item.imageRes),
                  contentDescription = item.name,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                )

                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextOnSurface
                  )
                  Text(
                    text = "TZS ${item.priceTzs}",
                    fontSize = 12.sp,
                    color = BrandBlue,
                    fontWeight = FontWeight.SemiBold
                  )
                }

                Button(
                  onClick = { onAddToCart(item) },
                  shape = RoundedCornerShape(8.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                  modifier = Modifier.height(32.dp).testTag("search_add_${item.id}")
                ) {
                  Text("+ Add", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }

          if (filteredItems.isEmpty()) {
            Text(
              text = "No matching items found",
              fontSize = 13.sp,
              color = TextSubdued,
              modifier = Modifier.padding(vertical = 12.dp)
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
        shape = RoundedCornerShape(10.dp)
      ) {
        Text("Done")
      }
    }
  )
}

