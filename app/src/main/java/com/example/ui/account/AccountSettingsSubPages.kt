package com.example.ui.account

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MobilePaymentNetwork
import com.example.data.SavedPaymentMethod
import com.example.ui.components.PaymentNetworkIcon
import com.example.ui.components.ScrollRevealContainer
import com.example.ui.components.UserAvatar
import com.example.ui.components.staggeredEntrance
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.CartInkPrimary
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import java.util.UUID

enum class AccountSubPage {
  NONE,
  INVITE_FRIENDS,
  SAVED_PAYMENT_METHODS,
  EDIT_PROFILE,
  PRIVACY
}

@Composable
private fun SettingsSubPageScaffold(
  title: String,
  subtitle: String = "",
  triggerKey: Any,
  onBack: () -> Unit,
  pageTestTag: String,
  applySystemBarsPadding: Boolean = true,
  content: @Composable ColumnScope.() -> Unit
) {
  BackHandler(onBack = onBack)

  val subPageScrollState = rememberScrollState()
  ScrollRevealContainer(scrollState = subPageScrollState) { viewportModifier ->
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(SurfacePure)
      .then(if (applySystemBarsPadding) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
      .then(viewportModifier)
      .verticalScroll(subPageScrollState)
      .padding(bottom = 28.dp)
      .testTag(pageTestTag)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .staggeredEntrance(index = 0, triggerKey = triggerKey)
        .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Surface(
        shape = CircleShape,
        color = SurfacePure,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.6f)),
        modifier = Modifier.size(48.dp)
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .fillMaxSize()
            .testTag("settings_subpage_back_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back to Settings",
            tint = TextOnSurface,
            modifier = Modifier.size(20.dp)
          )
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          fontSize = 21.sp,
          fontWeight = FontWeight.Bold,
          color = CartInkPrimary,
          letterSpacing = (-0.4).sp
        )
        if (subtitle.isNotBlank()) {
          Text(
            text = subtitle,
            fontSize = 12.5.sp,
            color = TextSubdued,
            modifier = Modifier.padding(top = 2.dp)
          )
        }
      }
    }

    content()
  }
  }
}

@Composable
fun SavedPaymentMethodsFullPage(
  savedMethods: List<SavedPaymentMethod>,
  onAddOrUpdateMethod: (SavedPaymentMethod) -> Unit,
  onRemoveMethod: (String) -> Unit,
  onSetDefaultMethod: (String) -> Unit,
  onBack: () -> Unit
) {
  var editingMethodId by remember { mutableStateOf<String?>(null) }
  var selectedNetwork by remember { mutableStateOf(MobilePaymentNetwork.MIXX_BY_YAS) }
  var phoneInput by remember { mutableStateOf("") }
  var nameInput by remember { mutableStateOf("") }
  var makeDefault by remember { mutableStateOf(true) }
  var formError by remember { mutableStateOf<String?>(null) }
  var statusFeedback by remember { mutableStateOf<String?>(null) }

  fun resetForm() {
    editingMethodId = null
    selectedNetwork = MobilePaymentNetwork.MIXX_BY_YAS
    phoneInput = ""
    nameInput = ""
    makeDefault = savedMethods.isEmpty()
    formError = null
  }

  SettingsSubPageScaffold(
    title = "Payment method",
    triggerKey = AccountSubPage.SAVED_PAYMENT_METHODS,
    onBack = onBack,
    pageTestTag = "saved_payments_page_root"
  ) {
    // Section 1: Saved numbers list
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .staggeredEntrance(index = 1, triggerKey = AccountSubPage.SAVED_PAYMENT_METHODS),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      if (savedMethods.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = SurfacePure,
          border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_payments_empty_state")
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 18.dp, horizontal = 16.dp)
          ) {
            Text(
              text = "No saved numbers",
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Medium,
              color = TextSubdued
            )
          }
        }
      } else {
        Text(
          text = "Saved (${savedMethods.size})",
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          color = CartInkPrimary
        )

        savedMethods.forEachIndexed { index, method ->
          SavedPaymentMethodCard(
            method = method,
            index = index,
            onSetDefault = {
              onSetDefaultMethod(method.id)
              statusFeedback = "Default updated."
            },
            onEdit = {
              editingMethodId = method.id
              selectedNetwork = method.network
              phoneInput = method.phoneNumber
              nameInput = method.accountName
              makeDefault = method.isDefault
              formError = null
              statusFeedback = null
            },
            onDelete = {
              onRemoveMethod(method.id)
              if (editingMethodId == method.id) {
                resetForm()
              }
              statusFeedback = "Removed."
            }
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Section 2: Minimal Add / Edit number form (logo-only network selector)
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = SurfacePure,
      shadowElevation = 1.dp,
      border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .staggeredEntrance(index = 2, triggerKey = AccountSubPage.SAVED_PAYMENT_METHODS)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = if (editingMethodId != null) "Edit number" else "Add number",
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary
          )
          if (editingMethodId != null) {
            TextButton(onClick = { resetForm() }) {
              Text("Cancel", color = TextSubdued, fontSize = 12.sp)
            }
          }
        }

        // Logo-only network chips in a single clean row (no network names)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          MobilePaymentNetwork.entries.forEach { network ->
            val isSelected = selectedNetwork == network
            Surface(
              onClick = { selectedNetwork = network },
              shape = RoundedCornerShape(14.dp),
              color = if (isSelected) Color(0xFFF3F4F6) else SurfacePure,
              border = BorderStroke(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) CartInkPrimary else Color(0xFFE5E7EB)
              ),
              modifier = Modifier
                .weight(1f)
                .height(54.dp)
                .testTag("network_option_${network.id}")
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
              ) {
                PaymentNetworkIcon(network = network, size = 36.dp)
              }
            }
          }
        }

        OutlinedTextField(
          value = phoneInput,
          onValueChange = {
            phoneInput = it
            formError = null
          },
          label = { Text("Phone number") },
          placeholder = { Text("07XXXXXXXX") },
          leadingIcon = {
            PaymentNetworkIcon(network = selectedNetwork, size = 26.dp)
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          shape = RoundedCornerShape(14.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CartInkPrimary,
            unfocusedBorderColor = Color(0xFFE5E7EB)
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_payment_phone_field")
        )

        OutlinedTextField(
          value = nameInput,
          onValueChange = {
            nameInput = it
            formError = null
          },
          label = { Text("Account name") },
          placeholder = { Text("Full name") },
          leadingIcon = {
            Icon(
              imageVector = Icons.Default.Person,
              contentDescription = null,
              tint = TextSubdued
            )
          },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CartInkPrimary,
            unfocusedBorderColor = Color(0xFFE5E7EB)
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_payment_name_field")
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { makeDefault = !makeDefault }
            .padding(vertical = 4.dp, horizontal = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = if (makeDefault) CartInkPrimary else Color(0xFFE5E7EB),
            modifier = Modifier.size(20.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              if (makeDefault) {
                Icon(
                  imageVector = Icons.Default.Check,
                  contentDescription = null,
                  tint = SurfacePure,
                  modifier = Modifier.size(13.dp)
                )
              }
            }
          }
          Text(
            text = "Set as default",
            fontSize = 13.sp,
            color = CartInkPrimary,
            fontWeight = FontWeight.Medium
          )
        }

        if (!formError.isNullOrBlank()) {
          Text(
            text = formError!!,
            fontSize = 12.sp,
            color = CartInkPrimary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("saved_payment_form_error")
          )
        }

        if (!statusFeedback.isNullOrBlank()) {
          Text(
            text = statusFeedback!!,
            fontSize = 12.sp,
            color = Color(0xFF4B5563),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("saved_payment_status_feedback")
          )
        }

        Button(
          onClick = {
            val cleanPhone = phoneInput.trim()
            val cleanName = nameInput.trim()
            if (cleanPhone.length < 7) {
              formError = "Enter a valid mobile number."
              return@Button
            }
            if (cleanName.length < 2) {
              formError = "Enter the registered name."
              return@Button
            }
            val method = SavedPaymentMethod(
              id = editingMethodId ?: UUID.randomUUID().toString(),
              phoneNumber = cleanPhone,
              accountName = cleanName,
              network = selectedNetwork,
              isDefault = makeDefault || savedMethods.isEmpty()
            )
            onAddOrUpdateMethod(method)
            statusFeedback = if (editingMethodId != null) "Updated." else "Saved."
            resetForm()
          },
          colors = ButtonDefaults.buttonColors(containerColor = CartInkPrimary),
          shape = RoundedCornerShape(9999.dp),
          contentPadding = PaddingValues(vertical = 14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("save_payment_method_button")
        ) {
          Icon(
            imageVector = if (editingMethodId != null) Icons.Default.Check else Icons.Default.Add,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.size(6.dp))
          Text(
            text = if (editingMethodId != null) "Save" else "Add",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }
    }
  }
}

@Composable
private fun SavedPaymentMethodCard(
  method: SavedPaymentMethod,
  index: Int,
  onSetDefault: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = SurfacePure,
    shadowElevation = 1.dp,
    border = BorderStroke(
      width = if (method.isDefault) 1.5.dp else 1.dp,
      color = if (method.isDefault) CartInkPrimary else Color(0xFFE5E7EB)
    ),
    modifier = Modifier
      .fillMaxWidth()
      .staggeredEntrance(
        index = (1 + index).coerceAtMost(4),
        triggerKey = method.id
      )
      .testTag("saved_payment_card_$index")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      PaymentNetworkIcon(network = method.network, size = 38.dp)

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = method.accountName.ifBlank { "Account" },
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = CartInkPrimary
          )
          if (method.isDefault) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = Color(0xFFF3F4F6)
            ) {
              Text(
                text = "Default",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = CartInkPrimary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
          }
        }
        Text(
          text = method.phoneNumber,
          fontSize = 13.sp,
          fontWeight = FontWeight.Medium,
          color = TextSubdued,
          modifier = Modifier.padding(top = 2.dp)
        )
      }

      if (!method.isDefault) {
        IconButton(
          onClick = onSetDefault,
          modifier = Modifier
            .size(48.dp)
            .testTag("set_default_payment_$index")
        ) {
          Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = "Set as default",
            tint = TextSubdued,
            modifier = Modifier.size(19.dp)
          )
        }
      }

      IconButton(
        onClick = onEdit,
        modifier = Modifier
          .size(48.dp)
          .testTag("edit_payment_$index")
      ) {
        Icon(
          imageVector = Icons.Default.Edit,
          contentDescription = "Edit payment number",
          tint = CartInkPrimary,
          modifier = Modifier.size(18.dp)
        )
      }

      IconButton(
        onClick = onDelete,
        modifier = Modifier
          .size(48.dp)
          .testTag("delete_payment_$index")
      ) {
        Icon(
          imageVector = Icons.Default.DeleteOutline,
          contentDescription = "Delete payment number",
          tint = Color(0xFF4B5563),
          modifier = Modifier.size(19.dp)
        )
      }
    }
  }
}

@Composable
fun EditProfileFullPage(
  initialName: String,
  initialPhone: String,
  initialAddress: String,
  userEmail: String,
  userPhotoUrl: String?,
  onSaveProfile: (name: String, phone: String, address: String) -> Unit,
  onBack: () -> Unit,
  onDeleteAccount: (() -> Unit)? = null,
  isDeletingAccount: Boolean = false,
  deleteAccountError: String? = null,
  onClearDeleteError: () -> Unit = {}
) {
  var editName by remember(initialName) { mutableStateOf(initialName) }
  var editPhone by remember(initialPhone) { mutableStateOf(initialPhone) }
  var editAddress by remember(initialAddress) { mutableStateOf(initialAddress) }
  var showDeleteDialog by remember { mutableStateOf(false) }

  SettingsSubPageScaffold(
    title = "Edit Profile",
    subtitle = "Update your name, contact phone, and default delivery spot",
    triggerKey = AccountSubPage.EDIT_PROFILE,
    onBack = onBack,
    pageTestTag = "edit_profile_page_root"
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .staggeredEntrance(index = 1, triggerKey = AccountSubPage.EDIT_PROFILE)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        UserAvatar(
          name = editName.ifBlank { "Valued Customer" },
          photoUrl = userPhotoUrl,
          size = 56.dp,
          contentDescription = "Profile photo"
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = editName.ifBlank { "Valued Customer" },
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          if (userEmail.isNotBlank()) {
            Text(
              text = userEmail,
              fontSize = 12.5.sp,
              color = TextSubdued,
              modifier = Modifier.padding(top = 2.dp)
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    Surface(
      shape = RoundedCornerShape(22.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .staggeredEntrance(index = 2, triggerKey = AccountSubPage.EDIT_PROFILE)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        OutlinedTextField(
          value = editName,
          onValueChange = { editName = it },
          label = { Text("Full Name") },
          leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = TextSubdued) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("edit_profile_name_input")
        )

        OutlinedTextField(
          value = editPhone,
          onValueChange = { editPhone = it },
          label = { Text("Phone Number") },
          leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = TextSubdued) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("edit_profile_phone_input")
        )

        OutlinedTextField(
          value = editAddress,
          onValueChange = { editAddress = it },
          label = { Text("Delivery Address") },
          leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, tint = TextSubdued) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("edit_profile_address_input")
        )

        Spacer(modifier = Modifier.height(4.dp))

        Button(
          onClick = { onSaveProfile(editName, editPhone, editAddress) },
          colors = ButtonDefaults.buttonColors(containerColor = CartInkPrimary),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("save_profile_button")
        ) {
          Text(
            text = "Save Profile",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }
    }

    if (onDeleteAccount != null) {
      Spacer(modifier = Modifier.height(14.dp))

      Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfacePure,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.3f)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .staggeredEntrance(index = 3, triggerKey = AccountSubPage.EDIT_PROFILE)
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Text(
            text = "Delete account",
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = ErrorRed
          )
          Text(
            text = "Permanently remove your Peter Chapati account, profile details, and saved payment numbers from this device.",
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = TextSubdued
          )
          if (!deleteAccountError.isNullOrBlank()) {
            Text(
              text = deleteAccountError,
              fontSize = 12.5.sp,
              lineHeight = 18.sp,
              color = ErrorRed,
              fontWeight = FontWeight.Medium,
              modifier = Modifier.testTag("delete_account_error_text")
            )
          }
          OutlinedButton(
            onClick = {
              onClearDeleteError()
              showDeleteDialog = true
            },
            enabled = !isDeletingAccount,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("delete_account_button")
          ) {
            if (isDeletingAccount) {
              CircularProgressIndicator(
                color = ErrorRed,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Deleting account...",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = ErrorRed
              )
            } else {
              Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = null,
                tint = ErrorRed,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Delete my account",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = ErrorRed
              )
            }
          }
        }
      }

      if (showDeleteDialog) {
        AlertDialog(
          onDismissRequest = {
            if (!isDeletingAccount) showDeleteDialog = false
          },
          title = {
            Text("Delete account?", fontWeight = FontWeight.Bold)
          },
          text = {
            Text(
              "This permanently deletes your sign-in account, profile data, avatar, and saved payment numbers on this device. Past order records required for fulfillment or accounting may be retained securely. This action cannot be undone.",
              fontSize = 13.5.sp,
              lineHeight = 19.sp
            )
          },
          confirmButton = {
            Button(
              onClick = {
                showDeleteDialog = false
                onDeleteAccount()
              },
              enabled = !isDeletingAccount,
              colors = ButtonDefaults.buttonColors(containerColor = ErrorRed),
              modifier = Modifier.testTag("confirm_delete_account_button")
            ) {
              Text("Delete permanently", color = SurfacePure)
            }
          },
          dismissButton = {
            TextButton(
              onClick = { showDeleteDialog = false },
              enabled = !isDeletingAccount
            ) {
              Text("Cancel", color = TextSubdued)
            }
          }
        )
      }
    }
  }
}

@Composable
fun PrivacyPolicyFullPage(
  onBack: () -> Unit
) {
  SettingsSubPageScaffold(
    title = "Privacy",
    subtitle = "How Peter Chapati protects your data and payments",
    triggerKey = AccountSubPage.PRIVACY,
    onBack = onBack,
    pageTestTag = "privacy_page_root"
  ) {
    val sections = listOf(
      Triple(
        Icons.Default.Security,
        "End-to-End Protected Account Data",
        "Your personal profile, saved delivery spots, and order receipts are protected in encrypted cloud storage and are never sold or shared with third-party advertisers."
      ),
      Triple(
        Icons.Default.Home,
        "Location Used Only for Delivery",
        "Your location address is used solely to coordinate timely kitchen preparation and rider delivery directly to your selected drop-off point."
      ),
      Triple(
        Icons.Default.Shield,
        "Mobile Money Credential Privacy",
        "Saved payment numbers (Mixx by Yas, Halopesa, Mpesa, and Airtel Money) stay private for fast checkout pre-fill and payment verification only."
      ),
      Triple(
        Icons.Default.DeleteOutline,
        "Account & Data Deletion",
        "You can permanently delete your account, profile information, and saved payment numbers anytime from Settings > Manage profile > Delete my account."
      )
    )

    sections.forEachIndexed { index, (icon, heading, body) ->
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = SurfacePure,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 6.dp)
          .staggeredEntrance(index = index + 1, triggerKey = AccountSubPage.PRIVACY)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.Top
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(BrandBlue.copy(alpha = 0.1f))
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = BrandBlue,
              modifier = Modifier.size(22.dp)
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = heading,
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            Text(
              text = body,
              fontSize = 13.sp,
              lineHeight = 19.sp,
              color = TextSubdued,
              modifier = Modifier.padding(top = 4.dp)
            )
          }
        }
      }
    }
  }
}
