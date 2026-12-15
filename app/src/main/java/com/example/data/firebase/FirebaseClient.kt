package com.example.data.firebase

import android.content.Context
import com.example.R
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Exclusive Firebase SDK client provider for PETER CHAPATI.
 * Always resolves the named Cloud Firestore database ID from R.string.firestore_database_id.
 */
object FirebaseClient {

  fun isInitialized(context: Context): Boolean {
    val appContext = context.applicationContext ?: context
    return try {
      FirebaseApp.getApps(appContext).isNotEmpty()
    } catch (_: Exception) {
      false
    }
  }

  fun isSignedIn(context: Context): Boolean {
    return try {
      isInitialized(context) && Firebase.auth.currentUser != null
    } catch (_: Exception) {
      false
    }
  }

  fun ensureInitialized(context: Context): FirebaseApp? {
    val appContext = context.applicationContext ?: context
    return try {
      FirebaseApp.getApps(appContext).firstOrNull() ?: FirebaseApp.initializeApp(appContext)
    } catch (_: Exception) {
      null
    }
  }

  fun getDatabaseId(context: Context): String {
    return context.applicationContext.getString(R.string.firestore_database_id)
  }

  fun getFirestore(context: Context): FirebaseFirestore {
    ensureInitialized(context)
    return FirebaseFirestore.getInstance(getDatabaseId(context))
  }

  fun getAuth(): FirebaseAuth {
    return Firebase.auth
  }

  fun getAuth(context: Context): FirebaseAuth {
    ensureInitialized(context)
    return Firebase.auth
  }

  fun getStorage(): FirebaseStorage {
    return Firebase.storage
  }
}

/**
 * Awaits a Play Services Task using structured coroutine cancellation without external wrapper deps.
 */
suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
  addOnSuccessListener { result ->
    if (cont.isActive) cont.resume(result)
  }
  addOnFailureListener { exception ->
    if (cont.isActive) cont.resumeWithException(exception)
  }
  addOnCanceledListener {
    cont.cancel()
  }
}
