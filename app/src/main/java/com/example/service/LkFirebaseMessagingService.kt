package com.example.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.LkStocksApplication
import com.example.MainActivity
import com.example.data.BackendAlertRepository
import com.example.data.provider.RepositoryProvider
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LkFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "LkFCMService"
        const val EXTRA_ALERT_ID = "EXTRA_ALERT_ID"
        const val EXTRA_ASSET_ID = "EXTRA_ASSET_ID"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New FCM registration token received: ${token.take(15)}...")

        // Send refreshed token to backend
        serviceScope.launch {
            try {
                val alertRepo = RepositoryProvider.alertRepository
                if (alertRepo is BackendAlertRepository) {
                    alertRepo.registerDeviceFcmToken(token, Build.MODEL ?: "Android Device")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed updating refreshed FCM token on backend: ${e.message}")
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d(TAG, "🔔 FCM Message received from: ${remoteMessage.from}")

        // 1. Extract payload data
        val data = remoteMessage.data
        val alertId = data["alertId"] ?: data["alert_id"] ?: ""
        val assetId = data["assetId"] ?: data["asset_id"] ?: ""
        val triggeredPrice = data["triggeredPrice"] ?: data["triggered_price"] ?: ""
        val targetPrice = data["targetPrice"] ?: data["target_price"] ?: ""

        // 2. Extract notification title and body
        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: "LK Stocks — Price Alert"

        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: if (assetId.isNotEmpty() && triggeredPrice.isNotEmpty()) {
                "$assetId reached $$triggeredPrice."
            } else if (assetId.isNotEmpty()) {
                "$assetId target reached."
            } else {
                "Your price target has been reached."
            }

        Log.d(TAG, "Displaying notification: Title='$title', Body='$body', AlertId='$alertId', AssetId='$assetId'")

        // 3. Show high-priority heads-up notification (works when app is open, backgrounded, or closed)
        showNotification(title, body, alertId, assetId)
    }

    private fun showNotification(
        title: String,
        body: String,
        alertId: String,
        assetId: String
    ) {
        val context = applicationContext

        // Create Intent to open MainActivity and show the corresponding alert
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ALERT_ID, alertId)
            putExtra(EXTRA_ASSET_ID, assetId)
        }

        val requestCode = if (alertId.isNotEmpty()) alertId.hashCode() else System.currentTimeMillis().toInt()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        // Acquire a wake lock to ensure the device turns on display when locked
        try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            val wakeLock = powerManager?.newWakeLock(
                android.os.PowerManager.PARTIAL_WAKE_LOCK or
                        android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        android.os.PowerManager.ON_AFTER_RELEASE,
                "lkstocks:alert_notification_wakelock"
            )
            wakeLock?.acquire(5000)
        } catch (e: Exception) {
            Log.d(TAG, "WakeLock optional notice: ${e.message}")
        }

        val notificationBuilder = NotificationCompat.Builder(context, LkStocksApplication.CHANNEL_ID)
            .setSmallIcon(com.example.R.drawable.ic_notification)
            .setColor(androidx.core.content.ContextCompat.getColor(context, com.example.R.color.crypto_gold))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(pendingIntent, true)

        try {
            val notificationManager = NotificationManagerCompat.from(context)
            val notificationId = if (alertId.isNotEmpty()) alertId.hashCode() else System.currentTimeMillis().toInt()
            notificationManager.notify(notificationId, notificationBuilder.build())
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission not granted: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Error displaying notification: ${e.message}", e)
        }
    }
}
