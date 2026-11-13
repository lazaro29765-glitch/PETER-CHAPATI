package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.data.AuthRepository
import com.example.data.OrderRepository
import com.example.data.SessionRestoreResult
import com.example.data.UserSessionManager
import com.example.data.firebase.FirebaseClient
import com.example.model.CartItem
import com.example.ui.account.AccountScreen
import com.example.ui.auth.AuthCoordinator
import com.example.ui.auth.AuthDestination
import com.example.ui.cart.CartScreen
import com.example.ui.home.HomeScreen
import com.example.ui.home.NavigationTab
import com.example.ui.orders.OrdersScreen
import com.example.ui.product.ProductDetailScreen
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.PeterChapatiTheme
import com.example.util.LocationHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.onboarding.PortalSelectionScreen
import com.example.ui.onboarding.SplashScreen
import com.example.ui.admin.AdminDashboardScreen

enum class AppFlowState {
  SPLASH,
  PORTAL_SELECTION,
  ONBOARDING,
  MAIN,
  ADMIN
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      PeterChapatiTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = BackgroundCream
        ) {
          MainAppNavHost()
        }
      }
    }
  }
}

@Composable
fun MainAppNavHost() {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var appFlowState by remember { mutableStateOf(AppFlowState.SPLASH) }
  var currentTab by remember { mutableStateOf(NavigationTab.HOME) }
  var selectedProductCategory by remember { mutableStateOf<String?>(null) }
  var currentAuthDestination by remember { mutableStateOf<AuthDestination?>(null) }
  var authNotice by remember { mutableStateOf<String?>(null) }

  var isLoggedIn by remember { mutableStateOf(AuthRepository.isFirebaseSignedIn()) }
  var customerName by remember {
    mutableStateOf(
      if (AuthRepository.isFirebaseSignedIn()) {
        UserSessionManager.getCustomerName(context, "Valued Customer")
      } else {
        "Valued Customer"
      }
    )
  }
  var customerEmail by remember {
    mutableStateOf(
      if (AuthRepository.isFirebaseSignedIn()) {
        UserSessionManager.getCustomerEmail(context, "")
      } else {
        ""
      }
    )
  }
  var customerPhone by remember {
    mutableStateOf(
      if (AuthRepository.isFirebaseSignedIn()) {
        UserSessionManager.getCustomerPhone(context, "")
      } else {
        ""
      }
    )
  }

  val cartItems = remember { mutableStateListOf<CartItem>() }
  val cartItemCount = cartItems.sumOf { it.quantity }

  // Live reactive active orders synced immediately across Customer & Admin workflows
  val liveActiveOrders by OrderRepository.activeOrdersFlow.collectAsState()
  var activeOrders by remember { mutableStateOf(OrderRepository.getActiveOrders(context)) }

  LaunchedEffect(liveActiveOrders) {
    activeOrders = liveActiveOrders
  }

  LaunchedEffect(Unit) {
    OrderRepository.initIfNeeded(context)
  }

  fun clearInMemoryCustomerState() {
    isLoggedIn = false
    customerName = "Valued Customer"
    customerEmail = ""
    customerPhone = ""
    cartItems.clear()
    activeOrders = emptyList()
    selectedProductCategory = null
  }

  fun navigateToTab(tab: NavigationTab) {
    if (tab != NavigationTab.HOME && !AuthRepository.isFirebaseSignedIn()) {
      authNotice = "Please sign in to access your ${tab.name.lowercase().replaceFirstChar { it.uppercase() }}."
      currentAuthDestination = AuthDestination.Login
    } else {
      currentTab = tab
    }
  }

  // Keep Compose UI state strictly synchronized with FirebaseAuth as source of truth
  DisposableEffect(Unit) {
    val auth = try {
      FirebaseClient.getAuth()
    } catch (_: Exception) {
      null
    }
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
      val user = firebaseAuth.currentUser
      if (user == null) {
        clearInMemoryCustomerState()
        OrderRepository.stopFirestoreSync()
        if (appFlowState == AppFlowState.MAIN && currentTab != NavigationTab.HOME) {
          currentTab = NavigationTab.HOME
          currentAuthDestination = AuthDestination.Login
        }
      } else {
        isLoggedIn = true
        OrderRepository.initIfNeeded(context)
      }
    }
    auth?.addAuthStateListener(listener)
    onDispose {
      auth?.removeAuthStateListener(listener)
    }
  }

  var currentLocationAddress by remember { mutableStateOf("Prinsengracht 512, Dar es Salaam") }

  fun refreshLocation() {
    coroutineScope.launch {
      val detected = LocationHelper.fetchCurrentLocationAddress(context)
      if (detected.isNotBlank()) {
        currentLocationAddress = detected
      }
    }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { permissions ->
    val locationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (locationGranted) {
      refreshLocation()
    }
  }

  LaunchedEffect(Unit) {
    val neededPermissions = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (!LocationHelper.hasNotificationPermission(context)) {
        neededPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
    if (!LocationHelper.hasLocationPermission(context)) {
      neededPermissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
      neededPermissions.add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    if (neededPermissions.isNotEmpty()) {
      permissionLauncher.launch(neededPermissions.toTypedArray())
    } else {
      refreshLocation()
    }
  }

  // Handle hardware / gesture back navigation
  if (currentAuthDestination != null) {
    // Handled inside AuthCoordinator
  } else if (appFlowState == AppFlowState.ADMIN) {
    BackHandler {
      appFlowState = AppFlowState.MAIN
      currentTab = NavigationTab.HOME
    }
  } else if (appFlowState == AppFlowState.PORTAL_SELECTION) {
    // Let OS exit on root portal choice
  } else if (selectedProductCategory != null) {
    BackHandler {
      selectedProductCategory = null
    }
  } else if (currentTab != NavigationTab.HOME) {
    BackHandler {
      currentTab = NavigationTab.HOME
    }
  }

  if (currentAuthDestination != null) {
    AuthCoordinator(
      initialDestination = currentAuthDestination!!,
      initialNotice = authNotice,
      onDismiss = {
        authNotice = null
        currentAuthDestination = null
      },
      onAuthComplete = { email, name, phone ->
        isLoggedIn = true
        customerEmail = email
        if (!name.isNullOrBlank()) customerName = name
        if (!phone.isNullOrBlank()) customerPhone = phone
        authNotice = null
        currentAuthDestination = null
        if (UserSessionManager.isWhitelistedAdminEmail(email) || UserSessionManager.isAdmin(context)) {
          UserSessionManager.setUserRole(context, "ADMIN")
          appFlowState = AppFlowState.ADMIN
        } else {
          UserSessionManager.setUserRole(context, "CUSTOMER")
          appFlowState = AppFlowState.MAIN
          currentTab = NavigationTab.HOME
        }
      }
    )
    return
  }

  // Flow handling: Splash -> Session Restore -> Portal Selection / Onboarding -> Main / Admin
  when (appFlowState) {
    AppFlowState.SPLASH -> {
      SplashScreen(
        onSplashFinished = {
          coroutineScope.launch {
            when (val restore = AuthRepository.restoreSession(context)) {
              is SessionRestoreResult.Authenticated -> {
                isLoggedIn = true
                customerEmail = restore.email
                customerName = restore.fullName
                customerPhone = restore.phone
                authNotice = null
                if (restore.role == "ADMIN" || UserSessionManager.isWhitelistedAdminEmail(restore.email)) {
                  UserSessionManager.setUserRole(context, "ADMIN")
                  appFlowState = AppFlowState.ADMIN
                } else {
                  appFlowState = AppFlowState.MAIN
                  currentTab = NavigationTab.HOME
                }
              }
              is SessionRestoreResult.SessionExpired -> {
                clearInMemoryCustomerState()
                authNotice = restore.message
                appFlowState = AppFlowState.PORTAL_SELECTION
                currentAuthDestination = AuthDestination.Login
              }
              is SessionRestoreResult.Unauthenticated -> {
                clearInMemoryCustomerState()
                authNotice = null
                appFlowState = AppFlowState.PORTAL_SELECTION
              }
            }
          }
        }
      )
    }

    AppFlowState.PORTAL_SELECTION -> {
      PortalSelectionScreen(
        onSelectCustomer = {
          UserSessionManager.setUserRole(context, "CUSTOMER")
          if (AuthRepository.isFirebaseSignedIn()) {
            appFlowState = AppFlowState.MAIN
            currentTab = NavigationTab.HOME
          } else {
            appFlowState = AppFlowState.ONBOARDING
          }
        },
        onSelectAdmin = {
          UserSessionManager.setUserRole(context, "ADMIN")
          appFlowState = AppFlowState.ADMIN
        },
        onOpenLogin = {
          authNotice = null
          currentAuthDestination = AuthDestination.Login
        }
      )
    }

    AppFlowState.ONBOARDING -> {
      OnboardingScreen(
        onFinishOnboardingToSignUp = {
          authNotice = null
          appFlowState = AppFlowState.MAIN
          currentAuthDestination = AuthDestination.SignUp
        },
        onSkipToHome = {
          authNotice = null
          appFlowState = AppFlowState.MAIN
          if (!AuthRepository.isFirebaseSignedIn()) {
            currentAuthDestination = AuthDestination.Login
          }
        }
      )
    }

    AppFlowState.ADMIN -> {
      AdminDashboardScreen(
        onSwitchToCustomerApp = {
          UserSessionManager.setUserRole(context, "CUSTOMER")
          activeOrders = OrderRepository.syncFromStorage(context)
          appFlowState = AppFlowState.MAIN
          currentTab = NavigationTab.ORDERS
        },
        onSignOut = {
          AuthRepository.signOut(context)
          clearInMemoryCustomerState()
          authNotice = null
          appFlowState = AppFlowState.PORTAL_SELECTION
          currentAuthDestination = AuthDestination.Login
        }
      )
    }

    AppFlowState.MAIN -> {
      val effectiveTab = if (currentTab != NavigationTab.HOME && !isLoggedIn) {
        NavigationTab.HOME
      } else {
        currentTab
      }

      if (selectedProductCategory != null) {
        ProductDetailScreen(
          productId = selectedProductCategory!!,
          onBack = { selectedProductCategory = null },
          onAddToCart = { item ->
            val existingIndex = cartItems.indexOfFirst { it.id == item.id }
            if (existingIndex >= 0) {
              val current = cartItems[existingIndex]
              cartItems[existingIndex] = current.copy(quantity = current.quantity + item.quantity)
            } else {
              cartItems.add(item)
            }
          }
        )
      } else {
        Crossfade(
          targetState = effectiveTab,
          animationSpec = tween(220),
          label = "tab_crossfade"
        ) { tab ->
          when (tab) {
            NavigationTab.HOME -> {
              HomeScreen(
                selectedNavTab = NavigationTab.HOME,
                onNavigateTab = { navigateToTab(it) },
                onAddItemToCart = { menuItem ->
                  val existingIndex = cartItems.indexOfFirst { it.id == menuItem.id }
                  if (existingIndex >= 0) {
                    val current = cartItems[existingIndex]
                    cartItems[existingIndex] = current.copy(quantity = current.quantity + 1)
                  } else {
                    cartItems.add(
                      CartItem(
                        id = menuItem.id,
                        menuItemCode = menuItem.id,
                        name = menuItem.name,
                        description = menuItem.subtitle,
                        unitPrice = menuItem.priceTzs,
                        quantity = 1,
                        imageRes = menuItem.imageRes,
                        selectedOption = null
                      )
                    )
                  }
                },
                onSelectCategory = { categoryId ->
                  selectedProductCategory = categoryId
                },
                currentLocationAddress = currentLocationAddress,
                onRefreshLocation = { refreshLocation() },
                onUpdateLocation = { newAddress -> currentLocationAddress = newAddress },
                cartItemCount = cartItemCount,
                userName = customerName,
                isLoggedIn = isLoggedIn,
                activeOrder = activeOrders.firstOrNull(),
                activeOrders = activeOrders
              )
            }

            NavigationTab.CART -> {
              CartScreen(
                cartItems = cartItems,
                onUpdateQuantity = { id, newQty ->
                  val index = cartItems.indexOfFirst { it.id == id }
                  if (index >= 0) {
                    if (newQty <= 0) {
                      cartItems.removeAt(index)
                    } else {
                      cartItems[index] = cartItems[index].copy(quantity = newQty)
                    }
                  }
                },
                onAddCrossSell = {},
                onClearCart = {
                  cartItems.clear()
                },
                onBrowseMenus = {
                  currentTab = NavigationTab.HOME
                },
                onOrderCreated = { _ ->
                  cartItems.clear()
                  activeOrders = OrderRepository.getActiveOrders(context)
                  currentTab = NavigationTab.ORDERS
                },
                onNavigateTab = { navigateToTab(it) },
                onBack = {
                  currentTab = NavigationTab.HOME
                },
                currentAddress = currentLocationAddress
              )
            }

            NavigationTab.ACCOUNT -> {
              AccountScreen(
                onNavigateTab = { navigateToTab(it) },
                onBack = {
                  currentTab = NavigationTab.HOME
                },
                onOpenLogin = {
                  authNotice = null
                  currentAuthDestination = AuthDestination.Login
                },
                onOpenSignUp = {
                  authNotice = null
                  currentAuthDestination = AuthDestination.SignUp
                },
                isLoggedIn = isLoggedIn,
                userName = customerName,
                userEmail = customerEmail,
                userPhone = customerPhone,
                cartItemCount = cartItemCount,
                onProfileUpdated = { updatedName, updatedPhone ->
                  if (updatedName.isNotBlank()) customerName = updatedName
                  if (updatedPhone.isNotBlank()) customerPhone = updatedPhone
                },
                onLogout = {
                  AuthRepository.signOut(context)
                  clearInMemoryCustomerState()
                  currentTab = NavigationTab.HOME
                  authNotice = null
                  appFlowState = AppFlowState.PORTAL_SELECTION
                  currentAuthDestination = AuthDestination.Login
                }
              )
            }

            NavigationTab.ORDERS -> {
              OrdersScreen(
                activeOrders = activeOrders,
                activeOrder = activeOrders.firstOrNull(),
                onNavigateTab = { navigateToTab(it) },
                onBack = {
                  currentTab = NavigationTab.HOME
                },
                onBrowseMenus = {
                  currentTab = NavigationTab.HOME
                },
                onCompleteActiveOrder = { completedOrder ->
                  OrderRepository.completeOrder(context, completedOrder)
                  activeOrders = OrderRepository.getActiveOrders(context)
                },
                onReorder = { _ ->
                  currentTab = NavigationTab.HOME
                },
                cartItemCount = cartItemCount
              )
            }
          }
        }
      }
    }
  }
}

