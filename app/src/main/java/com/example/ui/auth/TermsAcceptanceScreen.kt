package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class TermsSection(
  val title: String,
  val body: String
)

val PETER_CHAPATI_TERMS_SECTIONS: List<TermsSection> = listOf(
  TermsSection(
    title = "1. Acceptance of Terms",
    body = "By accessing or using the Peter Chapati app, you agree to be bound by these Terms and Conditions and our Privacy Policy. If you do not agree, you may not access or use the app."
  ),
  TermsSection(
    title = "2. Accounts & Accurate Information",
    body = "You must provide accurate account details, delivery locations, and contact information when registering or ordering. You are responsible for keeping your sign-in credentials secure and for activity carried out under your account."
  ),
  TermsSection(
    title = "3. Orders, Payments & Verification",
    body = "All menu prices are displayed in Tanzanian Shillings (TZS). Mobile money payments are verified manually by Peter Chapati staff before preparation begins. Fraudulent payment submissions or fake references may result in order rejection or account suspension."
  ),
  TermsSection(
    title = "4. Delivery, Pickup & Cancellations",
    body = "Preparation and delivery times are estimates based on kitchen load and location. Orders may only be cancelled before kitchen acceptance and within our stated cutoff window."
  ),
  TermsSection(
    title = "5. Privacy & Account Deletion",
    body = "Your name, email address, phone number, delivery location, and order history are stored securely in Firebase solely to fulfill orders and support your account. We do not sell your personal data. You may permanently delete your account anytime from Settings > Manage profile > Delete my account."
  ),
  TermsSection(
    title = "6. Acceptable Use & Updates",
    body = "You agree not to misuse the app, attempt unauthorized access to other customers' data, or disrupt our ordering service. Continued use after updated terms are posted constitutes acceptance."
  )
)

const val TERMS_AND_CONDITIONS_SUMMARY_TEXT: String =
  "By creating a Peter Chapati account, you agree to provide accurate delivery details, place authentic orders, submit genuine mobile money payment confirmations, and comply with our pickup, delivery, and cancellation guidelines. You may permanently delete your account anytime in Settings > Manage profile."

const val PRIVACY_POLICY_SUMMARY_TEXT: String =
  "Peter Chapati uses your name, email address, phone number, delivery location, and order history solely to fulfill food orders and keep your account secure in Firebase. We never sell your personal data."

/**
 * Mandatory first-launch Terms & Conditions acceptance gate.
 * Users cannot navigate back or continue into the app without checking the acceptance checkbox.
 */
@Composable
fun TermsAcceptanceScreen(
  onAccepted: () -> Unit,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  BackHandler(enabled = true) {
    onBack?.invoke()
  }

  var isChecked by remember { mutableStateOf(false) }
  var validationError by remember { mutableStateOf<String?>(null) }
  val scrollState = rememberScrollState()

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .fillMaxSize()
      .background(brush = AuthLightBlueTokens.SkyGradient)
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(horizontal = 20.dp, vertical = 20.dp)
      .testTag("terms_gate_screen_root")
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 460.dp)
    ) {
      if (onBack != null) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
          horizontalArrangement = Arrangement.Start
        ) {
          AuthTopBackPillButton(
            onClick = onBack,
            testTag = "terms_page_back_button"
          )
        }
      } else {
        Spacer(modifier = Modifier.height(6.dp))
      }

      Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.92f),
        shadowElevation = 2.dp,
        modifier = Modifier.size(56.dp)
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Outlined.Description,
            contentDescription = "Terms and Conditions",
            tint = AuthLightBlueTokens.PrimaryBlueDark,
            modifier = Modifier.size(28.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = "Terms & Conditions",
        fontFamily = AuthLightBlueTokens.FontFamily,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        color = AuthLightBlueTokens.TitleSlate,
        textAlign = TextAlign.Center
      )

      Text(
        text = "Please read and accept our terms to continue using Peter Chapati.",
        fontFamily = AuthLightBlueTokens.FontFamily,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        color = AuthLightBlueTokens.BodySlate,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp)
      )

      Spacer(modifier = Modifier.height(18.dp))

      Surface(
        shape = RoundedCornerShape(24.dp),
        color = AuthLightBlueTokens.CardSurface,
        border = BorderStroke(1.dp, AuthLightBlueTokens.DividerSlate),
        shadowElevation = 6.dp,
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
      ) {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          PETER_CHAPATI_TERMS_SECTIONS.forEachIndexed { index, section ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = section.title,
                fontFamily = AuthLightBlueTokens.FontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = AuthLightBlueTokens.TitleSlate
              )
              Text(
                text = section.body,
                fontFamily = AuthLightBlueTokens.FontFamily,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = AuthLightBlueTokens.BodySlate
              )
            }
            if (index < PETER_CHAPATI_TERMS_SECTIONS.lastIndex) {
              HorizontalDivider(color = AuthLightBlueTokens.DividerSlate.copy(alpha = 0.7f))
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(
          width = 1.dp,
          color = if (validationError != null) {
            AuthLightBlueTokens.PrimaryBlueDark
          } else {
            AuthLightBlueTokens.DividerSlate
          }
        ),
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .clickable(role = Role.Checkbox) {
            isChecked = !isChecked
            if (isChecked) validationError = null
          }
          .testTag("terms_gate_checkbox_row")
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(48.dp)
              .testTag("terms_gate_checkbox")
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(
                  if (isChecked) AuthLightBlueTokens.PrimaryBlue else AuthLightBlueTokens.InputFill
                )
                .border(
                  width = 1.5.dp,
                  color = if (isChecked) AuthLightBlueTokens.PrimaryBlue else Color(0xFF94A3B8),
                  shape = RoundedCornerShape(6.dp)
                )
            ) {
              if (isChecked) {
                Icon(
                  imageVector = Icons.Default.Check,
                  contentDescription = "Terms accepted",
                  tint = Color.White,
                  modifier = Modifier.size(15.dp)
                )
              }
            }
          }

          Spacer(modifier = Modifier.width(6.dp))

          Text(
            text = "I have read and agree to the Terms & Conditions and Privacy Policy.",
            fontFamily = AuthLightBlueTokens.FontFamily,
            fontSize = 12.5.sp,
            lineHeight = 17.5.sp,
            fontWeight = FontWeight.Medium,
            color = AuthLightBlueTokens.TitleSlate,
            modifier = Modifier.weight(1f)
          )
        }
      }

      if (validationError != null) {
        Text(
          text = validationError!!,
          fontFamily = AuthLightBlueTokens.FontFamily,
          fontSize = 12.sp,
          fontWeight = FontWeight.Medium,
          color = AuthLightBlueTokens.TitleSlate,
          textAlign = TextAlign.Center,
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("terms_gate_error_text")
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      AuthPillCtaButton(
        text = "Accept & Continue",
        onClick = {
          if (isChecked) {
            validationError = null
            onAccepted()
          } else {
            validationError = "Please check the box to accept the Terms & Conditions before continuing."
          }
        },
        enabled = isChecked,
        showArrow = true,
        modifier = Modifier.testTag("terms_gate_accept_button")
      )

      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}
