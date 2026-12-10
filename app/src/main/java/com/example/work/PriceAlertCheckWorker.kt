package com.example.work

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.BinancePriceRepository
import com.example.data.LocalPersistence
import com.example.model.AlertCondition
import com.example.model.AlertStatus
import com.example.model.CryptoAsset
import com.example.util.AlertNotificationHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/**
 * Background price-alert check (v1.4).
 *
 * v1.3 only checked prices while the app was open (MainActivity /
 * AlertViewModel), so an alert was only discovered on the next app open.
 * This worker runs even when the app is closed or in the background.
 *
 * NOTE - Android WorkManager PeriodicWorkRequest minimum interval is
 * 15 minutes. This is periodic background checking, NOT instant /
 * 1-minute real-time push. This is the best an app alone can do without
 * a working server push.
 */
class PriceAlertCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            LocalPersistence.init(applicationContext)
            // v1.5: regista a hora da verificacao em segundo plano
            applicationContext.getSharedPreferences("lk_stocks_background_check", Context.MODE_PRIVATE)
            .edit().putLong("last_check_millis", System.currentTimeMillis()).apply()

            // If notifications are disabled, mark nothing as triggered:
            // the alert must stay WAITING so it is still visible when the
            // app next opens (MainActivity already shows an in-app message
            // asking the user to enable notifications). Marking it
            // TRIGGERED here would silently hide it.
            if (!areNotificationsAllowed()) {
                Log.i(TAG, "POST_NOTIFICATIONS not granted; leaving alerts WAITING")
                return Result.success()
            }

            val alerts = LocalPersistence.loadAlerts().orEmpty()
            val waiting = alerts.filter { it.status == AlertStatus.WAITING }
            if (waiting.isEmpty()) return Result.success()

            val assets = LocalPersistence.loadAssets()
                ?.takeIf { it.isNotEmpty() }
                ?: CryptoAsset.DEFAULT_ASSETS
            if (assets.isEmpty()) return Result.success()

            // Same price source the app uses. Only the one-shot
            // refreshAllAssets + the current quotes are used here.
            val priceRepository = BinancePriceRepository()
            withTimeoutOrNull(REFRESH_TIMEOUT_MS) {
                priceRepository.refreshAllAssets(assets)
            }
            val quotes = priceRepository.observeAllQuotes().first()
            if (quotes.isEmpty()) return Result.success()

            val updated = alerts.toMutableList()
            var changed = false
            for (alert in waiting) {
                val currentPrice = quotes[alert.asset]?.currentPrice ?: continue
                val hit = when (alert.condition) {
                    AlertCondition.GREATER_OR_EQUAL -> currentPrice >= alert.targetPrice
                    AlertCondition.LESS_OR_EQUAL -> currentPrice <= alert.targetPrice
                }
                if (!hit) continue
                val triggered = alert.copy(
                    status = AlertStatus.TRIGGERED,
                    triggeredPrice = currentPrice,
                    triggeredAt = System.currentTimeMillis()
                )
                val index = updated.indexOfFirst { it.id == alert.id }
                if (index >= 0) updated[index] = triggered
                changed = true
                
                // v1.5: so marca notificationShown se o pop-up saiu
                val posted = AlertNotificationHelper.showTriggeredAlertNotification(
                    applicationContext, triggered, currentPrice
                )
                if (posted && index >= 0) updated[index] = triggered.copy(notificationShown = true)
            }
            if (changed) LocalPersistence.saveAlerts(updated)
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Background alert check failed", e)
            // Do not retry: the next periodic run (15 minutes) checks again.
            Result.success()
        }
    }

    private fun areNotificationsAllowed(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val UNIQUE_WORK_NAME = "price_alert_check"
        private const val TAG = "PriceAlertCheckWorker"
        private const val REFRESH_TIMEOUT_MS = 90_000L

        /**
         * Schedules the periodic background check. Android WorkManager
         * PeriodicWorkRequest minimum interval is 15 minutes - this is
         * periodic background checking, NOT instant / 1-minute real-time
         * push. Constraints require any network (NOT Wi-Fi only) and do
         * NOT require charging, so the check can run on battery / mobile
         * data. ExistingPeriodicWorkPolicy.KEEP avoids duplicates.
         */
        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<PriceAlertCheckWorker>(
                15, TimeUnit.MINUTES
            ).setConstraints(constraints).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

