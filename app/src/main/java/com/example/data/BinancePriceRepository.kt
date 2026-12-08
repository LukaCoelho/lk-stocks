package com.example.data

import com.example.data.provider.MarketDataProvider
import com.example.data.provider.ResilientMarketDataProvider
import com.example.model.CryptoAsset
import com.example.model.MarketConnectionStatus
import com.example.model.MarketDataState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Repository for streaming live multi-market data (Crypto, Stocks, Commodities).
 * Manages user-configured custom assets and queries live feeds matching TradingView sources.
 */
class BinancePriceRepository(
    private val marketDataProvider: MarketDataProvider = ResilientMarketDataProvider()
) : PriceRepository {

    private val _assetsList = MutableStateFlow<List<CryptoAsset>>(LocalPersistence.loadAssets() ?: CryptoAsset.DEFAULT_ASSETS.map { it.sanitized() })

    init {
        if (!LocalPersistence.hasSeededV12Assets()) {
            val preconfiguredSymbols = listOf(
                "DELL", "ARKK", "GOOGL", "VOO", "INTR", "META", "AAPL", "DIS", "PLTM"
            )
            preconfiguredSymbols.forEach { symbol ->
                if (_assetsList.value.none { it.symbol.equals(symbol, ignoreCase = true) }) {
                    addCustomAsset(CryptoAsset.findBySymbol(symbol, _assetsList.value))
                }
            }
            if (LocalPersistence.isInitialized()) {
                LocalPersistence.saveAssets(_assetsList.value)
                LocalPersistence.markV12AssetsSeeded()
            }
        }
    }

    override fun observeMarketData(asset: CryptoAsset): Flow<MarketDataState> {
        return marketDataProvider.observeMarketData(asset.sanitized())
    }

    override fun observeConnectionStatus(): Flow<MarketConnectionStatus> {
        return marketDataProvider.observeConnectionStatus()
    }

    override fun getSupportedAssets(): List<CryptoAsset> {
        return _assetsList.value
    }

    override fun observeSupportedAssets(): Flow<List<CryptoAsset>> {
        return _assetsList.asStateFlow()
    }

    override fun observeAllQuotes(): Flow<Map<String, com.example.model.PriceQuote>> {
        return marketDataProvider.observeAllQuotes()
    }

    override suspend fun refreshAllAssets(assets: List<CryptoAsset>) {
        marketDataProvider.refreshAllAssets(assets.map { it.sanitized() })
    }

    override fun addCustomAsset(asset: CryptoAsset) {
        val cleanAsset = asset.sanitized()
        _assetsList.update { current ->
            val cleanedCurrent = current.map { it.sanitized() }
            if (cleanedCurrent.none { it.symbol.equals(cleanAsset.symbol, ignoreCase = true) }) {
                cleanedCurrent + cleanAsset
            } else {
                cleanedCurrent.map {
                    if (it.symbol.equals(cleanAsset.symbol, ignoreCase = true)) cleanAsset else it
                }
            }
        }
        LocalPersistence.saveAssets(_assetsList.value)
    }

    override fun removeAsset(assetSymbol: String) {
        val cleanSymbol = assetSymbol.replace(Regex("<[^>]*>"), "").trim()
        _assetsList.update { current ->
            current.filterNot {
                it.symbol.equals(assetSymbol, ignoreCase = true) ||
                        it.symbol.equals(cleanSymbol, ignoreCase = true)
            }
        }
        LocalPersistence.saveAssets(_assetsList.value)
    }

    override fun restoreAssets(assets: List<CryptoAsset>) {
        val sanitized = assets.map { it.sanitized() }
        _assetsList.value = sanitized
        LocalPersistence.saveAssets(sanitized)
    }

    override fun observePriceHistory(): Flow<Map<String, List<Double>>> {
        return marketDataProvider.observePriceHistory()
    }
}
