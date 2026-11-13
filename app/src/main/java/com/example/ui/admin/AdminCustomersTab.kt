package com.example.ui.admin

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.FirebaseAuthResult
import com.example.data.GoogleAuthHelper
import com.example.data.UserSessionManager
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirestoreOrder
import com.example.data.firebase.FirestoreOrderRepository
import com.example.data.firebase.FirestoreUserProfile
import com.example.data.firebase.FirestoreUserRepository
import com.example.data.firebase.UiState
import com.example.ui.auth.GoogleSignInButton
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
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
  var searchQuery by remember { mutableStateOf("") }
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

  val isAuthorizedAdmin = remember(currentUser) {
    val email = currentUser?.email
    currentUser != null && UserSessionManager.isWhitelistedAdminEmail(email)
  }

  LaunchedEffect(currentUser?.uid, isAuthorizedAdmin, retryTrigger) {
    if (!isAuthorizedAdmin) {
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
        .filter { !it.role.equals("ADMIN", ignoreCase = true) }
        .map { user ->
          val key = user.uid.ifBlank { user.id }
          RegisteredCustomerSummary(
            profile = user,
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
        customersState = UiState.Error(
          rootError.message ?: "Unable to load registered customers from Cloud Firestore."
        )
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
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column {
        Text(
          text = "Registered Customers",
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = TextOnSurface
        )
        Text(
          text = "Customer accounts & total orders since registration",
          fontSize = 11.5.sp,
          color = TextSubdued
        )
      }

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

    if (!isAuthorizedAdmin) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier
          .fillMaxWidth()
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

          if (authError != null) {
            Text(
              text = authError!!,
              fontSize = 12.sp,
              color = Color(0xFFDC2626),
              textAlign = TextAlign.Center
            )
          }

          GoogleSignInButton(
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
                        fallbackName = result.displayName
                      )
                    ) {
                      is FirebaseAuthResult.Success -> {
                        isSigningIn = false
                        if (!UserSessionManager.isWhitelistedAdminEmail(fbResult.email)) {
                          authError = "${fbResult.email} is not registered as an Admin account."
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
      return@Column
    }

    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      placeholder = { Text("Search customer name, phone, or email", fontSize = 13.sp) },
      leadingIcon = {
        Icon(Icons.Default.Search, contentDescription = null, tint = BrandBlue)
      },
      trailingIcon = {
        if (searchQuery.isNotBlank()) {
          IconButton(onClick = { searchQuery = "" }) {
            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = TextSubdued)
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      colors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = SurfacePure,
        unfocusedContainerColor = SurfacePure,
        focusedBorderColor = BrandBlue,
        unfocusedBorderColor = BorderMuted
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("admin_customers_search_input")
    )

    when (val state = customersState) {
      is UiState.Loading -> {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentAlignment = Alignment.Center
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            CircularProgressIndicator(color = BrandBlue)
            Text(
              text = "Loading registered customers...",
              fontSize = 13.sp,
              color = TextSubdued
            )
          }
        }
      }

      is UiState.Error -> {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentAlignment = Alignment.Center
        ) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfacePure,
            border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = Color(0xFFDC2626),
                modifier = Modifier.size(36.dp)
              )
              Text(
                text = "Could Not Load Customers",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = TextOnSurface
              )
              Text(
                text = state.message,
                fontSize = 12.sp,
                color = TextSubdued,
                textAlign = TextAlign.Center
              )
              Button(
                onClick = { retryTrigger++ },
                colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                shape = RoundedCornerShape(10.dp)
              ) {
                Text("Retry", fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }

      is UiState.Empty -> {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
          contentAlignment = Alignment.Center
        ) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfacePure,
            border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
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
                text = "When customers sign in and register on the app, their names and total order counts will appear here.",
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
        val query = searchQuery.trim().lowercase()
        val filtered = remember(state.data, query) {
          if (query.isBlank()) {
            state.data
          } else {
            state.data.filter {
              it.profile.fullName.lowercase().contains(query) ||
                it.profile.phone.lowercase().contains(query) ||
                it.profile.email.lowercase().contains(query)
            }
          }
        }

        if (filtered.isEmpty()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "No customers match \"$searchQuery\"",
              fontSize = 13.sp,
              color = TextSubdued
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .testTag("admin_registered_customers_list"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            items(
              items = filtered,
              key = { it.profile.uid.ifBlank { it.profile.id } }
            ) { summary ->
              RegisteredCustomerRowCard(summary = summary)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RegisteredCustomerRowCard(
  summary: RegisteredCustomerSummary
) {
  val user = summary.profile
  val uidKey = user.uid.ifBlank { user.id }
  val registeredDateText = remember(user.createdAt) {
    val millis = user.createdAt?.toDate()?.time
    if (millis != null && millis > 0L) {
      "Joined ${DateFormat.format("MMM d, yyyy", millis)}"
    } else {
      null
    }
  }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("customer_row_$uidKey")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Surface(
          shape = CircleShape,
          color = BrandBlue.copy(alpha = 0.12f),
          modifier = Modifier.size(44.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Default.Person,
              contentDescription = user.fullName,
              tint = BrandBlue,
              modifier = Modifier.size(22.dp)
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = user.fullName.ifBlank { "Registered Customer" },
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )

          if (user.phone.isNotBlank()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier.padding(top = 2.dp)
            ) {
              Icon(
                imageVector = Icons.Default.Phone,
                contentDescription = null,
                tint = TextSubdued,
                modifier = Modifier.size(12.dp)
              )
              Text(
                text = user.phone,
                fontSize = 12.sp,
                color = TextSubdued,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          } else if (user.email.isNotBlank()) {
            Text(
              text = user.email,
              fontSize = 11.5.sp,
              color = TextSubdued,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(top = 2.dp)
            )
          }

          if (registeredDateText != null) {
            Text(
              text = registeredDateText,
              fontSize = 11.sp,
              color = TextSubdued.copy(alpha = 0.85f),
              modifier = Modifier.padding(top = 2.dp)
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
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
          Text(
            text = "${summary.totalOrders}",
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            color = BrandBlue
          )
          Text(
            text = if (summary.totalOrders == 1) "order" else "orders",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSubdued
          )
        }
      }
    }
  }
}
