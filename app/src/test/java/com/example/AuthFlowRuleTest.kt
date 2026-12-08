package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.base.FirestoreEmulatorTestBase
import com.example.data.AppPortal
import com.example.data.AuthRepository
import com.example.data.FirebaseAuthResult
import com.example.data.OrderRepository
import com.example.data.SessionRestoreResult
import com.example.data.UserSessionManager
import com.example.data.firebase.FirestoreUserRepository
import com.example.data.firebase.awaitResult
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class AuthFlowRuleTest : FirestoreEmulatorTestBase() {

  private fun uniqueEmail(prefix: String): String {
    return "$prefix.${System.nanoTime()}@chapati.test"
  }

  private fun deleteEmulatorUser(uid: String) {
    val url = URL("http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/projects/demo-no-project/accounts:delete")
    val conn = (url.openConnection() as HttpURLConnection).apply {
      requestMethod = "POST"
      setRequestProperty("Content-Type", "application/json")
      setRequestProperty("Authorization", "Bearer owner")
      doOutput = true
      connectTimeout = 3000
      readTimeout = 3000
    }
    conn.outputStream.use { it.write("""{"localId":"$uid"}""".toByteArray(Charsets.UTF_8)) }
    val code = conn.responseCode
    conn.disconnect()
    check(code in 200..299) { "Failed to delete emulator user (HTTP $code)" }
  }

  private fun setEmulatorEmailVerified(uid: String, verified: Boolean) {
    val url = URL("http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/projects/demo-no-project/accounts:update")
    val conn = (url.openConnection() as HttpURLConnection).apply {
      requestMethod = "POST"
      setRequestProperty("Content-Type", "application/json")
      setRequestProperty("Authorization", "Bearer owner")
      doOutput = true
      connectTimeout = 3000
      readTimeout = 3000
    }
    conn.outputStream.use {
      it.write("""{"localId":"$uid","emailVerified":$verified}""".toByteArray(Charsets.UTF_8))
    }
    val code = conn.responseCode
    conn.disconnect()
    check(code in 200..299) { "Failed to update emailVerified=$verified (HTTP $code)" }
  }

  private fun seedAdminRoleDocumentInEmulator(uid: String, email: String, fullName: String) {
    val dbName = "projects/demo-no-project/databases/$databaseId/documents/users/$uid"
    val nowIso = "2026-11-01T10:00:00Z"
    val body = """
      {
        "fields": {
          "uid": {"stringValue": "$uid"},
          "email": {"stringValue": "$email"},
          "fullName": {"stringValue": "$fullName"},
          "phone": {"stringValue": "+255711000111"},
          "role": {"stringValue": "ADMIN"},
          "createdAt": {"timestampValue": "$nowIso"},
          "updatedAt": {"timestampValue": "$nowIso"}
        }
      }
    """.trimIndent()
    val client = java.net.http.HttpClient.newHttpClient()
    val request = java.net.http.HttpRequest.newBuilder()
      .uri(java.net.URI.create("http://127.0.0.1:8085/v1/$dbName"))
      .header("Content-Type", "application/json")
      .header("Authorization", "Bearer owner")
      .method("PATCH", java.net.http.HttpRequest.BodyPublishers.ofString(body))
      .build()
    val response = client.send(request, java.net.http.HttpResponse.BodyHandlers.ofString())
    check(response.statusCode() in 200..299) {
      "Failed to seed ADMIN doc in emulator (HTTP ${response.statusCode()}): ${response.body()}"
    }
  }

  @Test
  fun emailRegistration_createsFirebaseUserAndCustomerFirestoreProfile() = runBlocking {
    val email = uniqueEmail("register.ok")
    val userRepo = FirestoreUserRepository(firestore)

    val result = withTimeout(TIMEOUT_MS) {
      AuthRepository.registerWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        fullName = "Asha Juma",
        email = email,
        password = "Chapati123"
      )
    }

    assertTrue("Expected registration success, got: $result", result is FirebaseAuthResult.Success)
    val success = result as FirebaseAuthResult.Success
    assertEquals(email, success.email)
    assertEquals("Asha Juma", success.fullName)
    assertEquals("CUSTOMER", success.role)
    assertFalse(success.isAuthorizedAdmin)
    assertEquals(AppPortal.CUSTOMER, AuthRepository.resolvePortal(auth.currentUser))
    assertTrue(success.profileSynced)
    assertNotNull(auth.currentUser)
    assertEquals(success.userId, auth.currentUser?.uid)

    val firestoreProfile = withTimeout(TIMEOUT_MS) {
      userRepo.getUserProfile(success.userId).getOrThrow()
    }
    assertNotNull(firestoreProfile)
    assertEquals("Asha Juma", firestoreProfile?.fullName)
    assertEquals(email, firestoreProfile?.email)
    assertEquals("CUSTOMER", firestoreProfile?.role)
  }

  @Test
  fun emailRegistration_duplicateEmail_returnsClearError() = runBlocking {
    val email = uniqueEmail("register.dup")
    val userRepo = FirestoreUserRepository(firestore)

    val first = withTimeout(TIMEOUT_MS) {
      AuthRepository.registerWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        fullName = "First User",
        email = email,
        password = "Chapati123"
      )
    }
    assertTrue(first is FirebaseAuthResult.Success)
    auth.signOut()

    val duplicate = withTimeout(TIMEOUT_MS) {
      AuthRepository.registerWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        fullName = "Second User",
        email = email,
        password = "Chapati456"
      )
    }
    assertTrue("Expected duplicate registration error, got: $duplicate", duplicate is FirebaseAuthResult.Error)
    val errorMsg = (duplicate as FirebaseAuthResult.Error).message.lowercase()
    assertTrue("Unexpected duplicate message: $errorMsg", errorMsg.contains("already exists"))
    assertNull(auth.currentUser)
  }

  @Test
  fun emailLogin_validCredentials_succeedsAndPreservesExistingProfile() = runBlocking {
    val email = uniqueEmail("login.ok")
    val userRepo = FirestoreUserRepository(firestore)

    val regResult = withTimeout(TIMEOUT_MS) {
      AuthRepository.registerWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        fullName = "Juma Bakari",
        email = email,
        password = "Password99"
      )
    }
    assertTrue("Expected registration success, got: $regResult", regResult is FirebaseAuthResult.Success)
    val reg = regResult as FirebaseAuthResult.Success

    // Update customized phone & name in Firestore before signing out
    withTimeout(TIMEOUT_MS) {
      userRepo.upsertCustomerProfile(
        user = checkNotNull(auth.currentUser),
        fallbackFullName = "Mama Asha",
        fallbackPhone = "+255755123456"
      ).getOrThrow()
    }
    auth.signOut()

    val login = withTimeout(TIMEOUT_MS) {
      AuthRepository.signInWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        email = email,
        password = "Password99"
      )
    }
    assertTrue("Expected login success, got: $login", login is FirebaseAuthResult.Success)
    val success = login as FirebaseAuthResult.Success
    assertEquals(reg.userId, success.userId)
    assertEquals("Mama Asha", success.fullName)
    assertEquals("+255755123456", success.phone)
    assertEquals("CUSTOMER", success.role)

    // Verify calling getOrCreateCustomerProfile with different fallback does NOT overwrite existing profile
    val preserved = withTimeout(TIMEOUT_MS) {
      userRepo.getOrCreateCustomerProfile(
        user = checkNotNull(auth.currentUser),
        fallbackFullName = "Overwritten Name",
        fallbackPhone = "+255000000000"
      ).getOrThrow()
    }
    assertEquals("Mama Asha", preserved.fullName)
    assertEquals("+255755123456", preserved.phone)
    assertEquals("CUSTOMER", preserved.role)
  }

  @Test
  fun emailLogin_invalidCredentialsAndUnknownEmail_returnError() = runBlocking {
    val email = uniqueEmail("login.bad")
    val userRepo = FirestoreUserRepository(firestore)

    withTimeout(TIMEOUT_MS) {
      AuthRepository.registerWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        fullName = "Test Customer",
        email = email,
        password = "ValidPass123"
      )
    }
    auth.signOut()

    val wrongPassword = withTimeout(TIMEOUT_MS) {
      AuthRepository.signInWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        email = email,
        password = "WrongPassword1"
      )
    }
    assertTrue("Expected wrong password error, got: $wrongPassword", wrongPassword is FirebaseAuthResult.Error)
    assertNull(auth.currentUser)

    val unknownUser = withTimeout(TIMEOUT_MS) {
      AuthRepository.signInWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        email = uniqueEmail("unknown.user"),
        password = "ValidPass123"
      )
    }
    assertTrue("Expected unknown user error, got: $unknownUser", unknownUser is FirebaseAuthResult.Error)
    assertNull(auth.currentUser)

    val badEmail = withTimeout(TIMEOUT_MS) {
      AuthRepository.signInWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        email = "not-an-email",
        password = "ValidPass123"
      )
    }
    assertTrue(badEmail is FirebaseAuthResult.Error)
  }

  @Test
  fun passwordReset_validRegisteredEmailSucceeds_invalidEmailFails() = runBlocking {
    val email = uniqueEmail("reset.pw")
    val userRepo = FirestoreUserRepository(firestore)

    withTimeout(TIMEOUT_MS) {
      AuthRepository.registerWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        fullName = "Reset User",
        email = email,
        password = "ResetPass123"
      )
    }
    auth.signOut()

    val resetResult = withTimeout(TIMEOUT_MS) {
      AuthRepository.requestPasswordReset(email = email, auth = auth)
    }
    assertTrue("Expected password reset email to succeed on Auth emulator: ${resetResult.exceptionOrNull()}", resetResult.isSuccess)

    val invalidEmailReset = withTimeout(TIMEOUT_MS) {
      AuthRepository.requestPasswordReset(email = "invalid-email", auth = auth)
    }
    assertTrue(invalidEmailReset.isFailure)
  }

  @Test
  fun googleIdTokenExchange_invalidOrEmptyTokensReturnErrorWithoutSession() = runBlocking {
    val userRepo = FirestoreUserRepository(firestore)

    val emptyResult = withTimeout(TIMEOUT_MS) {
      AuthRepository.signInWithGoogleIdToken(
        auth = auth,
        userRepository = userRepo,
        idToken = "",
        fallbackEmail = "guest@gmail.com",
        fallbackName = "Guest"
      )
    }
    assertTrue(emptyResult is FirebaseAuthResult.Error)
    assertNull(auth.currentUser)

    val malformedResult = withTimeout(TIMEOUT_MS) {
      AuthRepository.signInWithGoogleIdToken(
        auth = auth,
        userRepository = userRepo,
        idToken = "malformed.google.idtoken",
        fallbackEmail = "guest@gmail.com",
        fallbackName = "Guest"
      )
    }
    assertTrue("Expected malformed Google ID token to return Error, got: $malformedResult", malformedResult is FirebaseAuthResult.Error)
    assertNull(auth.currentUser)
  }

  @Test
  fun sessionPersistenceAndRestart_restoresAuthenticatedCustomerAndHandlesExpiredAndLoggedOutSessions() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val email = uniqueEmail("session.restore")
    val userRepo = FirestoreUserRepository(firestore)

    val regResult = withTimeout(TIMEOUT_MS) {
      AuthRepository.registerWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        fullName = "Restored Customer",
        email = email,
        password = "SessionPass123"
      )
    }
    assertTrue("Expected registration success, got: $regResult", regResult is FirebaseAuthResult.Success)
    val reg = regResult as FirebaseAuthResult.Success

    // Simulate app restart where SharedPreferences were cleared or stale, but FirebaseAuth remains signed in
    UserSessionManager.clearSession(context)
    assertFalse(UserSessionManager.isLoggedIn(context))

    val restored = withTimeout(TIMEOUT_MS) {
      AuthRepository.restoreSession(context = context, auth = auth, userRepository = userRepo)
    }
    assertTrue("Expected SessionRestoreResult.Authenticated, got: $restored", restored is SessionRestoreResult.Authenticated)
    val authenticated = restored as SessionRestoreResult.Authenticated
    assertEquals(reg.userId, authenticated.userId)
    assertEquals(email, authenticated.email)
    assertEquals("Restored Customer", authenticated.fullName)
    assertEquals("CUSTOMER", authenticated.role)
    assertTrue(UserSessionManager.isLoggedIn(context))
    assertEquals(reg.userId, UserSessionManager.getUserId(context))

    // Verify NO password or credential material is saved in SharedPreferences
    val prefs = context.getSharedPreferences("peter_chapati_session_prefs", Context.MODE_PRIVATE)
    assertFalse(prefs.all.keys.any { it.contains("password", ignoreCase = true) || it.contains("token", ignoreCase = true) })

    // Simulate server-side account invalidation / expiration while client still holds cached user
    withContext(Dispatchers.IO) {
      deleteEmulatorUser(reg.userId)
    }
    val expired = withTimeout(TIMEOUT_MS) {
      AuthRepository.restoreSession(context = context, auth = auth, userRepository = userRepo)
    }
    assertTrue("Expected SessionRestoreResult.SessionExpired, got: $expired", expired is SessionRestoreResult.SessionExpired)
    assertFalse(UserSessionManager.isLoggedIn(context))
    assertNull(auth.currentUser)

    // Unauthenticated restart
    val unauth = withTimeout(TIMEOUT_MS) {
      AuthRepository.restoreSession(context = context, auth = auth, userRepository = userRepo)
    }
    assertEquals(SessionRestoreResult.Unauthenticated, unauth)
  }

  @Test
  fun logout_clearsFirebaseAuthSessionPrefsAndProtectedInMemoryData() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val email = uniqueEmail("logout.clean")
    val userRepo = FirestoreUserRepository(firestore)

    val regResult = withTimeout(TIMEOUT_MS) {
      AuthRepository.registerWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        fullName = "Logout User",
        email = email,
        password = "LogoutPass123"
      )
    }
    assertTrue("Expected registration success, got: $regResult", regResult is FirebaseAuthResult.Success)
    val reg = regResult as FirebaseAuthResult.Success

    UserSessionManager.saveSession(
      context = context,
      email = reg.email,
      fullName = reg.fullName,
      userId = reg.userId,
      role = reg.role
    )
    UserSessionManager.savePaymentMethod(
      context = context,
      phone = "+255712345678",
      name = "Logout User",
      provider = "M-Pesa"
    )
    assertTrue(UserSessionManager.isLoggedIn(context))

    withTimeout(TIMEOUT_MS) {
      AuthRepository.signOutSuspend(context = context, auth = auth)
    }

    assertNull(auth.currentUser)
    assertFalse(UserSessionManager.isLoggedIn(context))
    assertNull(UserSessionManager.getUserId(context))
    assertEquals("", UserSessionManager.getCustomerEmail(context))
    assertEquals("", UserSessionManager.getSavedPaymentPhone(context))
    assertEquals("", UserSessionManager.getSavedPaymentName(context))
    assertTrue(OrderRepository.getActiveOrders(context).isEmpty())
  }

  @Test
  fun adminRolePreservation_andPreventionOfClientRoleEscalation() = runBlocking {
    val userRepo = FirestoreUserRepository(firestore)

    // 1. Existing ADMIN profile is preserved by getOrCreateCustomerProfile
    val adminEmail = "peterchapati.dev@gmail.com"
    val adminUid = signInTestUser(adminEmail)
    withContext(Dispatchers.IO) {
      seedAdminRoleDocumentInEmulator(adminUid, adminEmail, "Peter Admin")
    }
    val preservedAdmin = withTimeout(TIMEOUT_MS) {
      userRepo.getOrCreateCustomerProfile(
        user = checkNotNull(auth.currentUser),
        fallbackFullName = "Attempted Overwrite"
      ).getOrThrow()
    }
    assertEquals(UserSessionManager.ROLE_ADMIN, preservedAdmin.role)
    assertEquals("Peter Admin", preservedAdmin.fullName)
    auth.signOut()

    // 2. Client cannot create /users/{uid} with role = ADMIN
    val attackerEmail = uniqueEmail("attacker.create")
    val attackerUid = signInTestUser(attackerEmail)
    try {
      withTimeout(TIMEOUT_MS) {
        firestore.collection("users").document(attackerUid).set(
          mapOf(
            "uid" to attackerUid,
            "email" to attackerEmail,
            "fullName" to "Attacker",
            "phone" to "",
            "role" to "ADMIN",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).awaitResult()
      }
      fail("Expected PERMISSION_DENIED when creating user profile with ADMIN role")
    } catch (e: Throwable) {
      val firestoreException = e.unwrapFirestoreException()
      assertNotNull(firestoreException)
      assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException?.code)
    }

    // 3. After creating valid CUSTOMER profile, client cannot escalate role to ADMIN on update
    withTimeout(TIMEOUT_MS) {
      userRepo.getOrCreateCustomerProfile(
        user = checkNotNull(auth.currentUser),
        fallbackFullName = "Regular Customer"
      ).getOrThrow()
    }
    try {
      withTimeout(TIMEOUT_MS) {
        firestore.collection("users").document(attackerUid)
          .set(mapOf("role" to "ADMIN"), SetOptions.merge())
          .awaitResult()
      }
      fail("Expected PERMISSION_DENIED when escalating CUSTOMER role to ADMIN")
    } catch (e: Throwable) {
      val firestoreException = e.unwrapFirestoreException()
      assertNotNull(firestoreException)
      assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException?.code)
    }
  }

  @Test
  fun automaticPortalResolution_verifiedAllowlistedAdminsRouteToAdmin_unverifiedAndCustomersRouteToCustomer() = runBlocking {
    val userRepo = FirestoreUserRepository(firestore)

    // 1. Unverified allowlisted email -> NOT authorized as admin, resolves to CUSTOMER and blocked from admin queries
    val unverifiedUid = signInTestUser("lazarobenitho.dev@gmail.com")
    withContext(Dispatchers.IO) { setEmulatorEmailVerified(unverifiedUid, false) }
    auth.signOut()
    val unverifiedResult = withTimeout(TIMEOUT_MS) {
      AuthRepository.signInWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        email = "lazarobenitho.dev@gmail.com",
        password = "password123"
      )
    } as FirebaseAuthResult.Success
    assertFalse(unverifiedResult.isAuthorizedAdmin)
    assertEquals(AppPortal.CUSTOMER, AuthRepository.resolvePortal(auth.currentUser))
    try {
      withTimeout(TIMEOUT_MS) { firestore.collection("orders").get().awaitResult() }
      fail("Unverified email must be denied admin Firestore access")
    } catch (e: Throwable) {
      assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.unwrapFirestoreException()?.code)
    }
    withContext(Dispatchers.IO) { deleteEmulatorUser(unverifiedUid) }
    auth.signOut()

    // 2. Both allowlisted admins with verified email -> isAuthorizedAdmin == true, ADMIN portal, backend reads allowed
    val adminEmails = listOf("peterchapati.dev@gmail.com", "lazarobenitho.dev@gmail.com")
    for (adminEmail in adminEmails) {
      val adminUid = signInVerifiedAdminTestUser(adminEmail)
      withContext(Dispatchers.IO) {
        seedAdminRoleDocumentInEmulator(adminUid, adminEmail, "Admin Staff")
      }
      val loginResult = withTimeout(TIMEOUT_MS) {
        AuthRepository.signInWithEmailAndPassword(
          auth = auth,
          userRepository = userRepo,
          email = adminEmail,
          password = "password123"
        )
      } as FirebaseAuthResult.Success
      assertTrue("Expected $adminEmail to resolve as authorized admin", loginResult.isAuthorizedAdmin)
      assertEquals(AppPortal.ADMIN, AuthRepository.resolvePortal(auth.currentUser))
      assertEquals(UserSessionManager.ROLE_ADMIN, loginResult.role)
      val adminReadSnapshot = withTimeout(TIMEOUT_MS) { firestore.collection("orders").get().awaitResult() }
      assertNotNull("Expected $adminEmail to have backend admin read access", adminReadSnapshot)
      auth.signOut()
    }

    // 3. Ordinary customer -> CUSTOMER portal even if verified, never granted admin privileges
    val customerEmail = uniqueEmail("ordinary.customer")
    signInVerifiedAdminTestUser(customerEmail)
    val customerLogin = withTimeout(TIMEOUT_MS) {
      AuthRepository.signInWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        email = customerEmail,
        password = "password123"
      )
    } as FirebaseAuthResult.Success
    assertFalse(customerLogin.isAuthorizedAdmin)
    assertEquals("CUSTOMER", customerLogin.role)
    assertEquals(AppPortal.CUSTOMER, AuthRepository.resolvePortal(auth.currentUser))
    try {
      withTimeout(TIMEOUT_MS) { firestore.collection("orders").get().awaitResult() }
      fail("Ordinary customer must be denied admin order list")
    } catch (e: Throwable) {
      assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.unwrapFirestoreException()?.code)
    }
  }

  @Test
  fun persistentAdminSessionRestore_preservesAdminRoleAcrossLoginRestoreAndLogout() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val userRepo = FirestoreUserRepository(firestore)
    val adminEmail = "lazarobenitho.dev@gmail.com"
    val adminUid = signInVerifiedAdminTestUser(adminEmail)
    withContext(Dispatchers.IO) {
      seedAdminRoleDocumentInEmulator(adminUid, adminEmail, "Lazaro Admin")
    }

    // Clear local cache to simulate fresh process start with persisted Firebase Auth session
    UserSessionManager.clearSession(context)
    val restored = withTimeout(TIMEOUT_MS) {
      AuthRepository.restoreSession(context = context, auth = auth, userRepository = userRepo)
    }
    assertTrue("Expected authenticated admin restore, got: $restored", restored is SessionRestoreResult.Authenticated)
    val authRestored = restored as SessionRestoreResult.Authenticated
    assertTrue(authRestored.isAuthorizedAdmin)
    assertEquals(UserSessionManager.ROLE_ADMIN, authRestored.role)
    assertEquals(
      AppPortal.ADMIN,
      AuthRepository.resolvePortal(isSignedIn = true, role = authRestored.role)
    )

    // Verify Firestore ADMIN role preserved after restoreSession
    val profileAfterRestore = withTimeout(TIMEOUT_MS) { userRepo.getUserProfile(adminUid).getOrThrow() }
    assertEquals(UserSessionManager.ROLE_ADMIN, profileAfterRestore?.role)

    // Explicit logout clears auth & prevents auto-restore on next launch
    withTimeout(TIMEOUT_MS) {
      AuthRepository.signOutSuspend(context = context, auth = auth)
    }
    val afterLogoutRestore = withTimeout(TIMEOUT_MS) {
      AuthRepository.restoreSession(context = context, auth = auth, userRepository = userRepo)
    }
    assertEquals(SessionRestoreResult.Unauthenticated, afterLogoutRestore)
    assertEquals(AppPortal.AUTH, AuthRepository.resolvePortal(auth.currentUser))

    // Re-signing in still preserves existing ADMIN Firestore role
    val relogin = withTimeout(TIMEOUT_MS) {
      AuthRepository.signInWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        email = adminEmail,
        password = "password123"
      )
    } as FirebaseAuthResult.Success
    assertTrue(relogin.isAuthorizedAdmin)
    assertEquals(UserSessionManager.ROLE_ADMIN, relogin.role)
    val profileAfterRelogin = withTimeout(TIMEOUT_MS) { userRepo.getUserProfile(adminUid).getOrThrow() }
    assertEquals(UserSessionManager.ROLE_ADMIN, profileAfterRelogin?.role)
  }

  @Test
  fun adminRoleAssignment_routesVerifiedAdminToAdminPortalAndGrantsUnifiedPermissions() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val userRepo = FirestoreUserRepository(firestore)
    val primaryAdminEmail = "peterchapati.dev@gmail.com"
    val primaryAdminUid = signInVerifiedAdminTestUser(primaryAdminEmail)
    val assignedAdminEmail = uniqueEmail("admin.member")
    val assignedAdminUid = signInVerifiedAdminTestUser(assignedAdminEmail)
    val customerEmail = uniqueEmail("ordinary.buyer")
    signInVerifiedAdminTestUser(customerEmail)
    auth.signOut()

    // Existing Admin assigns ADMIN role via FirestoreUserRepository
    signInVerifiedAdminTestUser(primaryAdminEmail)
    val assignResult = withTimeout(TIMEOUT_MS) {
      userRepo.assignUserRoleByEmail(
        email = assignedAdminEmail,
        role = UserSessionManager.ROLE_ADMIN,
        actorUid = primaryAdminUid,
        actorEmail = primaryAdminEmail
      )
    }
    assertTrue("Expected admin role assignment to succeed: $assignResult", assignResult.isSuccess)
    auth.signOut()

    // Assigned Admin logs in -> resolves to ADMIN role & AppPortal.ADMIN with full unified permissions
    val adminLogin = withTimeout(TIMEOUT_MS) {
      AuthRepository.signInWithEmailAndPassword(
        auth = auth,
        userRepository = userRepo,
        email = assignedAdminEmail,
        password = "password123"
      )
    } as FirebaseAuthResult.Success
    assertEquals(UserSessionManager.ROLE_ADMIN, adminLogin.role)
    assertTrue(adminLogin.isAuthorizedAdmin)
    assertEquals(AppPortal.ADMIN, AuthRepository.resolvePortal(isSignedIn = true, role = adminLogin.role))

    val adminOrdersSnap = withTimeout(TIMEOUT_MS) { firestore.collection("orders").get().awaitResult() }
    assertNotNull("Expected verified admin to read orders", adminOrdersSnap)

    withTimeout(TIMEOUT_MS) {
      firestore.collection("menu_items").document("chapati").set(
        mapOf(
          "code" to "chapati",
          "title" to "Chapati Special",
          "subtitle" to "Fresh",
          "basePrice" to 700,
          "displayOrder" to 0,
          "isAvailable" to true
        )
      ).awaitResult()
    }

    withTimeout(TIMEOUT_MS) {
      AuthRepository.signOutSuspend(context = context, auth = auth)
    }

    // Customer still denied admin writes
    signInVerifiedAdminTestUser(customerEmail)
    try {
      withTimeout(TIMEOUT_MS) {
        firestore.collection("menu_items").document("chapati").set(mapOf("title" to "Customer Hijack")).awaitResult()
      }
      fail("Expected PERMISSION_DENIED when CUSTOMER attempts to edit menu_items")
    } catch (e: Throwable) {
      assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.unwrapFirestoreException()?.code)
    }

    withTimeout(TIMEOUT_MS) {
      AuthRepository.signOutSuspend(context = context, auth = auth)
    }
    UserSessionManager.clearSession(context)
    assertEquals(AppPortal.AUTH, AuthRepository.resolvePortal(auth.currentUser))
    assertTrue(assignedAdminUid.isNotBlank())
  }

  private companion object {
    const val TIMEOUT_MS = 10000L
  }
}
