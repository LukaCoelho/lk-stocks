package com.example.data

import android.util.Log
import com.example.data.remote.BackendApiService
import com.example.data.remote.BackendClient
import com.example.data.remote.dto.CreateAlertRequest
import com.example.data.remote.dto.RemoteAlertDto
import com.example.data.remote.dto.UpdateAlertRequest
import com.example.model.AlertCondition
import com.example.model.AlertStatus
import com.example.model.PriceAlert
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class BackendSyncStatus {
    SYNCED,
    SYNCING,
    OFFLINE_LOCAL,
    ERROR
}

class BackendAlertRepository(
    private val apiService: BackendApiService = BackendClient.getService(),
    private val userId: String = "default_user",
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AlertRepository {

    private val tag = "BackendAlertRepo"
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val now = System.currentTimeMillis()
    private val initialAlerts = listOf(
        PriceAlert(
            id = "alert_btc_120k",
            asset = "BTC/USD",
            exchange = "TradingView",
            targetPrice = 120000.00,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            createdAt = now - 3600_000 * 4,
            triggeredAt = null,
            note = "Bullish breakout target"
        ),
        PriceAlert(
            id = "alert_btc_110k",
            asset = "BTC/USD",
            exchange = "TradingView",
            targetPrice = 110000.00,
            condition = AlertCondition.LESS_OR_EQUAL,
            status = AlertStatus.WAITING,
            createdAt = now - 3600_000 * 12,
            triggeredAt = null,
            note = "Dip buy support"
        ),
        PriceAlert(
            id = "alert_btc_130k",
            asset = "BTC/USD",
            exchange = "TradingView",
            targetPrice = 130000.00,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            createdAt = now - 3600_000 * 24,
            triggeredAt = null,
            note = "ATH milestone target"
        ),
        PriceAlert(
            id = "alert_petr4_38",
            asset = "PETR4",
            exchange = "TradingView (B3)",
            targetPrice = 38.00,
            condition = AlertCondition.LESS_OR_EQUAL,
            status = AlertStatus.WAITING,
            createdAt = now - 3600_000 * 10,
            triggeredAt = null,
            note = "B3 support level"
        ),
        PriceAlert(
            id = "alert_btc_115k_triggered",
            asset = "BTC/USD",
            exchange = "TradingView",
            targetPrice = 115000.00,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.TRIGGERED,
            createdAt = now - 3600_000 * 48,
            triggeredAt = now - 3600_000 * 6,
            triggeredPrice = 115023.00,
            note = "Triggered at $115,023"
        ),
        PriceAlert(
            id = "alert_aapl_230_triggered",
            asset = "AAPL",
            exchange = "TradingView",
            targetPrice = 230.00,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.TRIGGERED,
            createdAt = now - 3600_000 * 36,
            triggeredAt = now - 3600_000 * 14,
            triggeredPrice = 231.45,
            note = "Triggered at $231.45"
        )
    )

    private val preconfiguredAlerts = listOf(
        PriceAlert(
            asset = "DELL",
            targetPrice = 300.0,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            exchange = "TradingView"
        ),
        PriceAlert(
            asset = "ARKK",
            targetPrice = 65.0,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            exchange = "TradingView"
        ),
        PriceAlert(
            asset = "GOOGL",
            targetPrice = 265.0,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            exchange = "TradingView"
        ),
        PriceAlert(
            asset = "VOO",
            targetPrice = 635.0,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            exchange = "TradingView"
        ),
        PriceAlert(
            asset = "INTR",
            targetPrice = 3.58,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            exchange = "TradingView"
        ),
        PriceAlert(
            asset = "META",
            targetPrice = 623.0,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            exchange = "TradingView"
        ),
        PriceAlert(
            asset = "AAPL",
            targetPrice = 325.0,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            exchange = "TradingView"
        ),
        PriceAlert(
            asset = "DIS",
            targetPrice = 115.0,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            exchange = "TradingView"
        ),
        PriceAlert(
            asset = "PLTM",
            targetPrice = 11.70,
            condition = AlertCondition.GREATER_OR_EQUAL,
            status = AlertStatus.WAITING,
            exchange = "TradingView"
        )
    )

    private fun mergePreconfiguredAlerts(existing: List<PriceAlert>): List<PriceAlert> {
        val missing = preconfiguredAlerts.filter { seed ->
            existing.none { current ->
                current.asset.equals(seed.asset, ignoreCase = true) &&
                    kotlin.math.abs(current.targetPrice - seed.targetPrice) < 1e-6
            }
        }
        return if (missing.isEmpty()) existing else existing + missing
    }

    private val _alerts = MutableStateFlow<List<PriceAlert>>(
        run {
            val baseAlerts = LocalPersistence.loadAlerts() ?: initialAlerts
            if (!LocalPersistence.hasSeededV12Alerts()) {
                mergePreconfiguredAlerts(baseAlerts)
            } else {
                baseAlerts
            }
        }
    )
    private val _syncStatus = MutableStateFlow(BackendSyncStatus.SYNCING)

    init {
        if (LocalPersistence.isInitialized()) {
            LocalPersistence.saveAlerts(_alerts.value)
            if (!LocalPersistence.hasSeededV12Alerts()) {
                LocalPersistence.markV12AlertsSeeded()
            }
        }
        syncWithBackend()
        scope.launch { _alerts.collect { LocalPersistence.saveAlerts(it) } }
    }

    override fun observeAlerts(): Flow<List<PriceAlert>> = _alerts.asStateFlow()

    fun observeSyncStatus(): Flow<BackendSyncStatus> = _syncStatus.asStateFlow()

    fun syncWithBackend() {
        scope.launch {
            _syncStatus.value = BackendSyncStatus.SYNCING
            try {
                val response = apiService.getAlerts(userId = userId)
                if (response.isSuccessful && response.body()?.success == true) {
                    val remoteList = response.body()?.data ?: emptyList()
                    val domainList = remoteList.map { it.toDomain() }
                    _alerts.value = domainList.ifEmpty { _alerts.value }
                    _syncStatus.value = BackendSyncStatus.SYNCED
                    Log.d(tag, "Successfully synchronized ${domainList.size} alerts from backend")
                } else {
                    _syncStatus.value = BackendSyncStatus.OFFLINE_LOCAL
                    Log.w(tag, "Backend responded with error: ${response.code()} ${response.message()}")
                }
            } catch (e: Exception) {
                _syncStatus.value = BackendSyncStatus.OFFLINE_LOCAL
                Log.i(tag, "Backend unavailable, using local persistent alerts: ${e.message}")
            }
        }
    }

    override suspend fun getAlert(id: String): PriceAlert? {
        return _alerts.value.find { it.id == id }
    }

    override suspend fun addAlert(alert: PriceAlert): String = withContext(ioDispatcher) {
        val newId = if (alert.id.isBlank()) UUID.randomUUID().toString() else alert.id
        val newAlert = alert.copy(id = newId)

        // Optimistically update local state
        _alerts.update { current -> listOf(newAlert) + current.filterNot { it.id == newId } }

        // Send to backend
        try {
            val req = CreateAlertRequest(
                assetId = newAlert.asset,
                targetPrice = newAlert.targetPrice,
                condition = if (newAlert.condition == AlertCondition.GREATER_OR_EQUAL) "GREATER_OR_EQUAL" else "LESS_OR_EQUAL",
                note = newAlert.note,
                userId = userId
            )
            val res = apiService.createAlert(req, userId = userId)
            if (res.isSuccessful && res.body()?.success == true && res.body()?.data != null) {
                val serverAlert = res.body()!!.data!!.toDomain()
                _alerts.update { current ->
                    current.map { if (it.id == newId) serverAlert else it }
                }
                _syncStatus.value = BackendSyncStatus.SYNCED
            }
        } catch (e: Exception) {
            _syncStatus.value = BackendSyncStatus.OFFLINE_LOCAL
            Log.w(tag, "Failed to create alert on backend: ${e.message}")
        }

        newId
    }

    override suspend fun updateAlert(alert: PriceAlert): Unit = withContext(ioDispatcher) {
        // Optimistic local update
        _alerts.update { current ->
            current.map { if (it.id == alert.id) alert else it }
        }

        try {
            val req = UpdateAlertRequest(
                targetPrice = alert.targetPrice,
                condition = if (alert.condition == AlertCondition.GREATER_OR_EQUAL) "GREATER_OR_EQUAL" else "LESS_OR_EQUAL",
                status = alert.status.name,
                note = alert.note
            )
            apiService.updateAlert(alert.id, req, userId = userId)
            _syncStatus.value = BackendSyncStatus.SYNCED
        } catch (e: Exception) {
            _syncStatus.value = BackendSyncStatus.OFFLINE_LOCAL
            Log.w(tag, "Failed to update alert on backend: ${e.message}")
        }
    }

    override suspend fun updateAlertTargetAndCondition(
        id: String,
        newTargetPrice: Double,
        newCondition: AlertCondition
    ): Unit = withContext(ioDispatcher) {
        val existing = _alerts.value.find { it.id == id } ?: return@withContext
        val updated = existing.copy(
            targetPrice = newTargetPrice,
            condition = newCondition,
            status = AlertStatus.WAITING,
            triggeredAt = null,
            triggeredPrice = null
        )

        _alerts.update { current ->
            current.map { if (it.id == id) updated else it }
        }

        try {
            val req = UpdateAlertRequest(
                targetPrice = newTargetPrice,
                condition = if (newCondition == AlertCondition.GREATER_OR_EQUAL) "GREATER_OR_EQUAL" else "LESS_OR_EQUAL",
                status = "WAITING",
                note = updated.note
            )
            apiService.updateAlert(id, req, userId = userId)
            _syncStatus.value = BackendSyncStatus.SYNCED
        } catch (e: Exception) {
            _syncStatus.value = BackendSyncStatus.OFFLINE_LOCAL
            Log.w(tag, "Failed to update target & condition on backend: ${e.message}")
        }
    }

    override suspend fun toggleAlertStatus(id: String): Unit = withContext(ioDispatcher) {
        val existing = _alerts.value.find { it.id == id } ?: return@withContext
        val nextStatus = when (existing.status) {
            AlertStatus.WAITING -> AlertStatus.DISABLED
            AlertStatus.DISABLED -> AlertStatus.WAITING
            AlertStatus.TRIGGERED -> AlertStatus.WAITING
        }
        val updated = existing.copy(
            status = nextStatus,
            triggeredAt = if (nextStatus == AlertStatus.WAITING) null else existing.triggeredAt,
            triggeredPrice = if (nextStatus == AlertStatus.WAITING) null else existing.triggeredPrice
        )

        _alerts.update { current ->
            current.map { if (it.id == id) updated else it }
        }

        try {
            val req = UpdateAlertRequest(status = nextStatus.name)
            apiService.updateAlert(id, req, userId = userId)
            _syncStatus.value = BackendSyncStatus.SYNCED
        } catch (e: Exception) {
            _syncStatus.value = BackendSyncStatus.OFFLINE_LOCAL
            Log.w(tag, "Failed to toggle status on backend: ${e.message}")
        }
    }

    override suspend fun deleteAlert(id: String): Unit = withContext(ioDispatcher) {
        _alerts.update { current ->
            current.filterNot { it.id == id }
        }

        try {
            apiService.deleteAlert(id, userId = userId)
            _syncStatus.value = BackendSyncStatus.SYNCED
        } catch (e: Exception) {
            _syncStatus.value = BackendSyncStatus.OFFLINE_LOCAL
            Log.w(tag, "Failed to delete alert on backend: ${e.message}")
        }
    }

    override suspend fun deleteAlertsForAsset(assetSymbol: String): Unit = withContext(ioDispatcher) {
        _alerts.update { current ->
            current.filterNot { it.asset.equals(assetSymbol, ignoreCase = true) }
        }

        try {
            apiService.deleteAlertsForAsset(assetSymbol, userId = userId)
            _syncStatus.value = BackendSyncStatus.SYNCED
        } catch (e: Exception) {
            _syncStatus.value = BackendSyncStatus.OFFLINE_LOCAL
            Log.w(tag, "Failed to delete alerts for asset on backend: ${e.message}")
        }
    }

    private fun matchesAsset(alertAsset: String, priceAsset: String): Boolean {
        if (alertAsset.equals(priceAsset, ignoreCase = true)) return true
        val cleanAlert = alertAsset.replace("/USD", "").replace("/", "").trim()
        val cleanPrice = priceAsset.replace("/USD", "").replace("/", "").trim()
        return cleanAlert.equals(cleanPrice, ignoreCase = true)
    }

    override suspend fun checkAndTriggerAlerts(assetSymbol: String, currentPrice: Double): List<PriceAlert> = withContext(ioDispatcher) {
        val triggered = mutableListOf<PriceAlert>()
        _alerts.update { current ->
            current.map { alert ->
                if (matchesAsset(alert.asset, assetSymbol) && alert.status == AlertStatus.WAITING) {
                    val shouldTrigger = when (alert.condition) {
                        AlertCondition.GREATER_OR_EQUAL -> currentPrice >= alert.targetPrice
                        AlertCondition.LESS_OR_EQUAL -> currentPrice <= alert.targetPrice
                    }
                    if (shouldTrigger) {
                        val triggeredAlert = alert.copy(
                            status = AlertStatus.TRIGGERED,
                            triggeredAt = System.currentTimeMillis(),
                            triggeredPrice = currentPrice
                        )
                        triggered.add(triggeredAlert)

                        // Sync trigger to backend
                        scope.launch {
                            try {
                                val req = UpdateAlertRequest(status = "TRIGGERED")
                                apiService.updateAlert(alert.id, req, userId = userId)
                            } catch (e: Exception) {
                                Log.w(tag, "Failed to sync local trigger to backend: ${e.message}")
                            }
                        }

                        triggeredAlert
                    } else alert
                } else alert
            }
        }
        triggered
    }

    override suspend fun resetDefaults(): Unit = withContext(ioDispatcher) {
        _alerts.value = initialAlerts
        try {
            val res = apiService.resetAlerts(userId = userId)
            if (res.isSuccessful && res.body()?.data != null) {
                _alerts.value = res.body()!!.data!!.map { it.toDomain() }
                _syncStatus.value = BackendSyncStatus.SYNCED
            }
        } catch (e: Exception) {
            _syncStatus.value = BackendSyncStatus.OFFLINE_LOCAL
            Log.w(tag, "Failed to reset defaults on backend: ${e.message}")
        }
    }

    override suspend fun restoreAlerts(alerts: List<PriceAlert>): Unit = withContext(ioDispatcher) {
        LocalPersistence.saveAlerts(alerts)
        _alerts.value = alerts
    }

    suspend fun registerDeviceFcmToken(token: String, deviceName: String = "Android Device"): Boolean = withContext(ioDispatcher) {
        try {
            val req = com.example.data.remote.dto.RegisterFcmTokenRequest(
                token = token,
                userId = userId,
                deviceName = deviceName
            )
            val res = apiService.registerFcmToken(req, userId = userId)
            if (res.isSuccessful) {
                Log.d(tag, "FCM token registered with backend successfully: ${token.take(15)}...")
                true
            } else {
                Log.w(tag, "Failed registering FCM token: HTTP ${res.code()}")
                false
            }
        } catch (e: Exception) {
            Log.w(tag, "Error registering FCM token with backend: ${e.message}")
            false
        }
    }

    suspend fun triggerBackendTestAlert(alertId: String, customPrice: Double? = null): PriceAlert? = withContext(ioDispatcher) {
        try {
            val req = com.example.data.remote.dto.TestTriggerAlertRequest(
                alertId = alertId,
                simulatedPrice = customPrice
            )
            val res = apiService.triggerTestAlert(req, userId = userId)
            if (res.isSuccessful && res.body()?.data != null) {
                val triggeredDomain = res.body()!!.data!!.toDomain()
                _alerts.update { current ->
                    current.map { if (it.id == triggeredDomain.id) triggeredDomain else it }
                }
                triggeredDomain
            } else {
                Log.w(tag, "Backend test trigger returned: ${res.code()} - ${res.message()}")
                null
            }
        } catch (e: Exception) {
            Log.w(tag, "Error invoking backend test trigger: ${e.message}")
            null
        }
    }
}
