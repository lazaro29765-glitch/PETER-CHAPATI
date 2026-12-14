package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AuthRepository
import com.example.data.UserSessionManager

enum class NotificationAudience {
  CUSTOMER,
  ADMIN
}

/**
 * Global Notification System for PETER CHAPATI.
 * Enforces strict role isolation between Customer and Admin modes:
 * - Customers receive only customer order progress alerts.
 * - Admins in Admin Mode receive incoming customer order alerts (never customer progress notifications).
 */
object NotificationHelper {
  private const val CHANNEL_ID_CUSTOMER = "peter_chapati_orders"
  private const val CHANNEL_NAME_CUSTOMER = "Order Updates"
  private const val CHANNEL_ID_ADMIN = "peter_chapati_admin_orders"
  private const val CHANNEL_NAME_ADMIN = "Incoming Kitchen Orders"
  private const val BRAND_ACCENT_COLOR = 0xFFE87A00.toInt()

  fun createNotificationChannel(
    context: Context,
    audience: NotificationAudience = NotificationAudience.CUSTOMER
  ) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val isAdminChannel = audience == NotificationAudience.ADMIN
      val channelId = if (isAdminChannel) CHANNEL_ID_ADMIN else CHANNEL_ID_CUSTOMER
      val channelName = if (isAdminChannel) CHANNEL_NAME_ADMIN else CHANNEL_NAME_CUSTOMER
      val channelDesc = if (isAdminChannel) {
        "Alerts for incoming customer orders awaiting admin review"
      } else {
        "Live status updates and alerts for your orders"
      }
      val channel = NotificationChannel(
        channelId,
        channelName,
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = channelDesc
        enableLights(true)
        lightColor = BRAND_ACCENT_COLOR
        enableVibration(true)
        setShowBadge(true)
      }
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.createNotificationChannel(channel)
    }
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  /**
   * Resolves the currently authenticated role using Firebase Auth as primary source of truth,
   * falling back to active local session state when FirebaseAuth has not initialized/emulated.
   * Returns null when signed out.
   */
  fun resolveActiveAudience(context: Context): NotificationAudience? {
    val currentUser = AuthRepository.getCurrentUser()
    if (currentUser != null) {
      val authorizedRole = AuthRepository.resolveRoleForUser(context, currentUser)
      val effectiveRole = if (AuthRepository.isAuthorizedAdmin(context, currentUser)) {
        UserSessionManager.resolveEffectivePortalRole(context, authorizedRole)
      } else {
        UserSessionManager.ROLE_CUSTOMER
      }
      return if (effectiveRole == UserSessionManager.ROLE_ADMIN) {
        NotificationAudience.ADMIN
      } else {
        NotificationAudience.CUSTOMER
      }
    }

    if (UserSessionManager.isLoggedIn(context)) {
      val cachedEmail = UserSessionManager.getCustomerEmail(context)
      val authorizedRole = if (
        UserSessionManager.isWhitelistedAdminEmail(cachedEmail) ||
        UserSessionManager.isAdmin(context)
      ) {
        UserSessionManager.ROLE_ADMIN
      } else {
        UserSessionManager.ROLE_CUSTOMER
      }
      val effectiveRole = UserSessionManager.resolveEffectivePortalRole(context, authorizedRole)
      return if (effectiveRole == UserSessionManager.ROLE_ADMIN) {
        NotificationAudience.ADMIN
      } else {
        NotificationAudience.CUSTOMER
      }
    }
    return null
  }

  fun cancelAllNotifications(context: Context) {
    try {
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.cancelAll()
    } catch (_: Exception) {
    }
  }

  private fun orderNotificationId(orderNumber: String): Int {
    val clean = orderNumber.trim()
    return if (clean.isEmpty()) 1001 else clean.hashCode()
  }

  fun buildOrderNotification(
    context: Context,
    title: String,
    message: String,
    audience: NotificationAudience = NotificationAudience.CUSTOMER
  ): android.app.Notification {
    createNotificationChannel(context, audience)
    val channelId = if (audience == NotificationAudience.ADMIN) {
      CHANNEL_ID_ADMIN
    } else {
      CHANNEL_ID_CUSTOMER
    }
    return NotificationCompat.Builder(context, channelId)
      .setSmallIcon(R.drawable.ic_notification_logo)
      .setColor(BRAND_ACCENT_COLOR)
      .setContentTitle(title)
      .setContentText(message)
      .setStyle(NotificationCompat.BigTextStyle().bigText(message))
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setDefaults(NotificationCompat.DEFAULT_ALL)
      .setAutoCancel(true)
      .build()
  }

  fun showNotification(
    context: Context,
    title: String,
    message: String,
    notificationId: Int = (System.currentTimeMillis() % 10000).toInt(),
    audience: NotificationAudience = NotificationAudience.CUSTOMER
  ) {
    // Hard role-isolation guard: never deliver notifications belonging to another role or while signed out
    val activeAudience = resolveActiveAudience(context) ?: return
    if (activeAudience != audience) return
    if (audience == NotificationAudience.CUSTOMER && !UserSessionManager.isNotificationsEnabled(context)) return

    try {
      val notification = buildOrderNotification(context, title, message, audience)
      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.notify(notificationId, notification)
    } catch (_: Exception) {
      // Ignored if permissions not granted or background restriction
    }
  }

  // ==========================================
  // ADMIN-ONLY NOTIFICATIONS
  // ==========================================

  fun notifyAdminNewOrder(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "New Customer Order",
      message = "Order $orderNumber has been received and is awaiting admin review.",
      notificationId = orderNotificationId("admin_$orderNumber"),
      audience = NotificationAudience.ADMIN
    )
  }

  fun notifyAdminOrderDeleted(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order Deleted",
      message = "Customer deleted order $orderNumber before cooking time.",
      notificationId = orderNotificationId("admin_deleted_$orderNumber"),
      audience = NotificationAudience.ADMIN
    )
  }

  @Suppress("UNUSED_PARAMETER")
  fun notifyNewOrder(context: Context, orderNumber: String, customerName: String = "") {
    notifyAdminNewOrder(context = context, orderNumber = orderNumber)
  }

  // ==========================================
  // CUSTOMER-ONLY NOTIFICATIONS
  // ==========================================

  fun notifyCustomerOrderSubmitted(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order Submitted",
      message = "Order $orderNumber has been received and is awaiting review.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }

  @Suppress("UNUSED_PARAMETER")
  fun notifyOrderAccepted(context: Context, orderNumber: String, customerName: String = "") {
    showNotification(
      context = context,
      title = "Order Accepted",
      message = "Order $orderNumber has been accepted.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }

  fun notifyOrderCooking(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order in Kitchen",
      message = "Order $orderNumber is being prepared.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }

  @Suppress("UNUSED_PARAMETER")
  fun notifyOrderReady(context: Context, orderNumber: String, customerName: String? = null) {
    showNotification(
      context = context,
      title = "Order Ready",
      message = "Order $orderNumber is ready for collection.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }

  fun notifyOrderCompleted(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order Completed",
      message = "Order $orderNumber has been completed.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }

  fun notifyOrderRejected(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order Update",
      message = "Order $orderNumber could not be confirmed.",
      notificationId = orderNotificationId(orderNumber),
      audience = NotificationAudience.CUSTOMER
    )
  }
}
