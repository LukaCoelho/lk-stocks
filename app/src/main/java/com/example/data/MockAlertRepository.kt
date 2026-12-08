package com.example.data

import com.example.model.AlertCondition
import com.example.model.AlertStatus
import com.example.model.PriceAlert
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * In-memory repository for alerts supporting multiple alerts per asset.
 */
class MockAlertRepository : AlertRepository {

    private val now = System.currentTimeMillis()

    private val initialAlerts = listOf(
        // Multiple alerts for BTC/USD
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
        // Alert for PETR4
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
        // Triggered Alert for BTC/USD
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
        // Triggered Alert for AAPL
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

    private val _alerts = MutableStateFlow<List<PriceAlert>>(initialAlerts)

    override fun observeAlerts(): Flow<List<PriceAlert>> = _alerts.asStateFlow()

    override suspend fun getAlert(id: String): PriceAlert? {
        return _alerts.value.find { it.id == id }
    }

    override suspend fun addAlert(alert: PriceAlert): String {
        val newAlert = if (alert.id.isBlank()) alert.copy(id = UUID.randomUUID().toString()) else alert
        _alerts.update { current ->
            listOf(newAlert) + current
        }
        return newAlert.id
    }

    override suspend fun updateAlert(alert: PriceAlert) {
        _alerts.update { current ->
            current.map { if (it.id == alert.id) alert else it }
        }
    }

    override suspend fun updateAlertTargetAndCondition(
        id: String,
        newTargetPrice: Double,
        newCondition: AlertCondition
    ) {
        _alerts.update { current ->
            current.map { alert ->
                if (alert.id == id) {
                    // Retain creation date and status as WAITING
                    alert.copy(
                        targetPrice = newTargetPrice,
                        condition = newCondition,
                        status = AlertStatus.WAITING,
                        triggeredAt = null,
                        triggeredPrice = null
                    )
                } else alert
            }
        }
    }

    override suspend fun toggleAlertStatus(id: String) {
        _alerts.update { current ->
            current.map { alert ->
                if (alert.id == id) {
                    val nextStatus = when (alert.status) {
                        AlertStatus.WAITING -> AlertStatus.DISABLED
                        AlertStatus.DISABLED -> AlertStatus.WAITING
                        AlertStatus.TRIGGERED -> AlertStatus.WAITING
                    }
                    alert.copy(
                        status = nextStatus,
                        triggeredAt = if (nextStatus == AlertStatus.WAITING) null else alert.triggeredAt,
                        triggeredPrice = if (nextStatus == AlertStatus.WAITING) null else alert.triggeredPrice
                    )
                } else alert
            }
        }
    }

    override suspend fun deleteAlert(id: String) {
        _alerts.update { current ->
            current.filterNot { it.id == id }
        }
    }

    override suspend fun deleteAlertsForAsset(assetSymbol: String) {
        _alerts.update { current ->
            current.filterNot { it.asset.equals(assetSymbol, ignoreCase = true) }
        }
    }

    private fun matchesAsset(alertAsset: String, priceAsset: String): Boolean {
        if (alertAsset.equals(priceAsset, ignoreCase = true)) return true
        val cleanAlert = alertAsset.replace("/USD", "").replace("/", "").trim()
        val cleanPrice = priceAsset.replace("/USD", "").replace("/", "").trim()
        return cleanAlert.equals(cleanPrice, ignoreCase = true)
    }

    override suspend fun checkAndTriggerAlerts(assetSymbol: String, currentPrice: Double): List<PriceAlert> {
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
                        triggeredAlert
                    } else alert
                } else alert
            }
        }
        return triggered
    }

    override suspend fun resetDefaults() {
        _alerts.value = initialAlerts
    }

    override suspend fun restoreAlerts(alerts: List<PriceAlert>) {
        _alerts.value = alerts
    }
}
