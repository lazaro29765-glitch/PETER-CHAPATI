package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.AppPullToRefreshBox
import com.example.ui.components.CartFlyOverlayLayer
import com.example.ui.components.LocalCartFlyController
import com.example.ui.components.ScrollRevealContainer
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

private val ProductCardShape = RoundedCornerShape(16.dp)
private val ProductImageShape = RoundedCornerShape(12.dp)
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
  val imageUrl: String? = null,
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
  currentLocationAddress: String = "Current Location",
  onRefreshLocation: () -> Unit = {},
  onUpdateLocation: (String) -> Unit = {},
  cartItemCount: Int = 0,
  userName: String = "Valued Customer",
  userPhotoUrl: String? = null,
  isLoggedIn: Boolean = false,
  authorizedRole: String? = null,
  activeOrder: com.example.model.ActiveOrder? = null,
  activeOrders: List<com.example.model.ActiveOrder> = emptyList(),
  modifier: Modifier = Modifier,
) {
  val currentActiveOrders = remember(activeOrders, activeOrder) {
    if (activeOrders.isNotEmpty()) activeOrders
    else if (activeOrder != null) listOf(activeOrder)
    else emptyList()
  }

  var showNotificationsScreen by remember { mutableStateOf(false) }
  var showSearchOverlay by remember { mutableStateOf(false) }

  val context = androidx.compose.ui.platform.LocalContext.current
  val coroutineScope = rememberCoroutineScope()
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
        targetItemId = cfg.targetItemId,
        fallbackImageCode = cfg.fallbackImageCode,
        durationSeconds = cfg.durationSeconds,
        mediaType = cfg.mediaType,
        lottieJson = cfg.lottieJson,
        lottieFileName = cfg.lottieFileName,
        mediaPosition = cfg.mediaPosition,
        mediaShape = cfg.mediaShape,
        mediaSizeDp = cfg.mediaSizeDp,
        isFullBlue = cfg.isFullBlue,
        isFullScreenWidth = cfg.isFullScreenWidth,
        backgroundColorHex = cfg.backgroundColorHex,
        badgeText = cfg.badgeText,
        ctaText = cfg.ctaText,
        showCtaButton = cfg.showCtaButton,
        bannerHeightDp = cfg.bannerHeightDp
      )
    }
  }

  val parentFlyController = LocalCartFlyController.current
  val localFallbackController = if (parentFlyController == null) rememberCartFlyController() else null
  val effectiveFlyController = parentFlyController ?: localFallbackController!!
  val homeView = LocalView.current

  val glassBlurRadius by animateDpAsState(
    targetValue = if (showSearchOverlay) 20.dp else 0.dp,
    animationSpec = tween(durationMillis = 200),
    label = "home_glass_blur"
  )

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
    // Underlying home content & bottom bar — blurred like frosted glass when search is active
    Box(
      modifier = Modifier
        .fillMaxSize()
        .then(if (glassBlurRadius > 0.dp) Modifier.blur(glassBlurRadius) else Modifier)
        .testTag("home_blur_container")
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
              onRefreshLocation()
              val elapsed = System.currentTimeMillis() - startMs
              if (elapsed < 380L) delay(380L - elapsed)
            } finally {
              isRefreshing = false
            }
          }
        },
        indicatorModifier = Modifier.statusBarsPadding(),
        testTag = "home_pull_to_refresh",
        modifier = Modifier
          .fillMaxSize()
          .navigationBarsPadding()
          .padding(bottom = 88.dp) // Clearance for floating navigation bar
      ) {
        // Main Scrollable Body with bidirectional scroll-reveal
        val homeScrollState = rememberScrollState()
        ScrollRevealContainer(scrollState = homeScrollState) { viewportModifier ->
        Column(
          modifier = Modifier
            .fillMaxSize()
            .then(viewportModifier)
            .verticalScroll(homeScrollState)
            .statusBarsPadding()
            .padding(bottom = 24.dp)
        ) {
        // 1. TOP HEADER & PROFILE (Clean, well-arranged, no delivery/pickup bar)
        HomeTopHeader(
          currentLocation = currentLocationAddress,
          userName = userName,
          userPhotoUrl = userPhotoUrl,
          isLoggedIn = isLoggedIn,
          authorizedRole = authorizedRole,
          onOpenNotifications = {
            showSearchOverlay = false
            showNotificationsScreen = true
          },
          onOpenSearch = {
            showNotificationsScreen = false
            showSearchOverlay = true
          },
          onProfileClick = { onNavigateTab(NavigationTab.ACCOUNT) }
        )

      Spacer(modifier = Modifier.height(16.dp))

      // 2. BALANCED CIRCLE-FRAMED PRODUCT BELT (All active/uploaded products, max 5)
      val visibleCategories = remember(menuItems) {
        com.example.data.MenuRepository.buildBeltCategories(menuItems, maxItems = 5)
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

    // Frosted-glass search overlay with live assisted product list as letters are typed
    AnimatedVisibility(
      visible = showSearchOverlay,
      enter = fadeIn(animationSpec = tween(180)),
      exit = fadeOut(animationSpec = tween(150))
    ) {
      GlassSearchOverlay(
        menuItems = menuItems,
        onDismiss = { showSearchOverlay = false },
        onSelectItem = { itemId ->
          showSearchOverlay = false
          onSelectCategory(itemId)
        },
        onAddToCart = { item ->
          onAddItemToCart(item)
        }
      )
    }

    // Full-screen dedicated Notifications screen
    AnimatedVisibility(
      visible = showNotificationsScreen,
      enter = fadeIn(animationSpec = tween(180)),
      exit = fadeOut(animationSpec = tween(150))
    ) {
      NotificationsScreen(
        activeOrders = currentActiveOrders,
        activeOrder = currentActiveOrders.firstOrNull(),
        activeAnnouncement = activeAnnouncement?.takeIf { it.isActive && it.title.isNotBlank() },
        onDismiss = { showNotificationsScreen = false },
        onViewOrders = {
          showNotificationsScreen = false
          onNavigateTab(NavigationTab.ORDERS)
        }
      )
    }

    if (localFallbackController != null) {
      CartFlyOverlayLayer(controller = localFallbackController)
    }
  }
  }
}

@Composable
fun HomeTopHeader(
  currentLocation: String = "Current Location",
  userName: String = "Valued Customer",
  userPhotoUrl: String? = null,
  isLoggedIn: Boolean = false,
  authorizedRole: String? = null,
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
  val resolvedAuthorizedRole = remember(authorizedRole, hasActiveSession, context) {
    when {
      !authorizedRole.isNullOrBlank() -> com.example.data.UserSessionManager.normalizeRole(authorizedRole)
      hasActiveSession -> com.example.data.UserSessionManager.getUserRole(context)
      else -> com.example.data.UserSessionManager.ROLE_CUSTOMER
    }
  }
  val badgeDrawableRes = com.example.ui.components.verifiedBadgeForRole(resolvedAuthorizedRole)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 8.dp)
  ) {
    // 1. Top row: User Icon + Welcome + Username + Verified Badge (role-persistent), and Search/Notification actions
    com.example.ui.components.BrandedWelcomeHeader(
      userName = displayName,
      userPhotoUrl = resolvedPhotoUrl,
      onAvatarClick = onProfileClick,
      onIdentityClick = onProfileClick,
      cardTestTag = "profile_header_card",
      avatarTestTag = "home_user_avatar",
      usernameTestTag = "customer_header_username",
      badgeTestTag = "customer_verified_badge",
      badgeDrawableRes = badgeDrawableRes,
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

    Spacer(modifier = Modifier.height(6.dp))

    // 2. Frameless, borderless current location directly on app background below username
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 1)
        .padding(horizontal = 4.dp, vertical = 2.dp)
        .testTag("location_selector_row")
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
        fontWeight = FontWeight.Medium,
        color = TextSubdued,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.testTag("home_current_location_text")
      )
    }
  }
}

@Composable
fun CategoriesRow(
  categories: List<CategoryItem>,
  onSelectCategory: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (categories.isEmpty()) return
  // Evenly balanced slots across screen width for 1 to 5 products (supports 4 well-balanced or 5 max)
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp)
      .testTag("home_product_belt_row"),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    categories.forEach { category ->
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .weight(1f)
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
          com.example.ui.components.MenuFoodImage(
            imageRes = category.imageRes,
            imageUrl = category.imageUrl,
            contentDescription = category.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        }

        Text(
          text = category.name,
          fontSize = 11.5.sp,
          fontWeight = if (category.isBold) FontWeight.SemiBold else FontWeight.Medium,
          color = TextOnSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center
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
  val targetItemId: String,
  val fallbackImageCode: String = "",
  val durationSeconds: Int = 3,
  val mediaType: String = "AUTO",
  val lottieJson: String? = null,
  val lottieFileName: String? = null,
  val mediaPosition: String = "RIGHT",
  val mediaShape: String = "CIRCLE",
  val mediaSizeDp: Int = 150,
  val isFullBlue: Boolean = true,
  val isFullScreenWidth: Boolean = false,
  val backgroundColorHex: String = "#141414",
  val badgeText: String = "",
  val ctaText: String = "Order now",
  val showCtaButton: Boolean = true,
  val bannerHeightDp: Int = 160
) {
  fun toRenderSpec(): com.example.ui.components.BannerRenderSpec =
    com.example.ui.components.BannerRenderSpec(
      id = id,
      title = title,
      subtitle = subtitle,
      imageRes = imageRes,
      imageUrl = imageUrl,
      targetItemId = targetItemId,
      fallbackImageCode = fallbackImageCode,
      durationSeconds = durationSeconds,
      mediaType = mediaType,
      lottieJson = lottieJson,
      lottieFileName = lottieFileName,
      mediaPosition = mediaPosition,
      mediaShape = mediaShape,
      mediaSizeDp = mediaSizeDp,
      isFullBlue = isFullBlue,
      isFullScreenWidth = isFullScreenWidth,
      backgroundColorHex = backgroundColorHex,
      badgeText = badgeText,
      ctaText = ctaText,
      showCtaButton = showCtaButton,
      bannerHeightDp = bannerHeightDp
    )
}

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

  val activeBannerIndex = if (banners.isNotEmpty()) pagerState.currentPage % banners.size else 0
  val currentBanner = banners[activeBannerIndex]
  // Per-banner timed auto-advance when idle; cancels immediately on user drag and restarts for the displayed banner
  val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
  LaunchedEffect(banners, pageCount, isDragged) {
    if (banners.size <= 1 || isDragged) return@LaunchedEffect
    while (true) {
      while (pagerState.isScrollInProgress) {
        delay(50L)
      }
      val slideDurationMs = banners[pagerState.currentPage % banners.size]
        .durationSeconds
        .coerceIn(1, 60) * 1000L
      delay(slideDurationMs)
      if (!pagerState.isScrollInProgress && !isDragged) {
        val nextPage = if (pagerState.currentPage + 1 < pageCount) pagerState.currentPage + 1 else initialPage
        pagerState.animateScrollToPage(
          page = nextPage,
          animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
        )
      }
    }
  }

  val containerPadding by animateDpAsState(
    targetValue = if (currentBanner.isFullScreenWidth) 0.dp else 20.dp,
    animationSpec = tween(durationMillis = 280),
    label = "banner_h_padding"
  )
  val containerCorner by animateDpAsState(
    targetValue = if (currentBanner.isFullScreenWidth) 0.dp else 24.dp,
    animationSpec = tween(durationMillis = 280),
    label = "banner_corner"
  )
  val containerHeight by animateDpAsState(
    targetValue = currentBanner.bannerHeightDp.coerceIn(136, 240).dp,
    animationSpec = tween(durationMillis = 280),
    label = "banner_height"
  )
  val containerBgColor by animateColorAsState(
    targetValue = com.example.ui.components.resolveBannerBackgroundColor(
      isFullBlue = currentBanner.isFullBlue,
      backgroundColorHex = currentBanner.backgroundColorHex
    ),
    animationSpec = tween(durationMillis = 320),
    label = "banner_bg"
  )

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(
      modifier = Modifier
        .padding(horizontal = containerPadding)
        .fillMaxWidth()
        .height(containerHeight)
        .clip(RoundedCornerShape(containerCorner))
        .background(containerBgColor)
        .testTag("promo_banner_fixed_container")
    ) {
      HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        pageSpacing = 0.dp,
        modifier = Modifier
          .fillMaxSize()
          .clipToBounds()
          .testTag("promo_banner_pager")
      ) { pageIndex ->
        val banner = banners[pageIndex % banners.size]
        val isCurrentBannerPage = (pagerState.currentPage % banners.size) == (pageIndex % banners.size)
        val pageBg = com.example.ui.components.resolveBannerBackgroundColor(
          isFullBlue = banner.isFullBlue,
          backgroundColorHex = banner.backgroundColorHex
        )

        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .clipToBounds()
            .testTag("promo_banner_${banner.id}")
        ) {
          com.example.ui.components.PromoBannerSlideContent(
            banner = banner.toRenderSpec(),
            isCurrentPage = isCurrentBannerPage,
            onOrderNowClick = { onOrderNowClick(banner) },
            deliveryLottieTestTag = "promo_banner_delivery_lottie",
            ctaTestTag = "order_now_button_${banner.id}",
            modifier = Modifier.fillMaxSize()
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Interactive Page Indicator Dots
    Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      val dotActiveColor = if (currentBanner.isFullBlue) BrandBlue else containerBgColor
      banners.indices.forEach { index ->
        val isSelected = activeBannerIndex == index
        Box(
          modifier = Modifier
            .height(5.dp)
            .width(if (isSelected) 18.dp else 6.dp)
            .clip(RoundedCornerShape(9999.dp))
            .background(
              if (isSelected) dotActiveColor else Color(0xFFCBD5E1)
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
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 28.dp),
        contentAlignment = Alignment.Center
      ) {
        CircularProgressIndicator(
          color = BrandBlue,
          strokeWidth = 3.dp,
          modifier = Modifier
            .size(36.dp)
            .semantics { contentDescription = "Loading menu" }
            .testTag("home_menu_loading_loader")
        )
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
        showOfflineAnimation = false,
        cardTestTag = "menu_error_card",
        primaryActionTestTag = "retry_menu_button",
        modifier = Modifier.padding(vertical = 12.dp)
      )
    } else {
      // 2 product cards per row in a balanced grid
      val itemRows = remember(menuItems) { menuItems.chunked(2) }
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("home_menu_grid")
      ) {
        itemRows.forEachIndexed { rowIdx, rowItems ->
          Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .height(IntrinsicSize.Max)
          ) {
            rowItems.forEachIndexed { colIdx, item ->
              val flatIdx = rowIdx * 2 + colIdx
              androidx.compose.runtime.key(item.id) {
                ProductCard(
                  item = item,
                  onAdd = { onAddItem(item) },
                  onCardClick = { onSelectItem(item.id) },
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .staggeredEntrance(
                      index = if (flatIdx < 4) 4 + flatIdx else 2,
                      maxStaggerIndex = 7,
                      triggerKey = item.id
                    )
                )
              }
            }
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
      modifier = Modifier
        .fillMaxHeight()
        .padding(10.dp)
    ) {
      // Balanced 4:3 food showcase image for 2-column grid cards
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(4f / 3f)
          .clip(ProductImageShape)
          .background(CategoryChipBg)
          .onGloballyPositioned { coords ->
            imageCoords = coords
          }
          .testTag("product_image_${item.id}")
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
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )

      // Subtitle
      Text(
        text = item.subtitle,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Normal,
        color = TextSubdued,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 2.dp)
      )

      Spacer(modifier = Modifier.height(8.dp))
      Spacer(modifier = Modifier.weight(1f))

      // Price & Add Button Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.Bottom,
          modifier = Modifier.weight(1f).padding(end = 6.dp)
        ) {
          Text(
            text = "TZS",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSubdued,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(end = 3.dp, bottom = 1.dp)
          )
          Text(
            text = "${item.priceTzs}",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
            .size(34.dp)
            .testTag("add_button_${item.id}")
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              imageVector = Icons.Default.Add,
              contentDescription = "Add ${item.name}",
              tint = SurfacePure,
              modifier = Modifier.size(18.dp)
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



