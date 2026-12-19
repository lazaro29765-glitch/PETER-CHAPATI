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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AppPortal
import com.example.data.AuthRepository
import com.example.data.OrderRepository
import com.example.data.SessionRestoreResult
import com.example.data.StorefrontConfigRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.FirebaseClient
import com.example.model.CartItem
import com.example.ui.account.AccountScreen
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.auth.AuthCoordinator
import com.example.ui.auth.AuthDestination
import com.example.ui.auth.TermsAcceptanceScreen
import com.example.ui.cart.CartScreen
import com.example.ui.components.CartFlyOverlayLayer
import com.example.ui.components.CustomerAnnouncementPopupDialog
import com.example.ui.components.LocalCartFlyController
import com.example.ui.components.LocalStaggerReplayEpoch
import com.example.ui.components.rememberCartFlyController
import com.example.ui.home.HomeScreen
import com.example.ui.home.NavigationTab
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.onboarding.SplashScreen
import com.example.ui.orders.OrdersScreen
import com.example.ui.product.ProductDetailScreen
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.PeterChapatiTheme
import com.example.util.LocationHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppFlowState {
  SPLASH,
  TERMS,
  ONBOARDING,
  AUTH,
  MAIN,
  ADMIN
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    FirebaseClient.ensureInitialized(this)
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
fun MainAppNavHost(
  initialFlowState: AppFlowState = AppFlowState.SPLASH,
  restoreSessionAction: (suspend () -> SessionRestoreResult)? = null,
  signUpAction: (suspend (fullName: String, email: String, password: String) -> com.example.data.FirebaseAuthResult)? = null,
  isSignedInProvider: () -> Boolean = { AuthRepository.isFirebaseSignedIn() },
  userRoleProvider: (() -> String)? = null,
  onboardingCompletedProvider: (() -> Boolean)? = null,
  termsAcceptedProvider: (() -> Boolean)? = null,
  signOutAction: (() -> Unit)? = null,
  observeFirebaseAuth: Boolean = true
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val resolvedUserRole: () -> String = remember(userRoleProvider, context) {
    userRoleProvider ?: {
      val user = AuthRepository.getCurrentUser()
      if (user == null) UserSessionManager.ROLE_CUSTOMER
      else AuthRepository.resolveRoleForUser(context, user)
    }
  }
  val resolvedRestoreSession: suspend () -> SessionRestoreResult = remember(restoreSessionAction, context) {
    restoreSessionAction ?: { AuthRepository.restoreSession(context) }
  }
  val resolvedOnboardingCompleted: () -> Boolean = remember(onboardingCompletedProvider, context) {
    onboardingCompletedProvider ?: { UserSessionManager.hasCompletedOnboarding(context) }
  }
  val resolvedTermsAccepted: () -> Boolean = remember(termsAcceptedProvider, context) {
    termsAcceptedProvider ?: { UserSessionManager.hasAcceptedTerms(context) }
  }
  val resolvedSignOut: () -> Unit = remember(signOutAction, context) {
    signOutAction ?: { AuthRepository.signOut(context) }
  }

  var appFlowState by remember { mutableStateOf(initialFlowState) }
  var termsAcceptedState by remember { mutableStateOf(resolvedTermsAccepted()) }
  var pendingRestoreAfterTerms by remember { mutableStateOf<SessionRestoreResult?>(null) }
  var hasPendingPostSplashRoute by remember { mutableStateOf(false) }
  var currentTab by remember { mutableStateOf(NavigationTab.HOME) }
  var selectedProductCategory by remember { mutableStateOf<String?>(null) }
  var currentAuthDestination by remember { mutableStateOf<AuthDestination?>(null) }
  var onboardingInitialPage by remember { mutableStateOf(0) }
  var cameFromOnboarding by remember { mutableStateOf(false) }
  var authNotice by remember { mutableStateOf<String?>(null) }
  var isRestoringSession by remember { mutableStateOf(false) }
  var appRefreshEpoch by remember { mutableIntStateOf(0) }
  var hasStoppedOnce by remember { mutableStateOf(false) }
  var viewModeOverride by remember(context) {
    mutableStateOf(UserSessionManager.getActiveViewModeOverride(context))
  }

  val initialSignedIn = remember { isSignedInProvider() }
  var isLoggedIn by remember { mutableStateOf(initialSignedIn) }
  var lastAuthenticatedUid by remember {
    mutableStateOf(if (initialSignedIn) UserSessionManager.getUserId(context) else null)
  }
  var customerName by remember {
    mutableStateOf(
      if (initialSignedIn) {
        UserSessionManager.getCustomerName(context, "Valued Customer")
      } else {
        "Valued Customer"
      }
    )
  }
  var customerEmail by remember {
    mutableStateOf(
      if (initialSignedIn) {
        UserSessionManager.getCustomerEmail(context, "")
      } else {
        ""
      }
    )
  }
  var customerPhone by remember {
    mutableStateOf(
      if (initialSignedIn) {
        UserSessionManager.getCustomerPhone(context, "")
      } else {
        ""
      }
    )
  }
  var customerPhotoUrl by remember {
    mutableStateOf(
      if (initialSignedIn) {
        UserSessionManager.getUserPhotoUrl(context)
          ?: AuthRepository.getCurrentUser()?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
      } else {
        null
      }
    )
  }

  val cartItems = remember { mutableStateListOf<CartItem>() }
  val cartItemCount by remember { derivedStateOf { cartItems.sumOf { it.quantity } } }

  // Live reactive active orders & storefront announcements synced across Customer & Admin workflows
  val liveActiveOrders by OrderRepository.activeOrdersFlow.collectAsState()
  var activeOrders by remember { mutableStateOf(OrderRepository.getActiveOrders(context)) }
  val activeAnnouncement by StorefrontConfigRepository.activeAnnouncementFlow.collectAsState()
  var dismissedAnnouncementId by remember {
    mutableStateOf(UserSessionManager.getDismissedAnnouncementId(context))
  }

  // Overlap session restoration with the splash animation so cold start routes promptly
  val pendingRestoreDeferred: Deferred<Result<SessionRestoreResult>>? = remember(initialFlowState) {
    if (initialFlowState == AppFlowState.SPLASH) {
      coroutineScope.async {
        try {
          Result.success(resolvedRestoreSession())
        } catch (e: CancellationException) {
          throw e
        } catch (e: Throwable) {
          Result.failure(e)
        }
      }
    } else {
      null
    }
  }

  LaunchedEffect(liveActiveOrders) {
    activeOrders = liveActiveOrders
  }

  LaunchedEffect(Unit) {
    withContext(Dispatchers.IO) {
      StorefrontConfigRepository.initLocalCacheIfNeeded(context)
    }
    if (isSignedInProvider()) {
      OrderRepository.initIfNeeded(context)
      StorefrontConfigRepository.startRealtimeSync(context)
    }
  }

  fun clearInMemoryCustomerState() {
    isLoggedIn = false
    lastAuthenticatedUid = null
    viewModeOverride = null
    UserSessionManager.setActiveViewModeOverride(context, null)
    customerName = "Valued Customer"
    customerEmail = ""
    customerPhone = ""
    customerPhotoUrl = null
    cartItems.clear()
    activeOrders = emptyList()
    selectedProductCategory = null
    dismissedAnnouncementId = null
    com.example.util.NotificationHelper.cancelAllNotifications(context)
  }

  fun routeToAuth(
    notice: String? = null,
    destination: AuthDestination = AuthDestination.Login,
    fromOnboarding: Boolean = false
  ) {
    clearInMemoryCustomerState()
    currentTab = NavigationTab.HOME
    authNotice = notice
    cameFromOnboarding = fromOnboarding
    currentAuthDestination = destination
    appFlowState = AppFlowState.AUTH
  }

  fun effectivePortalForRole(
    authorizedRole: String,
    overrideMode: String? = viewModeOverride
  ): AppPortal {
    if (!isSignedInProvider()) return AppPortal.AUTH
    return when (UserSessionManager.normalizeRole(authorizedRole)) {
      UserSessionManager.ROLE_ADMIN -> {
        if (overrideMode == UserSessionManager.ROLE_CUSTOMER) AppPortal.CUSTOMER else AppPortal.ADMIN
      }
      else -> AppPortal.CUSTOMER
    }
  }

  fun routeAfterAuthentication(
    email: String,
    name: String?,
    phone: String?,
    role: String,
    photoUrl: String? = null,
    preserveCustomerViewMode: Boolean = false
  ) {
    val activeUid = AuthRepository.getCurrentUser()?.uid ?: UserSessionManager.getUserId(context)
    val prevUid = lastAuthenticatedUid
    if (!prevUid.isNullOrBlank() && !activeUid.isNullOrBlank() && prevUid != activeUid) {
      cartItems.clear()
      activeOrders = emptyList()
      selectedProductCategory = null
      dismissedAnnouncementId = null
      com.example.util.NotificationHelper.cancelAllNotifications(context)
    }
    if (!activeUid.isNullOrBlank()) {
      lastAuthenticatedUid = activeUid
    }

    UserSessionManager.setOnboardingCompleted(context, true)
    cameFromOnboarding = false
    isLoggedIn = true
    customerEmail = email
    if (!name.isNullOrBlank()) customerName = name
    if (!phone.isNullOrBlank()) customerPhone = phone
    customerPhotoUrl = photoUrl?.takeIf { it.isNotBlank() }
      ?: UserSessionManager.getUserPhotoUrl(context)
      ?: AuthRepository.getCurrentUser()?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
    authNotice = null
    currentAuthDestination = null

    val normalizedRole = UserSessionManager.normalizeRole(role)
    val persistedOverride = if (preserveCustomerViewMode) {
      UserSessionManager.getActiveViewModeOverride(context)
    } else {
      null
    }

    when (AuthRepository.resolvePortal(isSignedIn = true, role = normalizedRole)) {
      AppPortal.ADMIN -> {
        UserSessionManager.setUserRole(context, UserSessionManager.ROLE_ADMIN)
        currentTab = NavigationTab.HOME
        selectedProductCategory = null
        val appliedOverride = if (persistedOverride == UserSessionManager.ROLE_CUSTOMER) {
          UserSessionManager.ROLE_CUSTOMER
        } else {
          null
        }
        viewModeOverride = appliedOverride
        UserSessionManager.setActiveViewModeOverride(context, appliedOverride)
        OrderRepository.refreshSyncMode(context)
        appFlowState = if (appliedOverride == UserSessionManager.ROLE_CUSTOMER) {
          AppFlowState.MAIN
        } else {
          AppFlowState.ADMIN
        }
      }
      AppPortal.CUSTOMER -> {
        UserSessionManager.setUserRole(context, UserSessionManager.ROLE_CUSTOMER)
        viewModeOverride = null
        UserSessionManager.setActiveViewModeOverride(context, null)
        OrderRepository.refreshSyncMode(context)
        currentTab = NavigationTab.HOME
        selectedProductCategory = null
        appFlowState = AppFlowState.MAIN
      }
      AppPortal.AUTH -> {
        routeToAuth()
      }
    }
  }

  fun handleSignOut() {
    UserSessionManager.setOnboardingCompleted(context, true)
    viewModeOverride = null
    UserSessionManager.setActiveViewModeOverride(context, null)
    resolvedSignOut()
    routeToAuth(notice = null, destination = AuthDestination.Login, fromOnboarding = false)
  }

  fun switchToCustomerMode() {
    val authorizedRole = UserSessionManager.normalizeRole(resolvedUserRole())
    if (authorizedRole != UserSessionManager.ROLE_ADMIN) {
      return
    }
    UserSessionManager.setActiveViewModeOverride(context, UserSessionManager.ROLE_CUSTOMER)
    viewModeOverride = UserSessionManager.ROLE_CUSTOMER
    currentTab = NavigationTab.HOME
    selectedProductCategory = null
    OrderRepository.refreshSyncMode(context)
    appFlowState = AppFlowState.MAIN
  }

  fun switchToAdminMode() {
    val authorizedRole = UserSessionManager.normalizeRole(resolvedUserRole())
    if (authorizedRole != UserSessionManager.ROLE_ADMIN) {
      return
    }
    UserSessionManager.setActiveViewModeOverride(context, null)
    viewModeOverride = null
    currentTab = NavigationTab.HOME
    selectedProductCategory = null
    OrderRepository.refreshSyncMode(context)
    appFlowState = AppFlowState.ADMIN
  }

  fun switchBackToOperationsMode() {
    val authorizedRole = UserSessionManager.normalizeRole(resolvedUserRole())
    if (authorizedRole == UserSessionManager.ROLE_ADMIN) {
      switchToAdminMode()
    } else {
      viewModeOverride = null
      UserSessionManager.setActiveViewModeOverride(context, null)
      appFlowState = AppFlowState.MAIN
    }
  }

  fun navigateToTab(tab: NavigationTab) {
    if (!isSignedInProvider()) {
      routeToAuth("Please sign in to continue.")
    } else {
      val authorizedRole = UserSessionManager.normalizeRole(resolvedUserRole())
      when (effectivePortalForRole(authorizedRole)) {
        AppPortal.ADMIN -> appFlowState = AppFlowState.ADMIN
        AppPortal.CUSTOMER -> currentTab = tab
        AppPortal.AUTH -> routeToAuth("Please sign in to continue.")
      }
    }
  }

  // Keep Compose UI state strictly synchronized with FirebaseAuth as source of truth
  if (observeFirebaseAuth) {
    DisposableEffect(Unit) {
      val auth = try {
        FirebaseClient.getAuth(context)
      } catch (_: Exception) {
        null
      }
      val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        if (user == null) {
          clearInMemoryCustomerState()
          OrderRepository.stopFirestoreSync()
          if (appFlowState == AppFlowState.MAIN || appFlowState == AppFlowState.ADMIN) {
            currentTab = NavigationTab.HOME
            authNotice = null
            currentAuthDestination = AuthDestination.Login
            appFlowState = AppFlowState.AUTH
          }
        } else {
          val prevUid = lastAuthenticatedUid
          if (!prevUid.isNullOrBlank() && prevUid != user.uid) {
            clearInMemoryCustomerState()
            OrderRepository.stopFirestoreSync()
          }
          lastAuthenticatedUid = user.uid
          isLoggedIn = true
          fun applyRoleToFlow(resolvedRole: String) {
            val normalized = UserSessionManager.normalizeRole(resolvedRole)
            val targetPortal = when (normalized) {
              UserSessionManager.ROLE_ADMIN -> {
                if (viewModeOverride == UserSessionManager.ROLE_CUSTOMER) AppFlowState.MAIN else AppFlowState.ADMIN
              }
              else -> {
                viewModeOverride = null
                UserSessionManager.setActiveViewModeOverride(context, null)
                AppFlowState.MAIN
              }
            }
            if (appFlowState == AppFlowState.MAIN || appFlowState == AppFlowState.ADMIN) {
              if (appFlowState != targetPortal) {
                if (targetPortal == AppFlowState.MAIN) {
                  currentTab = NavigationTab.HOME
                }
                appFlowState = targetPortal
              }
            }
          }

          applyRoleToFlow(AuthRepository.resolveRoleForUser(context, user))
          OrderRepository.initIfNeeded(context)
          coroutineScope.launch {
            val freshRole = AuthRepository.refreshUserRole(context)
            if (AuthRepository.getCurrentUser()?.uid == user.uid) {
              applyRoleToFlow(freshRole)
            }
          }
        }
      }
      auth?.addAuthStateListener(listener)
      onDispose {
        auth?.removeAuthStateListener(listener)
      }
    }
  }

  var currentLocationAddress by remember {
    mutableStateOf(
      if (LocationHelper.hasLocationPermission(context)) "Detecting current location..."
      else "Location permission needed"
    )
  }

  fun refreshLocation() {
    coroutineScope.launch {
      val detected = LocationHelper.fetchCurrentLocationAddress(context)
      if (detected.isNotBlank()) {
        currentLocationAddress = detected
      }
    }
  }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner, appFlowState) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_STOP -> {
          hasStoppedOnce = true
        }
        Lifecycle.Event.ON_START -> {
          if (hasStoppedOnce) {
            hasStoppedOnce = false
            if (appFlowState == AppFlowState.MAIN || appFlowState == AppFlowState.ADMIN) {
              appRefreshEpoch++
            }
          }
        }
        Lifecycle.Event.ON_RESUME -> {
          if (appFlowState == AppFlowState.MAIN &&
            LocationHelper.hasLocationPermission(context)
          ) {
            refreshLocation()
          }
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { permissions ->
    val locationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (locationGranted) {
      refreshLocation()
    } else {
      currentLocationAddress = "Location permission needed"
    }
  }

  var hasRequestedNotificationPermission by remember { mutableStateOf(false) }
  var hasRequestedLocationPermission by remember { mutableStateOf(false) }
  LaunchedEffect(appFlowState) {
    if (appFlowState != AppFlowState.MAIN && appFlowState != AppFlowState.ADMIN) return@LaunchedEffect

    val neededPermissions = mutableListOf<String>()
    if (!hasRequestedNotificationPermission) {
      hasRequestedNotificationPermission = true
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        if (!LocationHelper.hasNotificationPermission(context)) {
          neededPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
      }
    }
    if (appFlowState == AppFlowState.MAIN && !hasRequestedLocationPermission) {
      hasRequestedLocationPermission = true
      if (!LocationHelper.hasLocationPermission(context)) {
        neededPermissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
        neededPermissions.add(Manifest.permission.ACCESS_COARSE_LOCATION)
      } else {
        refreshLocation()
      }
    }

    if (neededPermissions.isNotEmpty()) {
      permissionLauncher.launch(neededPermissions.toTypedArray())
    }
  }

  // Enforce mandatory Terms & Conditions acceptance before granting access to any app screen
  if (appFlowState != AppFlowState.SPLASH && appFlowState != AppFlowState.TERMS && !termsAcceptedState) {
    LaunchedEffect(appFlowState, termsAcceptedState) {
      appFlowState = AppFlowState.TERMS
    }
  }

  // Hardware / gesture back navigation (no portal switching back handlers)
  if (currentAuthDestination != null ||
    appFlowState == AppFlowState.TERMS ||
    appFlowState == AppFlowState.ONBOARDING ||
    appFlowState == AppFlowState.AUTH ||
    appFlowState == AppFlowState.ADMIN
  ) {
    // Terms, Onboarding, Root Auth, and Admin preserve their own flow; no Back shortcut to Customer Home
  } else if (selectedProductCategory != null) {
    BackHandler {
      selectedProductCategory = null
    }
  } else if (currentTab != NavigationTab.HOME) {
    BackHandler {
      currentTab = NavigationTab.HOME
    }
  }

  // Optional "Switch Account" overlay while already authenticated as Customer
  if (termsAcceptedState && currentAuthDestination != null && appFlowState == AppFlowState.MAIN) {
    AuthCoordinator(
      initialDestination = currentAuthDestination!!,
      initialNotice = authNotice,
      canDismiss = isSignedInProvider(),
      allowGuestBrowse = false,
      onDismiss = {
        if (isSignedInProvider()) {
          authNotice = null
          currentAuthDestination = null
        }
      },
      onAuthComplete = { email, name, phone, role ->
        routeAfterAuthentication(
          email = email,
          name = name,
          phone = phone,
          role = role
        )
      }
    )
    return
  }

  fun proceedAfterTerms(restore: SessionRestoreResult?) {
    when (restore) {
      is SessionRestoreResult.Authenticated -> {
        OrderRepository.initIfNeeded(context)
        routeAfterAuthentication(
          email = restore.email,
          name = restore.fullName,
          phone = restore.phone,
          role = restore.role,
          photoUrl = restore.photoUrl,
          preserveCustomerViewMode = true
        )
      }
      is SessionRestoreResult.SessionExpired -> {
        UserSessionManager.setOnboardingCompleted(context, true)
        routeToAuth(notice = restore.message, destination = AuthDestination.Login)
      }
      is SessionRestoreResult.Unauthenticated, null -> {
        if (!resolvedOnboardingCompleted()) {
          onboardingInitialPage = 0
          appFlowState = AppFlowState.ONBOARDING
        } else {
          routeToAuth(notice = null, destination = AuthDestination.Login)
        }
      }
    }
  }

  // Flow handling: Splash -> Mandatory Terms Gate (if not yet accepted) -> Onboarding or Auth/Portal
  CompositionLocalProvider(LocalStaggerReplayEpoch provides appRefreshEpoch) {
    when (appFlowState) {
    AppFlowState.SPLASH -> {
      SplashScreen(
        onSplashFinished = {
          if (isRestoringSession) return@SplashScreen
          isRestoringSession = true
          coroutineScope.launch {
            try {
              val restore = pendingRestoreDeferred?.await()?.getOrThrow()
                ?: resolvedRestoreSession()
              val accepted = resolvedTermsAccepted()
              termsAcceptedState = accepted
              if (!accepted) {
                pendingRestoreAfterTerms = restore
                hasPendingPostSplashRoute = true
                appFlowState = AppFlowState.TERMS
              } else {
                proceedAfterTerms(restore)
              }
            } catch (e: CancellationException) {
              throw e
            } catch (_: Exception) {
              val accepted = resolvedTermsAccepted()
              termsAcceptedState = accepted
              if (!accepted) {
                pendingRestoreAfterTerms = SessionRestoreResult.Unauthenticated
                hasPendingPostSplashRoute = true
                appFlowState = AppFlowState.TERMS
              } else if (!resolvedOnboardingCompleted()) {
                onboardingInitialPage = 0
                appFlowState = AppFlowState.ONBOARDING
              } else {
                routeToAuth(notice = null, destination = AuthDestination.Login)
              }
            } finally {
              isRestoringSession = false
            }
          }
        }
      )
    }

    AppFlowState.TERMS -> {
      TermsAcceptanceScreen(
        onAccepted = {
          UserSessionManager.setTermsAccepted(context, true)
          termsAcceptedState = true
          if (hasPendingPostSplashRoute) {
            val restore = pendingRestoreAfterTerms
            pendingRestoreAfterTerms = null
            hasPendingPostSplashRoute = false
            proceedAfterTerms(restore)
          } else if (isSignedInProvider()) {
            val role = UserSessionManager.normalizeRole(resolvedUserRole())
            appFlowState = if (role == UserSessionManager.ROLE_ADMIN &&
              viewModeOverride != UserSessionManager.ROLE_CUSTOMER
            ) {
              AppFlowState.ADMIN
            } else {
              AppFlowState.MAIN
            }
          } else if (!resolvedOnboardingCompleted()) {
            onboardingInitialPage = 0
            appFlowState = AppFlowState.ONBOARDING
          } else {
            routeToAuth(notice = null, destination = AuthDestination.Login)
          }
        }
      )
    }

    AppFlowState.ONBOARDING -> {
      OnboardingScreen(
        initialPage = onboardingInitialPage,
        onFinishOnboardingToSignUp = {
          UserSessionManager.setOnboardingCompleted(context, true)
          routeToAuth(
            notice = null,
            destination = AuthDestination.Login,
            fromOnboarding = false
          )
        },
        onSkipToSignUp = {
          UserSessionManager.setOnboardingCompleted(context, true)
          routeToAuth(
            notice = null,
            destination = AuthDestination.Login,
            fromOnboarding = false
          )
        }
      )
    }

    AppFlowState.AUTH -> {
      AuthCoordinator(
        initialDestination = currentAuthDestination ?: AuthDestination.Login,
        initialNotice = authNotice,
        canDismiss = false,
        allowGuestBrowse = false,
        onDismiss = {},
        onBackToOnboarding = if (cameFromOnboarding) {
          {
            onboardingInitialPage = 3
            appFlowState = AppFlowState.ONBOARDING
          }
        } else {
          null
        },
        signUpAction = signUpAction,
        onAuthComplete = { email, name, phone, role ->
          OrderRepository.initIfNeeded(context)
          routeAfterAuthentication(
            email = email,
            name = name,
            phone = phone,
            role = role
          )
        }
      )
    }

    AppFlowState.ADMIN -> {
      val currentRole = UserSessionManager.normalizeRole(resolvedUserRole())
      val hasVerifiedAdminSession = isSignedInProvider() && currentRole == UserSessionManager.ROLE_ADMIN
      if (!hasVerifiedAdminSession) {
        LaunchedEffect(currentRole) {
          routeToAuth()
        }
      } else {
        AdminDashboardScreen(
          onSignOut = { handleSignOut() },
          onSwitchToCustomer = { switchToCustomerMode() }
        )
      }
    }

    AppFlowState.MAIN -> {
      val signedIn = isSignedInProvider()
      val authorizedRole = UserSessionManager.normalizeRole(resolvedUserRole())
      val canSwitchToOperations = authorizedRole == UserSessionManager.ROLE_ADMIN
      val effectivePortal = effectivePortalForRole(authorizedRole)
      if (!signedIn) {
        LaunchedEffect(Unit) {
          routeToAuth()
        }
      } else if (effectivePortal == AppPortal.ADMIN) {
        LaunchedEffect(Unit) {
          appFlowState = AppFlowState.ADMIN
        }
      } else {
        val cartFlyController = rememberCartFlyController()
        val rootView = LocalView.current
        CompositionLocalProvider(LocalCartFlyController provides cartFlyController) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .onGloballyPositioned { coords ->
                cartFlyController.updateOverlayRoot(coords, rootView)
              }
          ) {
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
              Box(modifier = Modifier.fillMaxSize()) {
            val tabStateHolder = rememberSaveableStateHolder()
            Crossfade(
            targetState = currentTab,
            animationSpec = tween(150),
            label = "tab_crossfade"
          ) { tab ->
            tabStateHolder.SaveableStateProvider(tab) {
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
                          selectedOption = null,
                          imageUrl = menuItem.imageUrl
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
                  userPhotoUrl = customerPhotoUrl,
                  isLoggedIn = isLoggedIn,
                  authorizedRole = if (isLoggedIn && signedIn) authorizedRole else null,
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
                  onClearCart = {
                    cartItems.clear()
                  },
                  onBrowseMenus = {
                    currentTab = NavigationTab.HOME
                  },
                  onOrderCreated = { _ ->
                    cartItems.clear()
                    activeOrders = OrderRepository.getActiveOrders(context)
                  },
                  onCheckOrderProgress = { _ ->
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
                  isLoggedIn = isLoggedIn,
                  userName = customerName,
                  userEmail = customerEmail,
                  userPhone = customerPhone,
                  userPhotoUrl = customerPhotoUrl,
                  cartItemCount = cartItemCount,
                  currentAddress = currentLocationAddress,
                  onAddressUpdated = { updatedAddress ->
                    if (updatedAddress.isNotBlank()) currentLocationAddress = updatedAddress
                  },
                  onProfileUpdated = { updatedName, updatedPhone ->
                    if (updatedName.isNotBlank()) customerName = updatedName
                    if (updatedPhone.isNotBlank()) customerPhone = updatedPhone
                  },
                  switchableOperationsRole = if (isLoggedIn && signedIn && canSwitchToOperations) authorizedRole else null,
                  onSwitchBackToOperationsRole = { switchBackToOperationsMode() },
                  onLogout = { handleSignOut() },
                  onAccountDeleted = {
                    UserSessionManager.setOnboardingCompleted(context, true)
                    viewModeOverride = null
                    UserSessionManager.setActiveViewModeOverride(context, null)
                    routeToAuth(
                      notice = "Your account has been permanently deleted.",
                      destination = AuthDestination.Login,
                      fromOnboarding = false
                    )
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
                  onReorder = { orderId ->
                    val pastOrder = OrderRepository.getPastOrders(context).find { it.id == orderId || it.orderNumber == orderId }
                    val fallbackCancelled = OrderRepository.getCancelledOrders(context).find { it.orderId == orderId || it.orderNumber == orderId }
                    val itemsToRestore = pastOrder?.items ?: fallbackCancelled?.items.orEmpty()
                    if (itemsToRestore.isNotEmpty()) {
                      itemsToRestore.forEach { pastItem ->
                        val existingIndex = cartItems.indexOfFirst { it.id == pastItem.id }
                        if (existingIndex >= 0) {
                          val current = cartItems[existingIndex]
                          cartItems[existingIndex] = current.copy(quantity = current.quantity + pastItem.quantity)
                        } else {
                          cartItems.add(pastItem)
                        }
                      }
                      currentTab = NavigationTab.CART
                    } else {
                      currentTab = NavigationTab.HOME
                    }
                  },
                  cartItemCount = cartItemCount
                )
              }
            }
            }
          }

          val popupAnnouncement = activeAnnouncement
          if (popupAnnouncement != null &&
            popupAnnouncement.isActive &&
            popupAnnouncement.title.isNotBlank() &&
            popupAnnouncement.id != dismissedAnnouncementId
          ) {
            CustomerAnnouncementPopupDialog(
              announcement = popupAnnouncement,
              onDismiss = {
                dismissedAnnouncementId = popupAnnouncement.id
                UserSessionManager.markAnnouncementDismissed(context, popupAnnouncement.id)
              },
              onActionClick = { linkedProductId ->
                dismissedAnnouncementId = popupAnnouncement.id
                UserSessionManager.markAnnouncementDismissed(context, popupAnnouncement.id)
                selectedProductCategory = linkedProductId
              }
            )
          }
          }
            }

            CartFlyOverlayLayer(controller = cartFlyController)
          }
        }
      }
    }
    }
  }
}
