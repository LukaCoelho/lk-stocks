package com.example.model

import java.util.UUID

/**
 * Price Alert entity that references an Asset by its symbol.
 * Multiple alerts can reference the same asset.
 */
data class PriceAlert(
    val id: String = UUID.randomUUID().toString(),
    val asset: String = "BTC/USD", // References Asset symbol
    val exchange: String = "TradingView",
    val targetPrice: Double,
    val condition: AlertCondition,
    val status: AlertStatus = AlertStatus.WAITING,
    val createdAt: Long = System.currentTimeMillis(),
    val triggeredAt: Long? = null,
    val triggeredPrice: Double? = null,
    val note: String = "",
    val notificationShown: Boolean = false
)
