package com.example.data.remote.dto

import com.example.model.AlertCondition
import com.example.model.AlertStatus
import com.example.model.AssetCategory
import com.example.model.CryptoAsset
import com.example.model.PriceAlert
import com.example.model.PriceQuote
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ApiResponse<T>(
    @Json(name = "success") val success: Boolean,
    @Json(name = "data") val data: T? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "error") val error: String? = null
)

@JsonClass(generateAdapter = true)
data class CatalogInstrumentDto(
    @Json(name = "symbol") val symbol: String,
    @Json(name = "name") val name: String,
    @Json(name = "exchange") val exchange: String = "TradingView",
    @Json(name = "category") val category: String = "STOCK",
    @Json(name = "marketDataSymbol") val marketDataSymbol: String? = null,
    @Json(name = "currencySymbol") val currencySymbol: String = "$",
    @Json(name = "precision") val precision: Int = 2
) {
    fun toCryptoAsset(): CryptoAsset {
        val cat = when (category.uppercase()) {
            "CRYPTO" -> AssetCategory.CRYPTO
            "COMMODITY" -> AssetCategory.COMMODITY
            "INDEX" -> AssetCategory.INDEX
            "FOREX" -> AssetCategory.FOREX
            "ETF" -> AssetCategory.ETF
            else -> AssetCategory.STOCK
        }
        val currency = if (currencySymbol.isNotEmpty()) currencySymbol else if (exchange.equals("B3", ignoreCase = true) || symbol.endsWith("3") || symbol.endsWith("4") || symbol.endsWith("11")) "R$" else "$"
        return CryptoAsset(
            symbol = symbol,
            displayName = name,
            subtitle = symbol.replace("/USD", "").replace("/", ""),
            category = cat,
            exchange = exchange,
            marketDataSymbol = marketDataSymbol ?: symbol,
            currencySymbol = currency
        )
    }
}

@JsonClass(generateAdapter = true)
data class RemoteAssetDto(
    @Json(name = "id") val id: String,
    @Json(name = "symbol") val symbol: String,
    @Json(name = "name") val name: String,
    @Json(name = "asset_type") val assetType: String,
    @Json(name = "exchange") val exchange: String,
    @Json(name = "market_data_symbol") val marketDataSymbol: String,
    @Json(name = "user_id") val userId: String = "default_user",
    @Json(name = "created_at") val createdAt: Long = 0L
) {
    fun toDomain(): CryptoAsset {
        val category = when (assetType.uppercase()) {
            "CRYPTO" -> AssetCategory.CRYPTO
            "COMMODITY" -> AssetCategory.COMMODITY
            "INDEX" -> AssetCategory.INDEX
            "FOREX" -> AssetCategory.FOREX
            "ETF" -> AssetCategory.ETF
            else -> AssetCategory.STOCK
        }
        val currency = if (symbol.contains(".SA") || listOf("PETR4", "VALE3", "ITUB4").contains(symbol)) "R$" else "$"
        return CryptoAsset(
            symbol = symbol,
            displayName = name,
            subtitle = symbol.replace("/USD", "").replace("/", ""),
            category = category,
            exchange = exchange,
            marketDataSymbol = marketDataSymbol,
            currencySymbol = currency
        )
    }
}

@JsonClass(generateAdapter = true)
data class RemoteAlertDto(
    @Json(name = "id") val id: String,
    @Json(name = "asset_id") val assetId: String,
    @Json(name = "target_price") val targetPrice: Double,
    @Json(name = "condition") val condition: String,
    @Json(name = "status") val status: String,
    @Json(name = "created_at") val createdAt: Long,
    @Json(name = "updated_at") val updatedAt: Long,
    @Json(name = "triggered_at") val triggeredAt: Long? = null,
    @Json(name = "triggered_price") val triggeredPrice: Double? = null,
    @Json(name = "note") val note: String = "",
    @Json(name = "user_id") val userId: String = "default_user"
) {
    fun toDomain(): PriceAlert {
        val alertCondition = when (condition.uppercase()) {
            "LESS_OR_EQUAL", "<=" -> AlertCondition.LESS_OR_EQUAL
            else -> AlertCondition.GREATER_OR_EQUAL
        }
        val alertStatus = when (status.uppercase()) {
            "TRIGGERED" -> AlertStatus.TRIGGERED
            "DISABLED" -> AlertStatus.DISABLED
            else -> AlertStatus.WAITING
        }
        return PriceAlert(
            id = id,
            asset = assetId,
            exchange = "TradingView",
            targetPrice = targetPrice,
            condition = alertCondition,
            status = alertStatus,
            createdAt = createdAt,
            triggeredAt = triggeredAt,
            triggeredPrice = triggeredPrice,
            note = note
        )
    }

    companion object {
        fun fromDomain(domain: PriceAlert, userId: String = "default_user"): RemoteAlertDto {
            return RemoteAlertDto(
                id = domain.id,
                assetId = domain.asset,
                targetPrice = domain.targetPrice,
                condition = if (domain.condition == AlertCondition.GREATER_OR_EQUAL) "GREATER_OR_EQUAL" else "LESS_OR_EQUAL",
                status = domain.status.name,
                createdAt = domain.createdAt,
                updatedAt = System.currentTimeMillis(),
                triggeredAt = domain.triggeredAt,
                triggeredPrice = domain.triggeredPrice,
                note = domain.note,
                userId = userId
            )
        }
    }
}

@JsonClass(generateAdapter = true)
data class CreateAlertRequest(
    @Json(name = "asset_id") val assetId: String,
    @Json(name = "target_price") val targetPrice: Double,
    @Json(name = "condition") val condition: String,
    @Json(name = "note") val note: String = "",
    @Json(name = "user_id") val userId: String = "default_user"
)

@JsonClass(generateAdapter = true)
data class UpdateAlertRequest(
    @Json(name = "target_price") val targetPrice: Double? = null,
    @Json(name = "condition") val condition: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "note") val note: String? = null
)

@JsonClass(generateAdapter = true)
data class RegisterFcmTokenRequest(
    @Json(name = "token") val token: String,
    @Json(name = "userId") val userId: String = "default_user",
    @Json(name = "deviceName") val deviceName: String? = null
)

@JsonClass(generateAdapter = true)
data class TestTriggerAlertRequest(
    @Json(name = "alertId") val alertId: String? = null,
    @Json(name = "assetId") val assetId: String? = null,
    @Json(name = "simulatedPrice") val simulatedPrice: Double? = null
)

@JsonClass(generateAdapter = true)
data class RemoteQuoteDto(
    @Json(name = "asset") val asset: String,
    @Json(name = "exchange") val exchange: String = "TradingView",
    @Json(name = "currentPrice") val currentPrice: Double,
    @Json(name = "change24hAmount") val change24hAmount: Double = 0.0,
    @Json(name = "change24hPercent") val change24hPercent: Double = 0.0,
    @Json(name = "high24h") val high24h: Double = 0.0,
    @Json(name = "low24h") val low24h: Double = 0.0,
    @Json(name = "volume24h") val volume24h: String = "Active",
    @Json(name = "lastUpdated") val lastUpdated: Long = 0L
) {
    fun toDomain(): PriceQuote {
        return PriceQuote(
            asset = asset,
            exchange = exchange,
            currentPrice = currentPrice,
            change24hAmount = change24hAmount,
            change24hPercent = change24hPercent,
            high24h = high24h,
            low24h = low24h,
            volume24h = volume24h,
            lastUpdated = if (lastUpdated > 0) lastUpdated else System.currentTimeMillis()
        )
    }
}
