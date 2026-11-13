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

/**
 * Global Notification System for PETER CHAPATI.
 * Dispatches high-priority heads-up notifications across both Customer and Admin apps
 * for every critical step of the order lifecycle.
 */
object NotificationHelper {
  private const val CHANNEL_ID = "peter_chapati_orders"
  private const val CHANNEL_NAME = "Peter Chapati Orders & Updates"

  fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        CHANNEL_NAME,
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = "Live updates and alerts for your Peter Chapati orders"
        enableLights(true)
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

  fun showNotification(
    context: Context,
    title: String,
    message: String,
    notificationId: Int = (System.currentTimeMillis() % 10000).toInt()
  ) {
    createNotificationChannel(context)

    try {
      val notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(message)
        .setStyle(NotificationCompat.BigTextStyle().bigText(message))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setDefaults(NotificationCompat.DEFAULT_ALL)
        .setAutoCancel(true)
        .build()

      val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      notificationManager?.notify(notificationId, notification)
    } catch (_: Exception) {
      // Ignored if permissions not granted or background restriction
    }
  }

  fun notifyNewOrder(context: Context, orderNumber: String, customerName: String) {
    showNotification(
      context = context,
      title = "New Order Received",
      message = "Order $orderNumber from $customerName is awaiting review."
    )
  }

  fun notifyOrderAccepted(context: Context, orderNumber: String, customerName: String = "Valued Customer") {
    val cleanName = customerName.ifBlank { "Valued Customer" }
    showNotification(
      context = context,
      title = "Order Accepted",
      message = "$cleanName your order has been accepted you will be notified when is ready"
    )
  }

  fun notifyOrderCooking(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order in Kitchen",
      message = "Order $orderNumber is currently being prepared in the kitchen."
    )
  }

  fun notifyOrderReady(context: Context, orderNumber: String, customerName: String?) {
    val cleanName = if (!customerName.isNullOrBlank()) customerName.trim() else "Customer"
    showNotification(
      context = context,
      title = "Order Ready",
      message = "Dear $cleanName your order is ready"
    )
  }

  fun notifyOrderCompleted(context: Context, orderNumber: String) {
    showNotification(
      context = context,
      title = "Order Completed",
      message = "Order $orderNumber has been completed. Enjoy your meal."
    )
  }
}
