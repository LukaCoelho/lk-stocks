package com.example.data.provider

import com.example.model.CryptoAsset
import com.example.model.MarketConnectionStatus
import com.example.model.MarketDataState
import kotlinx.coroutines.flow.Flow

/**
 * Pluggable abstraction for cryptocurrency market data providers
 * (e.g. BinanceMarketDataProvider, CoinbaseMarketDataProvider, etc.)
 */
interface MarketDataProvider {
    val name: String

    /**
     * Observes real-time streaming price data for the specified asset.
     */
    fun observeMarketData(asset: CryptoAsset): Flow<MarketDataState>

    /**
     * Observes the current connection status of the market data stream.
     */
    fun observeConnectionStatus(): Flow<MarketConnectionStatus>

    /**
     * Observes quotes across all active assets.
     */
    fun observeAllQuotes(): Flow<Map<String, com.example.model.PriceQuote>>

    /**
     * Refreshes all supported assets.
     */
    suspend fun refreshAllAssets(assets: List<CryptoAsset>)

    /**
     * Observes real observed price history per asset symbol.
     */
    fun observePriceHistory(): Flow<Map<String, List<Double>>> = kotlinx.coroutines.flow.flowOf(emptyMap())
}
