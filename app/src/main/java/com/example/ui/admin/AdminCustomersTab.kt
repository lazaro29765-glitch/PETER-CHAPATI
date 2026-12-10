package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.AuthRepository
import com.example.data.FirebaseAuthResult
import com.example.data.GoogleAuthHelper
import com.example.data.UserSessionManager
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorCategory
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirestoreOrder
import com.example.data.firebase.FirestoreOrderRepository
import com.example.data.firebase.FirestoreUserProfile
import com.example.data.firebase.FirestoreUserRepository
import com.example.data.firebase.UiState
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.components.AppErrorCard
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.UserAvatar
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import com.example.util.NetworkConnectivityObserver
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class RegisteredCustomerSummary(
  val profile: FirestoreUserProfile,
  val totalOrders: Int
)

@Composable
fun AdminCustomersTab(
  externalRefreshTrigger: Int = 0,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var currentUser by remember {
    mutableStateOf(
      try {
        FirebaseClient.getAuth().currentUser
      } catch (_: Exception) {
        null
      }
    )
  }
  var authError by remember { mutableStateOf<String?>(null) }
  var isSigningIn by remember { mutableStateOf(false) }
  var retryTrigger by remember { mutableIntStateOf(0) }
  val isInternetAvailable by NetworkConnectivityObserver.rememberIsInternetAvailable()
  var customersState by remember {
    mutableStateOf<UiState<List<RegisteredCustomerSummary>>>(UiState.Loading)
  }

  DisposableEffect(Unit) {
    val auth = try {
      FirebaseClient.getAuth()
    } catch (_: Exception) {
      null
    }
    if (auth == null) {
      onDispose { }
    } else {
      val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        currentUser = firebaseAuth.currentUser
      }
      auth.addAuthStateListener(listener)
      onDispose {
        auth.removeAuthStateListener(listener)
      }
    }
  }

  var isAuthorizedOperations by remember(currentUser) {
    mutableStateOf(AuthRepository.isAuthorizedAdmin(context, currentUser))
  }

  LaunchedEffect(currentUser?.uid) {
    val user = currentUser
    isAuthorizedOperations = AuthRepository.isAuthorizedAdmin(context, user)
    if (user != null && user.isEmailVerified) {
      val refreshed = AuthRepository.refreshUserRole(context)
      isAuthorizedOperations = refreshed == UserSessionManager.ROLE_ADMIN
    }
  }

  LaunchedEffect(currentUser?.uid, isAuthorizedOperations, retryTrigger, externalRefreshTrigger) {
    if (!isAuthorizedOperations) {
      return@LaunchedEffect
    }
    customersState = UiState.Loading
    val userRepo = FirestoreUserRepository(context)
    val orderRepo = FirestoreOrderRepository(context)

    combine(
      userRepo.observeAllUsers(),
      orderRepo.observeAllOrders()
    ) { users: List<FirestoreUserProfile>, orders: List<FirestoreOrder> ->
      val countsByUid = orders
        .filter { it.userId.isNotBlank() }
        .groupingBy { it.userId }
        .eachCount()

      users
        .map { user ->
          val key = user.uid.ifBlank { user.id }
          val resolvedRole = if (UserSessionManager.isWhitelistedAdminEmail(user.email)) {
            UserSessionManager.ROLE_ADMIN
          } else {
            UserSessionManager.normalizeRole(user.role)
          }
          RegisteredCustomerSummary(
            profile = user.copy(role = resolvedRole),
            totalOrders = countsByUid[key] ?: 0
          )
        }
    }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        val appError = AppErrorMapper.fromThrowable(rootError, ErrorContext.ADMIN_CUSTOMERS)
        customersState = UiState.Error(appError.message)
      }
      .collect { list ->
        customersState = if (list.isEmpty()) UiState.Empty else UiState.Success(list)
      }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 20.dp, vertical = 10.dp)
      .testTag("admin_customers_tab"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 0),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = "Customers",
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = TextOnSurface
      )

      if (customersState is UiState.Success) {
        val list = (customersState as UiState.Success<List<RegisteredCustomerSummary>>).data
        Surface(
          shape = RoundedCornerShape(9999.dp),
          color = BrandBlue.copy(alpha = 0.1f)
        ) {
          Text(
            text = "${list.size} Users",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = BrandBlue,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          )
        }
      }
    }

    if (!isAuthorizedOperations) {
      val gateScrollState = rememberScrollState()
      val gateWeightModifier = Modifier
        .fillMaxWidth()
        .weight(1f)
      ScrollRevealContainer(scrollState = gateScrollState) { viewportModifier ->
        Column(
          modifier = gateWeightModifier
            .then(viewportModifier)
            .verticalScroll(gateScrollState)
        ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier
          .fillMaxWidth()
          .staggeredEntrance(index = 1, triggerKey = "customers_auth_gate")
          .testTag("admin_customers_auth_gate")
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = BrandBlue.copy(alpha = 0.12f),
            modifier = Modifier.size(52.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Default.People,
                contentDescription = "Admin customer directory",
                tint = BrandBlue,
                modifier = Modifier.size(26.dp)
              )
            }
          }

          Text(
            text = if (currentUser == null) "Admin Sign-In Required" else "Admin Account Required",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = if (currentUser == null) {
              "Sign in with your authorized Admin Google account to view registered customers and their order counts."
            } else {
              "Signed in as ${currentUser?.email ?: "guest"}. Please sign in with an authorized Admin Google account."
            },
            fontSize = 12.5.sp,
            color = TextSubdued,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
          )

          if (authError != null || !isInternetAvailable) {
            val isNetworkAuthErr = !isInternetAvailable || (authError?.let {
              it.contains("internet", ignoreCase = true) ||
                it.contains("network", ignoreCase = true) ||
                it.contains("connection", ignoreCase = true) ||
                it.contains("offline", ignoreCase = true)
            } == true)
            AppInlineErrorBanner(
              title = if (isNetworkAuthErr) "No Internet Connection" else null,
              message = authError?.let { AppErrorMapper.sanitizeMessage(it) }
                ?: "Connect to the internet to sign in and view registered customers.",
              isNetworkError = isNetworkAuthErr,
              onDismiss = if (authError != null) { { authError = null } } else null,
              testTag = "admin_customers_auth_error_banner"
            )
          }

          GoogleSignInButton(
            isLoading = isSigningIn,
            onClick = {
              if (isSigningIn) return@GoogleSignInButton
              isSigningIn = true
              authError = null
              coroutineScope.launch {
                when (val result = GoogleAuthHelper.signInWithGoogle(context)) {
                  is GoogleAuthHelper.GoogleAuthResult.Success -> {
                    when (
                      val fbResult = AuthRepository.signInWithGoogleIdToken(
                        context = context,
                        idToken = result.idToken,
                        fallbackEmail = result.email,
                        fallbackName = result.displayName,
                        fallbackPhotoUrl = result.profilePictureUri
                      )
                    ) {
                      is FirebaseAuthResult.Success -> {
                        isSigningIn = false
                        val normalizedRole = UserSessionManager.normalizeRole(fbResult.role)
                        val allowed = normalizedRole == UserSessionManager.ROLE_ADMIN
                        if (!allowed) {
                          authError = "${fbResult.email} is not an authorized verified Admin account."
                        } else {
                          isAuthorizedOperations = true
                        }
                      }
                      is FirebaseAuthResult.Error -> {
                        isSigningIn = false
                        authError = fbResult.message
                      }
                    }
                  }
                  is GoogleAuthHelper.GoogleAuthResult.ConfigurationRequired -> {
                    isSigningIn = false
                    authError = result.message
                  }
                  is GoogleAuthHelper.GoogleAuthResult.Error -> {
                    isSigningIn = false
                    authError = result.message
                  }
                  is GoogleAuthHelper.GoogleAuthResult.Cancelled -> {
                    isSigningIn = false
                  }
                }
              }
            },
            text = if (isSigningIn) "Signing in..." else "Sign in with Google",
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
          )
        }
      }
      }
      }
      return@Column
    }

    if (!isInternetAvailable && customersState !is UiState.Success) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
      ) {
        AppErrorCard(
          error = AppError(
            title = "No Internet Connection",
            message = "Connect to the internet to load registered customers and order counts.",
            category = ErrorCategory.NETWORK,
            actionLabel = "Try Again",
            canRetry = true
          ),
          onPrimaryAction = { retryTrigger++ },
          showSupportOption = true,
          cardTestTag = "admin_customers_error_card",
          primaryActionTestTag = "admin_customers_retry_button"
        )
      }
      return@Column
    }

    when (val state = customersState) {
      is UiState.Loading -> {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState()),
          contentAlignment = Alignment.Center
        ) {
          CircularProgressIndicator(
            color = BrandBlue,
            strokeWidth = 3.dp,
            modifier = Modifier
              .size(36.dp)
              .semantics { contentDescription = "Loading registered customers" }
              .testTag("admin_customers_loading_loader")
          )
        }
      }

      is UiState.Error -> {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState()),
          contentAlignment = Alignment.Center
        ) {
          AppErrorCard(
            error = AppError(
              title = "Could Not Load Customers",
              message = AppErrorMapper.sanitizeMessage(
                state.message,
                fallback = "We couldn't load registered customers right now. Please try again."
              ),
              category = ErrorCategory.NETWORK,
              actionLabel = "Try Again",
              canRetry = true
            ),
            onPrimaryAction = { retryTrigger++ },
            showSupportOption = true,
            cardTestTag = "admin_customers_error_card",
            primaryActionTestTag = "admin_customers_retry_button"
          )
        }
      }

      is UiState.Empty -> {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState()),
          contentAlignment = Alignment.Center
        ) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfacePure,
            border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
            modifier = Modifier
              .fillMaxWidth()
              .staggeredEntrance(index = 1, triggerKey = "customers_empty")
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = Icons.Default.People,
                contentDescription = null,
                tint = BrandBlue,
                modifier = Modifier.size(44.dp)
              )
              Text(
                text = "No Registered Customers Yet",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Text(
                text = "When customers sign in and register on the app, their names and order counts will appear here.",
                fontSize = 12.sp,
                color = TextSubdued,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp
              )
            }
          }
        }
      }

      is UiState.Success -> {
        val customersListState = rememberLazyListState()
        val listWeightModifier = Modifier
          .fillMaxWidth()
          .weight(1f)
        ScrollRevealContainer(listState = customersListState) { viewportModifier ->
          LazyColumn(
            state = customersListState,
            modifier = listWeightModifier
              .then(viewportModifier)
              .testTag("admin_registered_customers_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            itemsIndexed(
              items = state.data,
              key = { _, it -> it.profile.uid.ifBlank { it.profile.id } },
              contentType = { _, _ -> "registered_customer" }
            ) { idx, summary ->
              val rowKey = summary.profile.uid.ifBlank { summary.profile.id }
              RegisteredCustomerRowCard(
                summary = summary,
                modifier = Modifier.staggeredEntrance(
                  index = if (idx < 5) 1 + idx else 1,
                  triggerKey = rowKey
                )
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun RegisteredCustomerRowCard(
  summary: RegisteredCustomerSummary,
  modifier: Modifier = Modifier
) {
  val user = summary.profile
  val uidKey = user.uid.ifBlank { user.id }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
    modifier = modifier
      .fillMaxWidth()
      .testTag("customer_row_$uidKey")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      val displayName = user.fullName.ifBlank {
        user.email.substringBefore("@").ifBlank { "Registered Customer" }
      }
      val normalizedRole = if (UserSessionManager.isWhitelistedAdminEmail(user.email)) {
        UserSessionManager.ROLE_ADMIN
      } else {
        UserSessionManager.normalizeRole(user.role)
      }
      val (roleLabel, badgeResId, tagBgColor, tagTextColor, tagBorderColor) = when (normalizedRole) {
        UserSessionManager.ROLE_ADMIN -> CustomerRoleVisualStyle(
          label = "Admin",
          badgeRes = R.drawable.ic_verified_badge_gold,
          backgroundColor = Color(0xFFFEF3C7),
          textColor = Color(0xFFB45309),
          borderColor = Color(0xFFF59E0B).copy(alpha = 0.35f)
        )
        else -> CustomerRoleVisualStyle(
          label = "Customer",
          badgeRes = R.drawable.ic_verified_badge_blue,
          backgroundColor = BrandBlue.copy(alpha = 0.10f),
          textColor = BrandBlue,
          borderColor = BrandBlue.copy(alpha = 0.25f)
        )
      }

      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        UserAvatar(
          name = displayName,
          photoUrl = user.photoUrl,
          size = 44.dp,
          contentDescription = "$displayName user icon",
          modifier = Modifier.testTag("customer_user_icon_$uidKey")
        )

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Text(
              text = displayName,
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextOnSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false)
            )
            Image(
              painter = painterResource(id = badgeResId),
              contentDescription = "$roleLabel verified badge",
              contentScale = ContentScale.Fit,
              modifier = Modifier
                .size(17.dp)
                .testTag("customer_verified_badge_$uidKey")
            )
          }

          Surface(
            shape = RoundedCornerShape(9999.dp),
            color = tagBgColor,
            border = BorderStroke(1.dp, tagBorderColor),
            modifier = Modifier.testTag("customer_role_tag_$uidKey")
          ) {
            Text(
              text = roleLabel,
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              color = tagTextColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.width(10.dp))

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = BackgroundCream,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier.testTag("customer_order_count_$uidKey")
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
          Text(
            text = "${summary.totalOrders}",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = BrandBlue
          )
          Text(
            text = if (summary.totalOrders == 1) "order" else "orders",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSubdued
          )
        }
      }
    }
  }
}

private data class CustomerRoleVisualStyle(
  val label: String,
  val badgeRes: Int,
  val backgroundColor: Color,
  val textColor: Color,
  val borderColor: Color
)
