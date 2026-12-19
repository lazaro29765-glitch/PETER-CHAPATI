package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuthRepository
import com.example.data.SavedPaymentMethod
import com.example.data.SessionRestoreResult
import com.example.data.UserSessionManager
import com.example.data.firebase.FirebaseClient
import com.example.data.firebase.FirestoreUserRepository
import com.example.domain.InputValidator
import kotlinx.coroutines.launch

class AccountViewModel(application: Application) : AndroidViewModel(application) {
  private val appContext = application.applicationContext

  fun addOrUpdatePaymentMethod(
    method: SavedPaymentMethod,
    currentProfileName: String,
    currentProfilePhone: String
  ): List<SavedPaymentMethod> {
    val sanitized = method.copy(
      phoneNumber = InputValidator.sanitizePhone(method.phoneNumber, 40),
      accountName = InputValidator.sanitizeSingleLine(method.accountName, 120)
    )
    val updated = UserSessionManager.addOrUpdateSavedPaymentMethod(appContext, sanitized)

    val resolvedPhone = if (currentProfilePhone.isBlank() && sanitized.phoneNumber.isNotBlank()) {
      sanitized.phoneNumber
    } else {
      currentProfilePhone
    }
    val resolvedName = if (
      (currentProfileName.isBlank() || currentProfileName == "Valued Customer") &&
      sanitized.accountName.isNotBlank()
    ) {
      sanitized.accountName
    } else {
      currentProfileName
    }

    val currentUser = try {
      FirebaseClient.getAuth().currentUser
    } catch (_: Exception) {
      null
    }
    if (currentUser != null && (sanitized.phoneNumber.isNotBlank() || sanitized.accountName.isNotBlank())) {
      viewModelScope.launch {
        FirestoreUserRepository(appContext).upsertCustomerProfile(
          user = currentUser,
          fallbackFullName = resolvedName.takeIf { it.isNotBlank() && it != "Valued Customer" },
          fallbackPhone = resolvedPhone.takeIf { it.isNotBlank() }
        )
      }
    }
    return updated
  }

  fun removePaymentMethod(methodId: String): List<SavedPaymentMethod> {
    return UserSessionManager.removeSavedPaymentMethod(appContext, methodId)
  }

  fun setDefaultPaymentMethod(methodId: String): List<SavedPaymentMethod> {
    return UserSessionManager.setDefaultSavedPaymentMethod(appContext, methodId)
  }

  fun saveProfile(
    email: String,
    fullName: String,
    phone: String
  ) {
    val cleanName = InputValidator.sanitizeSingleLine(fullName, 120)
    val cleanPhone = InputValidator.sanitizePhone(phone, 40)
    UserSessionManager.saveSession(
      context = appContext,
      email = email,
      fullName = cleanName,
      phone = cleanPhone
    )
    val currentUser = try {
      FirebaseClient.getAuth().currentUser
    } catch (_: Exception) {
      null
    }
    if (currentUser != null) {
      viewModelScope.launch {
        FirestoreUserRepository(appContext).upsertCustomerProfile(
          user = currentUser,
          fallbackFullName = cleanName,
          fallbackPhone = cleanPhone
        )
      }
    }
  }

  suspend fun refreshSessionIfSignedIn(): SessionRestoreResult? {
    return if (AuthRepository.isFirebaseSignedIn()) {
      AuthRepository.restoreSession(appContext)
    } else {
      null
    }
  }

  suspend fun deleteCurrentAccount(): Result<Unit> {
    return AuthRepository.deleteCurrentAccount(appContext)
  }
}
