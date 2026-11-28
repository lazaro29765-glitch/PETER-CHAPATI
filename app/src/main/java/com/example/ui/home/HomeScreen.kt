package com.example.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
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
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.AppPullToRefreshBox
import com.example.ui.components.CartFlyOverlayLayer
import com.example.ui.components.LocalCartFlyController
import com.example.ui.components.rememberCartFlyController
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CategoryChipBg
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.launch

private val LocationBarShape = RoundedCornerShape(14.dp)
private val ProductCardShape = RoundedCornerShape(16.dp)
private val ProductImageShape = RoundedCornerShape(12.dp)
private val MutedBorderStroke = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.5f))
private val ProductCardBorderStroke = androidx.compose.foundation.BorderStroke(1.dp, BorderMuted.copy(alpha = 0.4f))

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
  val imageRes: Int,
  val imageUrl: String? = null,
  val displayOrder: Int = 0,
  val isAvailable: Boolean = true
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
  userPhotoUrl: String? = null,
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

  val context = androidx.compose.ui.platform.LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val categories = remember { com.example.data.MenuRepository.getCategories() }
  val menuItems by com.example.data.MenuRepository.menuItemsFlow.collectAsState()
  var isLoadingMenu by remember { mutableStateOf(false) }
  var isRefreshing by remember { mutableStateOf(false) }
  var menuError by remember { mutableStateOf<String?>(null) }
  var retryMenuTrigger by remember { mutableIntStateOf(0) }

  val bannerConfigs by com.example.data.StorefrontConfigRepository.promoBannersFlow.collectAsState()
  val activeAnnouncement by com.example.data.StorefrontConfigRepository.activeAnnouncementFlow.collectAsState()

  LaunchedEffect(retryMenuTrigger) {
    isLoadingMenu = menuItems.isEmpty()
    withContext(Dispatchers.IO) {
      com.example.data.StorefrontConfigRepository.initLocalCacheIfNeeded(context)
    }
    com.example.data.StorefrontConfigRepository.startRealtimeSync(context)
    val result = com.example.data.MenuRepository.refreshMenuFromFirestore(
      context = context,
      force = retryMenuTrigger > 0
    )
    if (result.isSuccess) {
      menuError = null
    } else if (menuItems.isEmpty()) {
      menuError = com.example.data.firebase.AppErrorMapper
        .fromThrowable(result.exceptionOrNull(), com.example.data.firebase.ErrorContext.MENU)
        .message
    }
    isLoadingMenu = false
  }

  val promoBanners = remember(bannerConfigs) {
    bannerConfigs.map { cfg ->
      PromoBannerItem(
        id = cfg.id,
        title = cfg.title,
        subtitle = cfg.subtitle,
        imageRes = com.example.data.StorefrontConfigRepository.resolveBannerDrawable(cfg.fallbackImageCode),
        imageUrl = cfg.imageUrl,
        targetItemId = cfg.targetItemId
      )
    }
  }

  val parentFlyController = LocalCartFlyController.current
  val localFallbackController = if (parentFlyController == null) rememberCartFlyController() else null
  val effectiveFlyController = parentFlyController ?: localFallbackController!!
  val homeView = LocalView.current

  CompositionLocalProvider(LocalCartFlyController provides effectiveFlyController) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(BackgroundCream)
      .let { base ->
        if (localFallbackController != null) {
          base.onGloballyPositioned { coords ->
            localFallbackController.updateOverlayRoot(coords, homeView)
          }
        } else {
          base
        }
      }
      .testTag("home_screen_root")
  ) {
    AppPullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = {
        if (isRefreshing) return@AppPullToRefreshBox
        isRefreshing = true
        coroutineScope.launch {
          val startMs = System.currentTimeMillis()
          try {
            val result = com.example.data.MenuRepository.refreshMenuFromFirestore(
              context = context,
              force = true
            )
            if (result.isSuccess) {
              menuError = null
            }
            com.example.data.StorefrontConfigRepository.refreshFromServer(context)
            com.example.data.OrderRepository.refreshFromServer(context)
            val elapsed = System.currentTimeMillis() - startMs
            if (elapsed < 380L) delay(380L - elapsed)
          } finally {
            isRefreshing = false
          }
        }
      },
      indicatorModifier = Modifier.statusBarsPadding(),
      testTag = "home_pull_to_refresh",
      modifier = Modifier.fillMaxSize()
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
        userPhotoUrl = userPhotoUrl,
        isLoggedIn = isLoggedIn,
        onOpenLocationPicker = { showLocationPicker = true },
        onOpenNotifications = { showNotificationsDialog = true },
        onOpenSearch = { showSearchDialog = true },
        onProfileClick = { onNavigateTab(NavigationTab.ACCOUNT) }
      )

      Spacer(modifier = Modifier.height(16.dp))

      // 2. EQUALLY SPACED CATEGORIES (Chapati, Beans, Juice, Milk, Livers)
      val visibleCategories = remember(categories, menuItems) {
        val activeIds = menuItems.map { it.id.lowercase() }.toSet()
        categories.filter { activeIds.contains(it.id.lowercase()) }
      }
      CategoriesRow(
        categories = visibleCategories,
        onSelectCategory = onSelectCategory,
        modifier = Modifier.staggeredEntrance(index = 2)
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
          }
        },
        modifier = Modifier.staggeredEntrance(index = 3)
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
        },
        onSelectItem = { itemId ->
          onSelectCategory(itemId)
        }
      )

      Spacer(modifier = Modifier.height(20.dp))
    }
    }

    // Location Picker Dialog
    if (showLocationPicker) {
      LocationPickerDialog(
        currentLocation = currentLocationAddress,
        onDismiss = { showLocationPicker = false },
        onUseGps = {
          onRefreshLocation()
          showLocationPicker = false
        },
        onSelectAddress = {
          onUpdateLocation(it)
          showLocationPicker = false
        }
      )
    }

    // Notifications Dialog with genuine active order telemetry + active store announcement
    if (showNotificationsDialog) {
      NotificationsDialog(
        activeOrders = currentActiveOrders,
        activeOrder = currentActiveOrders.firstOrNull(),
        activeAnnouncement = activeAnnouncement?.takeIf { it.isActive && it.title.isNotBlank() },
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

    if (localFallbackController != null) {
      CartFlyOverlayLayer(controller = localFallbackController)
    }
  }
  }
}

@Composable
fun HomeTopHeader(
  currentLocation: String = "Prinsengracht 512, Dar es Salaam",
  userName: String = "Valued Customer",
  userPhotoUrl: String? = null,
  isLoggedIn: Boolean = false,
  onOpenLocationPicker: () -> Unit = {},
  onOpenNotifications: () -> Unit = {},
  onOpenSearch: () -> Unit = {},
  onProfileClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val displayName = remember(userName, isLoggedIn, context) {
    userName.takeIf { it.isNotBlank() && it != "Valued Customer" }
      ?: com.example.data.UserSessionManager.getCustomerName(context, "")
        .takeIf { it.isNotBlank() && it != "Valued Customer" }
      ?: com.example.data.AuthRepository.getCurrentUser()?.displayName?.takeIf { it.isNotBlank() }
      ?: "Customer"
  }
  val hasActiveSession = remember(isLoggedIn, context) {
    isLoggedIn ||
      com.example.data.UserSessionManager.isLoggedIn(context) ||
      com.example.data.AuthRepository.isFirebaseSignedIn()
  }
  val resolvedPhotoUrl = remember(userPhotoUrl, hasActiveSession, context) {
    if (!hasActiveSession) {
      null
    } else {
      userPhotoUrl?.takeIf { it.isNotBlank() }
        ?: com.example.data.UserSessionManager.getUserPhotoUrl(context)
        ?: com.example.data.AuthRepository.getCurrentUser()?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 8.dp)
  ) {
    // 1. Top row: User Icon + Welcome + Username + Blue Verified Badge, and Search/Notification actions
    com.example.ui.components.BrandedWelcomeHeader(
      userName = displayName,
      userPhotoUrl = resolvedPhotoUrl,
      onAvatarClick = onProfileClick,
      onIdentityClick = onProfileClick,
      cardTestTag = "profile_header_card",
      avatarTestTag = "home_user_avatar",
      usernameTestTag = "customer_header_username",
      badgeTestTag = "customer_verified_badge",
      modifier = Modifier.staggeredEntrance(index = 0),
      trailingActions = {
        IconButton(
          onClick = { onOpenSearch() },
          modifier = Modifier.size(48.dp).testTag("search_icon_button")
        ) {
          Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "Search",
            tint = TextOnSurface,
            modifier = Modifier.size(22.dp)
          )
        }

        IconButton(
          onClick = { onOpenNotifications() },
          modifier = Modifier.size(48.dp).testTag("notification_button")
        ) {
          Icon(
            imageVector = Icons.Outlined.Notifications,
            contentDescription = "Notifications",
            tint = TextOnSurface,
            modifier = Modifier.size(22.dp)
          )
        }
      }
    )

    Spacer(modifier = Modifier.height(10.dp))

    // 2. Current location row directly below the name header
    Surface(
      onClick = { onOpenLocationPicker() },
      shape = LocationBarShape,
      color = SurfacePure,
      shadowElevation = 1.dp,
      border = MutedBorderStroke,
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 1)
        .testTag("location_selector_row")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f)
        ) {
          Icon(
            imageVector = Icons.Default.LocationOn,
            contentDescription = "Current location",
            tint = BrandBlue,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = currentLocation,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("home_current_location_text")
          )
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
  val imageUrl: String? = null,
  val targetItemId: String
)

@Composable
fun PromoBannerCarousel(
  banners: List<PromoBannerItem>,
  onOrderNowClick: (PromoBannerItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (banners.isEmpty()) return
  val coroutineScope = rememberCoroutineScope()
  val pageCount = if (banners.size > 1) banners.size * 1000 else banners.size
  val initialPage = if (banners.size > 1) banners.size * 500 else 0
  val pagerState = rememberPagerState(
    initialPage = initialPage,
    pageCount = { pageCount }
  )

  // Auto-advance every 3s when idle; immediately pauses and resets when user swipes either way
  LaunchedEffect(banners.size, pagerState.settledPage, pagerState.isScrollInProgress) {
    if (banners.size > 1 && !pagerState.isScrollInProgress) {
      delay(3000L)
      val nextPage = if (pagerState.currentPage + 1 < pageCount) pagerState.currentPage + 1 else initialPage
      pagerState.animateScrollToPage(
        page = nextPage,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
      )
    }
  }

  val activeBannerIndex = if (banners.isNotEmpty()) pagerState.currentPage % banners.size else 0

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // 1. THE FIXED BLUE BANNER (Container stays stationary while contents swipe freely left or right)
    Box(
      modifier = Modifier
        .padding(horizontal = 20.dp)
        .fillMaxWidth()
        .height(160.dp)
        .clip(RoundedCornerShape(24.dp))
        .background(Color(0xFF1A66FF)) // Pure solid blue interior
        .testTag("promo_banner_fixed_container")
    ) {
      // 2. BIDIRECTIONAL SWIPEABLE CONTENTS (User can swipe left or right anytime without waiting)
      HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        modifier = Modifier
          .fillMaxSize()
          .testTag("promo_banner_pager")
      ) { pageIndex ->
        val banner = banners[pageIndex % banners.size]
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

          // Right Content: Circular appetizing image overlapping edge (supports admin uploaded image or default drawable)
          Box(
            modifier = Modifier
              .align(Alignment.CenterEnd)
              .offset(x = 18.dp)
              .size(150.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.12f))
          ) {
            com.example.ui.components.MenuFoodImage(
              imageRes = banner.imageRes,
              imageUrl = banner.imageUrl,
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
        val isSelected = activeBannerIndex == index
        Box(
          modifier = Modifier
            .height(5.dp)
            .width(if (isSelected) 18.dp else 6.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(
              if (isSelected) Color(0xFF1A66FF) else Color(0xFFCBD5E1)
            )
            .clickable {
              val currentMod = pagerState.currentPage % banners.size
              val targetPage = (pagerState.currentPage + (index - currentMod)).coerceIn(0, pageCount - 1)
              coroutineScope.launch {
                pagerState.animateScrollToPage(
                  page = targetPage,
                  animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
              }
            }
            .testTag("promo_banner_dot_$index")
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
        .staggeredEntrance(index = 4)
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
      com.example.ui.components.AppErrorCard(
        error = com.example.data.firebase.AppError(
          title = "Menu Unavailable",
          message = com.example.data.firebase.AppErrorMapper.sanitizeMessage(
            errorMessage,
            fallback = "We couldn't load the menu right now. Please check your connection and try again."
          ),
          category = com.example.data.firebase.ErrorCategory.NETWORK,
          actionLabel = "Try Again",
          canRetry = true
        ),
        onPrimaryAction = onRetry,
        showSupportOption = true,
        cardTestTag = "menu_error_card",
        primaryActionTestTag = "retry_menu_button",
        modifier = Modifier.padding(vertical = 12.dp)
      )
    } else {
      // 2 cards in 1 line; viewers can scroll down to view remaining cards
      val rows = remember(menuItems) { menuItems.chunked(2) }
      Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        rows.forEachIndexed { rowIdx, rowItems ->
          androidx.compose.runtime.key(rowItems.first().id) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(
                  index = if (rowIdx < 3) 4 + rowIdx else 2,
                  maxStaggerIndex = 6,
                  triggerKey = rowItems.first().id
                ),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              rowItems.forEach { item ->
                androidx.compose.runtime.key(item.id) {
                  ProductCard(
                    item = item,
                    onAdd = { onAddItem(item) },
                    onCardClick = { onSelectItem(item.id) },
                    modifier = Modifier.weight(1f)
                  )
                }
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
}

@Composable
fun ProductCard(
  item: MenuItem,
  onAdd: () -> Unit,
  onCardClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val cartFlyController = LocalCartFlyController.current
  val localView = LocalView.current
  var imageCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

  Surface(
    onClick = onCardClick,
    shape = ProductCardShape,
    color = SurfacePure,
    shadowElevation = 2.dp,
    border = ProductCardBorderStroke,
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
          .clip(ProductImageShape)
          .background(CategoryChipBg)
          .onGloballyPositioned { coords ->
            imageCoords = coords
          }
      ) {
        com.example.ui.components.MenuFoodImage(
          imageRes = item.imageRes,
          imageUrl = item.imageUrl,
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
          onClick = {
            val startRect = cartFlyController?.captureRectInOverlay(imageCoords, localView)
            cartFlyController?.launchFly(
              imageRes = item.imageRes,
              imageUrl = item.imageUrl,
              contentDescription = item.name,
              startRectInOverlay = startRect,
              startCornerRadius = 12.dp
            )
            onAdd()
          },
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
  activeOrders: List<com.example.model.ActiveOrder> = emptyList(),
  activeOrder: com.example.model.ActiveOrder? = null,
  activeAnnouncement: com.example.data.firebase.CustomerAnnouncement? = null,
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
        if (activeAnnouncement != null && activeAnnouncement.isActive && activeAnnouncement.title.isNotBlank()) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFEFF6FF),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Text(
                text = activeAnnouncement.title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = BrandBlue
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = activeAnnouncement.message,
                fontSize = 12.5.sp,
                color = TextOnSurface,
                lineHeight = 17.sp
              )
            }
          }
        }

        if (ordersList.isNotEmpty()) {
          ordersList.forEach { order ->
            val notificationTitle: String
            val notificationBody: String

            when {
              order.status in listOf("READY", "OUT_FOR_DELIVERY") -> {
                notificationTitle = "Order Ready"
                notificationBody = "Order ${order.orderNumber} is ready for collection."
              }
              order.status == "PREPARING" -> {
                notificationTitle = "Order in Kitchen"
                notificationBody = "Order ${order.orderNumber} is being prepared."
              }
              order.paymentStatus == "VERIFIED" || order.status in listOf("ACCEPTED", "PAYMENT_VERIFIED") -> {
                notificationTitle = "Order Accepted"
                notificationBody = "Order ${order.orderNumber} has been accepted."
              }
              else -> {
                notificationTitle = "Order Received"
                notificationBody = "Order ${order.orderNumber} has been placed and is awaiting review."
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
        } else if (activeAnnouncement == null || !activeAnnouncement.isActive) {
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
  val cartFlyController = LocalCartFlyController.current
  var searchQuery by remember { mutableStateOf("") }
  val allMenuItems by com.example.data.MenuRepository.menuItemsFlow.collectAsState()

  val filteredItems = remember(searchQuery, allMenuItems) {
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
      val dialogView = LocalView.current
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
            var thumbCoords by remember(item.id) { mutableStateOf<LayoutCoordinates?>(null) }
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
                com.example.ui.components.MenuFoodImage(
                  imageRes = item.imageRes,
                  imageUrl = item.imageUrl,
                  contentDescription = item.name,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .onGloballyPositioned { coords -> thumbCoords = coords }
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
                  onClick = {
                    val startRect = cartFlyController?.captureRectInOverlay(thumbCoords, dialogView)
                    cartFlyController?.launchFly(
                      imageRes = item.imageRes,
                      imageUrl = item.imageUrl,
                      contentDescription = item.name,
                      startRectInOverlay = startRect,
                      startCornerRadius = 8.dp
                    )
                    onAddToCart(item)
                  },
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

