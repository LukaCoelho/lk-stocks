package com.example.data

import com.example.model.CryptoAsset
import com.example.model.MarketConnectionStatus
import com.example.model.MarketDataState
import com.example.model.PriceQuote
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class MockPriceRepository(
    initialPrice: Double = 117500.00
) : PriceRepository {

    private val _assetsList = MutableStateFlow<List<CryptoAsset>>(CryptoAsset.DEFAULT_ASSETS)

    private val _marketState = MutableStateFlow<MarketDataState>(
        MarketDataState.Success(
            PriceQuote(
                asset = "BTC/USD",
                exchange = "TradingView",
                currentPrice = initialPrice,
                change24hAmount = 2450.00,
                change24hPercent = 2.12,
                high24h = 118200.00,
                low24h = 114800.00,
                volume24h = "32,450 BTC",
                lastUpdated = System.currentTimeMillis()
            )
        )
    )

    private val _connectionStatus = MutableStateFlow(MarketConnectionStatus.CONNECTED)

    private val _allQuotes = MutableStateFlow<Map<String, PriceQuote>>(
        mapOf(
            "BTC/USD" to PriceQuote(
                asset = "BTC/USD",
                exchange = "TradingView",
                currentPrice = initialPrice,
                change24hAmount = 2450.00,
                change24hPercent = 2.12,
                high24h = 118200.00,
                low24h = 114800.00,
                volume24h = "32,450 BTC",
                lastUpdated = System.currentTimeMillis()
            )
        )
    )

    override fun observeMarketData(asset: CryptoAsset): Flow<MarketDataState> {
        return _marketState.asStateFlow()
    }

    override fun observeConnectionStatus(): Flow<MarketConnectionStatus> {
        return _connectionStatus.asStateFlow()
    }

    override fun observeAllQuotes(): Flow<Map<String, PriceQuote>> {
        return _allQuotes.asStateFlow()
    }

    override suspend fun refreshAllAssets(assets: List<CryptoAsset>) {
        // No-op for mock
    }

    override fun getSupportedAssets(): List<CryptoAsset> {
        return _assetsList.value
    }

    override fun observeSupportedAssets(): Flow<List<CryptoAsset>> {
        return _assetsList.asStateFlow()
    }

    override fun addCustomAsset(asset: CryptoAsset) {
        _assetsList.update { current ->
            if (current.none { it.symbol.equals(asset.symbol, ignoreCase = true) }) {
                current + asset
            } else current
        }
    }

    override fun removeAsset(assetSymbol: String) {
        _assetsList.update { current ->
            current.filterNot { it.symbol.equals(assetSymbol, ignoreCase = true) }
        }
    }

    override fun restoreAssets(assets: List<CryptoAsset>) {
        _assetsList.value = assets
    }

    fun updateMockPrice(assetSymbol: String, newPrice: Double) {
        val quote = PriceQuote(
            asset = assetSymbol,
            exchange = "TradingView",
            currentPrice = newPrice,
            change24hAmount = 100.0,
            change24hPercent = 1.0,
            high24h = newPrice * 1.05,
            low24h = newPrice * 0.95,
            volume24h = "10,000",
            lastUpdated = System.currentTimeMillis()
        )
        _marketState.value = MarketDataState.Success(quote)
        _allQuotes.update { current ->
            current + (assetSymbol to quote)
        }
    }
}
