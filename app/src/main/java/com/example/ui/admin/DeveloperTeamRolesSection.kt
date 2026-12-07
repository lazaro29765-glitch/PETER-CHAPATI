package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AuthRepository
import com.example.data.UserSessionManager
import com.example.data.firebase.AppError
import com.example.data.firebase.AppErrorMapper
import com.example.data.firebase.ErrorContext
import com.example.data.firebase.FirestoreRoleAssignment
import com.example.data.firebase.FirestoreUserProfile
import com.example.data.firebase.FirestoreUserRepository
import com.example.ui.components.AppInlineErrorBanner
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@Composable
fun DeveloperTeamRolesSection(
  skipRepositoryInitForTest: Boolean = false,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  var targetEmail by remember { mutableStateOf("") }
  var selectedRole by remember { mutableStateOf(UserSessionManager.ROLE_STAFF) }
  var isSubmitting by remember { mutableStateOf(false) }
  var statusMessage by remember { mutableStateOf<String?>(null) }
  var errorBanner by remember { mutableStateOf<AppError?>(null) }
  var roleAssignments by remember { mutableStateOf<List<FirestoreRoleAssignment>>(emptyList()) }
  var registeredUsers by remember { mutableStateOf<List<FirestoreUserProfile>>(emptyList()) }

  LaunchedEffect(skipRepositoryInitForTest) {
    if (skipRepositoryInitForTest) return@LaunchedEffect
    val user = AuthRepository.getCurrentUser() ?: return@LaunchedEffect
    if (!AuthRepository.isAuthorizedDeveloper(context, user)) return@LaunchedEffect
    val repo = FirestoreUserRepository(context)
    launch {
      repo.observeRoleAssignments()
        .catch { e -> if (e is CancellationException) throw e }
        .collect { list -> roleAssignments = list }
    }
    launch {
      repo.observeAllUsers()
        .catch { e -> if (e is CancellationException) throw e }
        .collect { users -> registeredUsers = users }
    }
  }

  LaunchedEffect(statusMessage) {
    if (statusMessage != null) {
      delay(3500L)
      statusMessage = null
    }
  }

  fun handleAssignRole() {
    if (isSubmitting) return
    val cleanEmail = targetEmail.trim().lowercase()
    if (!AuthRepository.isValidEmail(cleanEmail)) {
      errorBanner = AppError(
        title = "Invalid Email",
        message = "Please enter a valid Google or verified account email address.",
        category = com.example.data.firebase.ErrorCategory.VALIDATION,
        canRetry = false
      )
      return
    }

    isSubmitting = true
    errorBanner = null
    statusMessage = null
    coroutineScope.launch {
      val actor = AuthRepository.getCurrentUser()
      val result = FirestoreUserRepository(context).assignUserRoleByEmail(
        email = cleanEmail,
        role = selectedRole,
        actorUid = actor?.uid.orEmpty(),
        actorEmail = actor?.email.orEmpty()
      )
      isSubmitting = false
      result.onSuccess {
        val label = when (selectedRole) {
          UserSessionManager.ROLE_DEVELOPER -> "Developer"
          UserSessionManager.ROLE_STAFF -> "Staff"
          else -> "Customer"
        }
        statusMessage = "$cleanEmail is now assigned as $label."
        targetEmail = ""
      }.onFailure { throwable ->
        errorBanner = AppErrorMapper.fromThrowable(throwable, ErrorContext.ADMIN_SETTINGS)
      }
    }
  }

  fun handleRemoveRole(email: String) {
    if (isSubmitting) return
    isSubmitting = true
    errorBanner = null
    coroutineScope.launch {
      val result = FirestoreUserRepository(context).removeRoleAssignment(email)
      isSubmitting = false
      result.onSuccess {
        statusMessage = "Removed elevated role for ${email.trim().lowercase()}."
      }.onFailure { throwable ->
        errorBanner = AppErrorMapper.fromThrowable(throwable, ErrorContext.ADMIN_SETTINGS)
      }
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("developer_team_roles_section"),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Guidance Card
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = Color(0xFFEFF6FF),
      border = BorderStroke(1.dp, BrandBlue.copy(alpha = 0.25f)),
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 0, triggerKey = "dev_roles_help")
        .testTag("developer_role_help_card")
    ) {
      Row(
        modifier = Modifier.padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
      ) {
        Icon(
          imageVector = Icons.Default.Security,
          contentDescription = null,
          tint = BrandBlue,
          modifier = Modifier.size(20.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = "How Team Roles Work",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          Text(
            text = "Assign a verified Google account email as Staff (orders, analytics, customers, QR scan) or Developer (menus, images, banners, settings & roles). When they sign in with Google Sign-In, their mode opens automatically.",
            fontSize = 12.sp,
            color = TextSubdued,
            lineHeight = 17.sp
          )
        }
      }
    }

    // Assign Role Form Card
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 1, triggerKey = "dev_roles_assign")
        .testTag("developer_team_roles_card")
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.PersonAdd,
            contentDescription = null,
            tint = BrandBlue,
            modifier = Modifier.size(20.dp)
          )
          Text(
            text = "Add Staff or Developer",
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
        }

        if (errorBanner != null) {
          AppInlineErrorBanner(
            title = errorBanner!!.title,
            message = errorBanner!!.message,
            onDismiss = { errorBanner = null },
            testTag = "developer_role_error_banner"
          )
        }

        if (statusMessage != null) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFECFDF5),
            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.35f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("developer_role_saved_banner")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF059669),
                modifier = Modifier.size(18.dp)
              )
              Text(
                text = statusMessage!!,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF047857)
              )
            }
          }
        }

        OutlinedTextField(
          value = targetEmail,
          onValueChange = {
            targetEmail = it
            if (errorBanner != null) errorBanner = null
          },
          label = { Text("Team member's Google email") },
          placeholder = { Text("staffmember@gmail.com") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("developer_role_email_input")
        )

        if (registeredUsers.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Quick pick from registered users",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = TextSubdued
            )
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              items(
                items = registeredUsers.filter { it.email.isNotBlank() }.take(10),
                key = { it.uid.ifBlank { it.email } }
              ) { user ->
                Surface(
                  onClick = { targetEmail = user.email.trim().lowercase() },
                  shape = RoundedCornerShape(9999.dp),
                  color = BackgroundCream,
                  border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.8f)),
                  modifier = Modifier
                    .heightIn(min = 36.dp)
                    .testTag("developer_registered_user_chip_${user.uid.ifBlank { user.email }}")
                ) {
                  Text(
                    text = user.fullName.ifBlank { user.email },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = TextOnSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                  )
                }
              }
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Select Mode",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextOnSurface
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf(
              Triple(UserSessionManager.ROLE_STAFF, "Staff", "developer_role_chip_staff"),
              Triple(UserSessionManager.ROLE_DEVELOPER, "Developer", "developer_role_chip_developer"),
              Triple(UserSessionManager.ROLE_CUSTOMER, "Customer", "developer_role_chip_customer")
            ).forEach { (roleValue, label, chipTag) ->
              val isSelected = selectedRole == roleValue
              FilterChip(
                selected = isSelected,
                onClick = { selectedRole = roleValue },
                label = {
                  Text(
                    text = label,
                    fontSize = 12.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = BrandBlue,
                  selectedLabelColor = Color.White
                ),
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag(chipTag)
              )
            }
          }
        }

        Button(
          onClick = { handleAssignRole() },
          enabled = !isSubmitting,
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(vertical = 12.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("developer_assign_role_button")
        ) {
          Text(
            text = if (isSubmitting) "Saving Role..." else "Assign Role",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }
    }

    // Current Assignments Card
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 2, triggerKey = "dev_roles_list")
        .testTag("developer_role_assignment_list")
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Default.AdminPanelSettings,
              contentDescription = null,
              tint = BrandBlue,
              modifier = Modifier.size(20.dp)
            )
            Text(
              text = "Assigned Team Members",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
          }

          Surface(
            shape = RoundedCornerShape(9999.dp),
            color = SecondaryContainer
          ) {
            Text(
              text = "${roleAssignments.size}",
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = TextSubdued,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
            )
          }
        }

        if (roleAssignments.isEmpty()) {
          Text(
            text = "No extra Staff or Developer emails assigned yet. Owner developer accounts remain active automatically.",
            fontSize = 12.sp,
            color = TextSubdued,
            lineHeight = 17.sp
          )
        } else {
          roleAssignments.forEachIndexed { index, assignment ->
            if (index > 0) {
              HorizontalDivider(color = BorderMuted.copy(alpha = 0.5f))
            }
            val cleanEmail = assignment.email.trim().lowercase()
            val normalizedRole = UserSessionManager.normalizeRole(assignment.role)
            val isBootstrapOwner = UserSessionManager.isWhitelistedDeveloperEmail(cleanEmail)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .staggeredEntrance(index = index.coerceAtMost(5), triggerKey = cleanEmail)
                .padding(vertical = 4.dp)
                .testTag("developer_role_row_$cleanEmail"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                Text(
                  text = cleanEmail,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = TextOnSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Surface(
                  shape = RoundedCornerShape(9999.dp),
                  color = when (normalizedRole) {
                    UserSessionManager.ROLE_DEVELOPER -> BrandBlue.copy(alpha = 0.12f)
                    UserSessionManager.ROLE_STAFF -> Color(0xFFDCFCE7)
                    else -> SecondaryContainer
                  }
                ) {
                  Text(
                    text = when (normalizedRole) {
                      UserSessionManager.ROLE_DEVELOPER -> "Developer"
                      UserSessionManager.ROLE_STAFF -> "Staff"
                      else -> "Customer"
                    },
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = when (normalizedRole) {
                      UserSessionManager.ROLE_DEVELOPER -> BrandBlue
                      UserSessionManager.ROLE_STAFF -> Color(0xFF047857)
                      else -> TextSubdued
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                  )
                }
              }

              if (!isBootstrapOwner) {
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                  onClick = { handleRemoveRole(cleanEmail) },
                  enabled = !isSubmitting,
                  modifier = Modifier
                    .size(48.dp)
                    .testTag("developer_remove_role_$cleanEmail")
                ) {
                  Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Remove role for $cleanEmail",
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(20.dp)
                  )
                }
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(4.dp))
  }
}
