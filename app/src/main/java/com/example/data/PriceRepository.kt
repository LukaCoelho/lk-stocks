package com.example.data

import com.example.model.CryptoAsset
import com.example.model.MarketConnectionStatus
import com.example.model.MarketDataState
import kotlinx.coroutines.flow.Flow

/**
 * Interface for streaming and fetching market prices.
 */
interface PriceRepository {
    /**
     * Observes real-time price updates for the specified asset.
     */
    fun observeMarketData(asset: CryptoAsset = CryptoAsset.BTC): Flow<MarketDataState>

    /**
     * Observes live connection status.
     */
    fun observeConnectionStatus(): Flow<MarketConnectionStatus>

    /**
     * Returns list of user's active assets.
     */
    fun getSupportedAssets(): List<CryptoAsset>

    /**
     * Observes list of user assets.
     */
    fun observeSupportedAssets(): Flow<List<CryptoAsset>>

    /**
     * Observes latest price quotes for all assets simultaneously.
     */
    fun observeAllQuotes(): Flow<Map<String, com.example.model.PriceQuote>>

    /**
     * Triggers refresh for all supported assets.
     */
    suspend fun refreshAllAssets(assets: List<CryptoAsset>)

    /**
     * Adds an asset to the user's active watchlist.
     */
    fun addCustomAsset(asset: CryptoAsset)

    /**
     * Removes an asset from the user's active watchlist.
     */
    fun removeAsset(assetSymbol: String)

    /**
     * Restores the watchlist assets from backup.
     */
    fun restoreAssets(assets: List<CryptoAsset>)

    /**
     * Observes real observed price history per asset symbol.
     */
    fun observePriceHistory(): Flow<Map<String, List<Double>>> = kotlinx.coroutines.flow.flowOf(emptyMap())
}
