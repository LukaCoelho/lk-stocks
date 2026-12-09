package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import com.example.data.BackendAlertRepository
import com.example.data.LocalPersistence
import com.example.data.provider.RepositoryProvider
import com.example.work.PriceAlertCheckWorker
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class LkStocksApplication : Application() {

    companion object {
                const val CHANNEL_ID = "lk_stocks_price_alerts_v4"
        const val CHANNEL_NAME = "LK Stocks Price Alerts"
        private const val TAG = "LkStocksApp"
    }

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        LocalPersistence.init(this)
        createNotificationChannel()
        // Background price-alert check every 15 minutes (WorkManager minimum).
        PriceAlertCheckWorker.schedule(this)
        initializeAndSyncFcmToken()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Remove legacy channels so Android OS does not use outdated lock-screen restrictions
            try {
                notificationManager.deleteNotificationChannel("lk_stocks_price_alerts_v1")
                notificationManager.deleteNotificationChannel("lk_stocks_price_alerts_v2")
            notificationManager.deleteNotificationChannel("lk_stocks_price_alerts_v3")
            } catch (e: Exception) {
                Log.d(TAG, "Legacy channel cleanup: ${e.message}")
            }

            val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()

            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = "High-priority alerts when financial assets reach target prices"
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                enableLights(true)
                lightColor = android.graphics.Color.argb(255, 212, 175, 55)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500)
                setSound(defaultSoundUri, audioAttributes)
                setShowBadge(true)
                setBypassDnd(true)
            }

            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "Notification channel '$CHANNEL_ID' configured with VISIBILITY_PUBLIC & USAGE_ALARM.")
        }
    }

    fun initializeAndSyncFcmToken() {
        try {
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    Log.w(TAG, "Fetching FCM registration token failed: ${task.exception?.message}")
                    return@addOnCompleteListener
                }

                // Get new FCM registration token
                val token = task.result
                Log.d(TAG, "Current FCM device token obtained: ${token.take(15)}...")

                // Send/register token with backend
                applicationScope.launch {
                    try {
                        val alertRepo = RepositoryProvider.alertRepository
                        if (alertRepo is BackendAlertRepository) {
                            alertRepo.registerDeviceFcmToken(token, Build.MODEL ?: "Android Device")
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed syncing FCM token to backend: ${e.message}")
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "FCM initialization note: ${e.message}")
        }
    }
}
