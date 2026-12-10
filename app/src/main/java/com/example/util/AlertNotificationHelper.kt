package com.example.util

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.LkStocksApplication
import com.example.MainActivity
import com.example.R
import com.example.model.PriceAlert
import com.example.model.AlertCondition
import com.example.model.AlertStatus
import com.example.viewmodel.AlertUiState
import kotlinx.coroutines.delay

/**
 * Posts a real system (heads-up) notification when a price alert triggers
 * locally. Previously a locally triggered alert only played a sound
 * (SoundNotifier) and showed in-app UI, so no system pop-up appeared
 * while the app was open. The notification is posted on the new
 * high-importance channel lk_stocks_price_alerts_v4
 * (LkStocksApplication.CHANNEL_ID). Android cannot change the importance
 * of an already-created channel, so the v4 channel is used instead of
 * the old v3 channel.
 */
object AlertNotificationHelper {
    // v1.5: ids ja notificados nesta sessao, para nao duplicar o pop-up
    private val postedAlertIds = mutableSetOf<String>()

    private const val TAG = "AlertNotification"

    /**
     * Posts a system notification for the most recently triggered alert
     * in the state provided by [stateProvider], when that alert triggered
     * around [triggerTime]. Called from MainActivity when
     * uiState.soundNotificationTrigger fires. The alert list is updated by
     * the repository around the same time as the trigger, so this retries
     * once after a short delay when the triggered alert is not in the
     * state yet.
     */
    suspend fun postTriggeredAlertNotification(
        context: Context,
        stateProvider: () -> AlertUiState,
        triggerTime: Long
    ) {
        if (postOnce(context, stateProvider(), triggerTime)) return
        delay(800)
        postOnce(context, stateProvider(), triggerTime)
    }

    private fun postOnce(
        context: Context,
        uiState: AlertUiState,
        triggerTime: Long,
        onPosted: (PriceAlert) -> Unit = {}
    ): Boolean {
        val triggeredAlert = uiState.triggeredAlerts
            .filter { (it.triggeredAt ?: 0L) >= triggerTime - 24L * 60L * 60L * 1000L && !it.notificationShown }
            .maxByOrNull { it.triggeredAt ?: 0L }
            ?: return false
            if (postedAlertIds.contains(triggeredAlert.id)) return false
        val currentPrice = uiState.allQuotes[triggeredAlert.asset]?.currentPrice
            ?: triggeredAlert.triggeredPrice
        if (!showTriggeredAlertNotification(context, triggeredAlert, currentPrice)) return false
        postedAlertIds.add(triggeredAlert.id)
        onPosted(triggeredAlert)
        return true
    }
    fun postUnnotifiedTriggeredAlerts(context: Context, stateProvider: () -> AlertUiState, onNotified: (PriceAlert) -> Unit): Boolean {
        return postOnce(context, stateProvider(), System.currentTimeMillis(), onNotified)
    }
    fun hasNotificationPermission(context: Context): Boolean {

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    fun postTestNotification(context: Context): Boolean {



if (!hasNotificationPermission(context)) {

    Log.w(TAG, "POST_NOTIFICATIONS not granted, cannot post test notification")


return false
    }
    val testAlert = PriceAlert(
        asset = "DELL",
        targetPrice = 300.0,
        condition = AlertCondition.GREATER_OR_EQUAL,
        status = AlertStatus.TRIGGERED,
        triggeredAt = System.currentTimeMillis(),
        triggeredPrice = 300.0
    )
return showTriggeredAlertNotification(context, testAlert, 300.0, "Teste - DELL atingiu US$ 300,00 (alvo: US$ 300,00)")
    }
    fun showTriggeredAlertNotification(
        context: Context,
        alert: PriceAlert,
        currentPrice: Double?,
        contentTextOverride: String? = null
    ): Boolean {
        // Android 13+: without POST_NOTIFICATIONS the system silently
        // drops the notification. The in-app alert and sound still work.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted, skipping system notification for " + alert.asset)
            return false
        }

        val price = currentPrice ?: alert.triggeredPrice ?: alert.targetPrice
        val targetText = Formatters.formatCurrency(alert.targetPrice)
        val currentText = Formatters.formatCurrency(price)
        val contentText = contentTextOverride ?: alert.asset + " " + alert.condition.symbol + " " + targetText + " \u2014 pre\u00e7o atual " + currentText

        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra("alertId", alert.id)
            putExtra("assetId", alert.asset)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            alert.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(context, LkStocksApplication.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Alerta de pre\u00e7o acionado")
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setDefaults(Notification.DEFAULT_ALL)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(pendingIntent)
            .build()

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(alert.id.hashCode(), notification)
        Log.d(TAG, "System notification posted for " + alert.asset + ": " + contentText)
        return true
    }
}
