package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
  CREATE, UPDATE, DELETE, LIST, GET, WRITE
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String?
) {
  val currentUser = try {
    Firebase.auth.currentUser
  } catch (_: Exception) {
    null
  }

  val providerArray = JSONArray()
  currentUser?.providerData?.forEach { info ->
    providerArray.put(
      JSONObject().apply {
        put("providerId", info.providerId)
        put("displayName", info.displayName)
        put("email", info.email)
        put("photoUrl", info.photoUrl?.toString())
      }
    )
  }

  val authInfo = JSONObject().apply {
    put("userId", currentUser?.uid)
    put("email", currentUser?.email)
    put("emailVerified", currentUser?.isEmailVerified)
    put("isAnonymous", currentUser?.isAnonymous)
    put("providerInfo", providerArray)
  }

  val payload = JSONObject().apply {
    put("error", exception.message ?: exception.toString())
    put("operationType", operationType.name.lowercase())
    put("path", path)
    put("authInfo", authInfo)
  }

  Log.e("FirestoreError", payload.toString())
}

fun unwrapFirestoreErrorMessage(throwable: Throwable): String {
  val cause = if (throwable is CancellationException) throwable.cause ?: throwable else throwable
  return when (cause) {
    is FirebaseFirestoreException -> {
      if (cause.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        "Permission denied accessing database. Please ensure you are signed in."
      } else {
        cause.localizedMessage ?: "Database operation failed (${cause.code.name})."
      }
    }
    else -> cause.localizedMessage ?: "Unexpected database error."
  }
}
