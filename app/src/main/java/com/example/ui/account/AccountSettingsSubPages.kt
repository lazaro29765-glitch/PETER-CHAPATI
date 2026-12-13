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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.theme.BackgroundCream
import com.example.ui.theme.BorderMuted
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.DarkGreenButton
import com.example.ui.theme.SurfacePure
import com.example.ui.theme.TextOnSurface
import com.example.ui.theme.TextSubdued
import java.util.UUID

enum class AccountSubPage {
  NONE,
  INVITE_FRIENDS,
  SAVED_PAYMENT_METHODS,
  EDIT_PROFILE,
  PRIVACY,
  LOGIN_AND_SECURITY,
  HELP_SUPPORT,
  REPORT_BUG
}

@Composable
private fun SettingsSubPageScaffold(
  title: String,
  subtitle: String,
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
      .background(BackgroundCream)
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
          fontSize = 22.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF191D19),
          letterSpacing = (-0.4).sp
        )
        Text(
          text = subtitle,
          fontSize = 12.5.sp,
          color = TextSubdued,
          modifier = Modifier.padding(top = 2.dp)
        )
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
    title = "Saved Mobile Payments",
    subtitle = "Manage multiple mobile money numbers, names & networks",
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
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Your Saved Numbers (${savedMethods.size})",
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF191D19)
        )
      }

      if (savedMethods.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = SurfacePure,
          border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_payments_empty_state")
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Default.Phone,
              contentDescription = null,
              tint = BrandBlue,
              modifier = Modifier.size(30.dp)
            )
            Text(
              text = "No mobile numbers saved yet",
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            Text(
              text = "Add one or more numbers below (Mixx by Yas, Halopesa, Mpesa, or Airtel Money) for 1-tap checkout.",
              fontSize = 12.sp,
              color = TextSubdued
            )
          }
        }
      } else {
        savedMethods.forEachIndexed { index, method ->
          SavedPaymentMethodCard(
            method = method,
            index = index,
            onSetDefault = {
              onSetDefaultMethod(method.id)
              statusFeedback = "${method.network.displayName} (${method.phoneNumber}) set as default."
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
              statusFeedback = "Removed ${method.phoneNumber}."
            }
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(18.dp))

    // Section 2: Add / Edit number form
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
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
            text = if (editingMethodId != null) "Edit Saved Number" else "Add New Payment Number",
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          if (editingMethodId != null) {
            TextButton(onClick = { resetForm() }) {
              Text("Cancel Edit", color = TextSubdued, fontSize = 12.sp)
            }
          }
        }

        Text(
          text = "Choose Mobile Network",
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = TextSubdued
        )

        val networks = MobilePaymentNetwork.entries
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          networks.chunked(2).forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              rowItems.forEach { network ->
                val isSelected = selectedNetwork == network
                Surface(
                  onClick = { selectedNetwork = network },
                  shape = RoundedCornerShape(14.dp),
                  color = if (isSelected) BrandBlue.copy(alpha = 0.08f) else Color(0xFFF8FAFC),
                  border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) BrandBlue else BorderMuted.copy(alpha = 0.65f)
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 54.dp)
                    .testTag("network_option_${network.id}")
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    PaymentNetworkIcon(network = network, size = 34.dp)
                    Text(
                      text = network.displayName,
                      fontSize = 12.5.sp,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                      color = if (isSelected) BrandBlue else TextOnSurface,
                      modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                      Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = BrandBlue,
                        modifier = Modifier.size(16.dp)
                      )
                    }
                  }
                }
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
          label = { Text("Mobile Number (e.g. 07XXXXXXXX)") },
          placeholder = { Text("07XXXXXXXX") },
          leadingIcon = {
            PaymentNetworkIcon(network = selectedNetwork, size = 28.dp)
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          shape = RoundedCornerShape(14.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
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
          label = { Text("Registered Full Name (as on SIM)") },
          placeholder = { Text("e.g. Juma Hamisi") },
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
            focusedBorderColor = BrandBlue,
            unfocusedBorderColor = BorderMuted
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
            .padding(vertical = 6.dp, horizontal = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = if (makeDefault) BrandBlue else Color(0xFFE5E7EB),
            modifier = Modifier.size(22.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              if (makeDefault) {
                Icon(
                  imageVector = Icons.Default.Check,
                  contentDescription = null,
                  tint = SurfacePure,
                  modifier = Modifier.size(14.dp)
                )
              }
            }
          }
          Text(
            text = "Use as default payment number at checkout",
            fontSize = 13.sp,
            color = TextOnSurface,
            fontWeight = FontWeight.Medium
          )
        }

        if (!formError.isNullOrBlank()) {
          Text(
            text = formError!!,
            fontSize = 12.sp,
            color = Color(0xFFDC2626),
            fontWeight = FontWeight.Medium,
            modifier = Modifier.testTag("saved_payment_form_error")
          )
        }

        if (!statusFeedback.isNullOrBlank()) {
          Text(
            text = statusFeedback!!,
            fontSize = 12.sp,
            color = Color(0xFF15803D),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.testTag("saved_payment_status_feedback")
          )
        }

        Button(
          onClick = {
            val cleanPhone = phoneInput.trim()
            val cleanName = nameInput.trim()
            if (cleanPhone.length < 7) {
              formError = "Please enter a valid mobile number (at least 7 digits)."
              return@Button
            }
            if (cleanName.length < 2) {
              formError = "Please enter the registered name on this SIM card."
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
            statusFeedback = if (editingMethodId != null) {
              "Updated ${selectedNetwork.displayName} ($cleanPhone)."
            } else {
              "Added ${selectedNetwork.displayName} ($cleanPhone)."
            }
            resetForm()
          },
          colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
          shape = RoundedCornerShape(14.dp),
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
          Spacer(modifier = Modifier.size(8.dp))
          Text(
            text = if (editingMethodId != null) "Save Changes" else "Add Payment Number",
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
    shadowElevation = 2.dp,
    border = BorderStroke(
      width = if (method.isDefault) 1.5.dp else 1.dp,
      color = if (method.isDefault) BrandBlue else BorderMuted.copy(alpha = 0.55f)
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
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      PaymentNetworkIcon(network = method.network, size = 42.dp)

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = method.accountName.ifBlank { "Saved Account" },
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            color = TextOnSurface
          )
          if (method.isDefault) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = BrandBlue.copy(alpha = 0.12f)
            ) {
              Text(
                text = "Default",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = BrandBlue,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
          }
        }
        Text(
          text = method.phoneNumber,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
          color = DarkGreenButton,
          modifier = Modifier.padding(top = 2.dp)
        )
        Text(
          text = method.network.displayName,
          fontSize = 11.5.sp,
          color = TextSubdued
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
            modifier = Modifier.size(20.dp)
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
          tint = BrandBlue,
          modifier = Modifier.size(19.dp)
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
          tint = Color(0xFFE11D48),
          modifier = Modifier.size(20.dp)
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
  onBack: () -> Unit
) {
  var editName by remember(initialName) { mutableStateOf(initialName) }
  var editPhone by remember(initialPhone) { mutableStateOf(initialPhone) }
  var editAddress by remember(initialAddress) { mutableStateOf(initialAddress) }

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
          colors = ButtonDefaults.buttonColors(containerColor = DarkGreenButton),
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

@Composable
fun LoginSecurityFullPage(
  isLoggedIn: Boolean,
  profileName: String,
  userEmail: String,
  profilePhone: String,
  onSwitchAccount: () -> Unit,
  onBack: () -> Unit
) {
  SettingsSubPageScaffold(
    title = "Login & Security",
    subtitle = "Session protection and account verification",
    triggerKey = AccountSubPage.LOGIN_AND_SECURITY,
    onBack = onBack,
    pageTestTag = "security_page_root"
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = SurfacePure,
      shadowElevation = 2.dp,
      border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .staggeredEntrance(index = 1, triggerKey = AccountSubPage.LOGIN_AND_SECURITY)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(if (isLoggedIn) Color(0xFFDCFCE7) else Color(0xFFF3F4F6))
          ) {
            Icon(
              imageVector = if (isLoggedIn) Icons.Default.VerifiedUser else Icons.Default.Lock,
              contentDescription = null,
              tint = if (isLoggedIn) DarkGreenButton else TextSubdued,
              modifier = Modifier.size(22.dp)
            )
          }

          Column {
            Text(
              text = if (isLoggedIn) "Authenticated as $profileName" else "Browsing as Guest",
              fontSize = 15.5.sp,
              fontWeight = FontWeight.Bold,
              color = TextOnSurface
            )
            Text(
              text = if (isLoggedIn) "Active secure Firebase session" else "Sign in to sync orders across devices",
              fontSize = 12.5.sp,
              color = TextSubdued
            )
          }
        }

        if (isLoggedIn) {
          if (userEmail.isNotBlank()) {
            InfoPillRow(icon = Icons.Default.Email, label = "Email", value = userEmail)
          }
          if (profilePhone.isNotBlank()) {
            InfoPillRow(icon = Icons.Default.Phone, label = "Phone", value = profilePhone)
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .staggeredEntrance(index = 2, triggerKey = AccountSubPage.LOGIN_AND_SECURITY),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Button(
        onClick = onSwitchAccount,
        colors = ButtonDefaults.buttonColors(containerColor = DarkGreenButton),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
          .testTag("security_switch_account_button")
      ) {
        Text(
          text = if (isLoggedIn) "Switch Account" else "Log In",
          fontSize = 14.5.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }

      OutlinedButton(
        onClick = onBack,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderMuted),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
      ) {
        Text("Back to Settings", color = TextOnSurface, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
fun HelpSupportFullPage(
  onBack: () -> Unit,
  applySystemBarsPadding: Boolean = true
) {
  SettingsSubPageScaffold(
    title = "Help & Customer Support",
    subtitle = "We're here to assist with your orders and inquiries",
    triggerKey = AccountSubPage.HELP_SUPPORT,
    onBack = onBack,
    pageTestTag = "help_support_page_root",
    applySystemBarsPadding = applySystemBarsPadding
  ) {
    val channels = listOf(
      Triple(Icons.Default.Phone, "Customer Hotline", "+255 754 000 111"),
      Triple(Icons.Default.SupportAgent, "WhatsApp Support", "+255 754 000 111"),
      Triple(Icons.Default.Email, "Support Email", "support@peterchapati.co.tz"),
      Triple(Icons.Default.Schedule, "Kitchen Hours", "6:30 AM – 10:00 PM Daily")
    )

    channels.forEachIndexed { index, (icon, label, value) ->
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfacePure,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BorderMuted.copy(alpha = 0.55f)),
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 6.dp)
          .staggeredEntrance(index = index + 1, triggerKey = AccountSubPage.HELP_SUPPORT)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(Color(0xFFF4F4F6))
          ) {
            Icon(
              imageVector = icon,
              contentDescription = label,
              tint = DarkGreenButton,
              modifier = Modifier.size(21.dp)
            )
          }
          Column {
            Text(
              text = label,
              fontSize = 12.sp,
              color = TextSubdued,
              fontWeight = FontWeight.Medium
            )
            Text(
              text = value,
              fontSize = 15.sp,
              color = TextOnSurface,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(top = 2.dp)
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .staggeredEntrance(index = 5, triggerKey = AccountSubPage.HELP_SUPPORT)
    ) {
      Button(
        onClick = onBack,
        colors = ButtonDefaults.buttonColors(containerColor = DarkGreenButton),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
      ) {
        Text("Back to Settings", fontWeight = FontWeight.Bold, color = Color.White)
      }
    }
  }
}

@Composable
private fun InfoPillRow(
  icon: ImageVector,
  label: String,
  value: String
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = Color(0xFFF8FAFC),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = TextSubdued,
        modifier = Modifier.size(18.dp)
      )
      Column {
        Text(text = label, fontSize = 11.sp, color = TextSubdued)
        Text(text = value, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = TextOnSurface)
      }
    }
  }
}
