package com.example.data.provider

import android.util.Log
import com.example.model.CryptoAsset
import com.example.model.MarketConnectionStatus
import com.example.model.MarketDataState
import com.example.model.PriceQuote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class BinanceMarketDataProvider(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()
) : MarketDataProvider {

    override val name: String = "Binance"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null
    private var currentWebSocket: WebSocket? = null

    private val _connectionStatus = MutableStateFlow(MarketConnectionStatus.DISCONNECTED)
    override fun observeConnectionStatus(): Flow<MarketConnectionStatus> = _connectionStatus.asStateFlow()

    private val _marketDataState = MutableStateFlow<MarketDataState>(MarketDataState.Loading)

    private val _allQuotes = MutableStateFlow<Map<String, PriceQuote>>(emptyMap())
    override fun observeAllQuotes(): Flow<Map<String, PriceQuote>> = _allQuotes.asStateFlow()

    override suspend fun refreshAllAssets(assets: List<CryptoAsset>) {
        // No-op for legacy Binance provider
    }

    private var currentAsset: CryptoAsset? = null

    override fun observeMarketData(asset: CryptoAsset): Flow<MarketDataState> {
        if (currentAsset != asset) {
            currentAsset = asset
            startStreaming(asset)
        }
        return _marketDataState.asStateFlow()
    }

    private fun startStreaming(asset: CryptoAsset) {
        activeJob?.cancel()
        currentWebSocket?.close(1000, "Switching asset stream")
        currentWebSocket = null

        if (!asset.supported) {
            _connectionStatus.value = MarketConnectionStatus.DISCONNECTED
            _marketDataState.value = MarketDataState.Unavailable("Live Binance market data for ${asset.symbol} is currently unsupported in this step.")
            return
        }

        activeJob = scope.launch {
            _connectionStatus.value = MarketConnectionStatus.CONNECTING
            _marketDataState.value = MarketDataState.Loading

            // 1. Fetch immediate REST snapshot to avoid latency
            fetchRestSnapshot(asset)

            // 2. Establish persistent WebSocket stream with auto-reconnect
            connectWebSocketWithRetry(asset)
        }
    }

    private suspend fun fetchRestSnapshot(asset: CryptoAsset) {
        withContext(Dispatchers.IO) {
            try {
                val restUrl = "https://api.binance.com/api/v3/ticker/24hr?symbol=${asset.marketDataSymbol}"
                val request = Request.Builder().url(restUrl).build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string()
                        if (body != null) {
                            val json = JSONObject(body)
                            val quote = parseRestQuote(json, asset)
                            _marketDataState.value = MarketDataState.Success(quote)
                            _connectionStatus.value = MarketConnectionStatus.CONNECTED
                        }
                    } else {
                        Log.w(TAG, "Binance REST snapshot failed with code: ${response.code}")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to fetch Binance REST snapshot", e)
                // If there's no quote yet, mark as unavailable
                if (_marketDataState.value !is MarketDataState.Success) {
                    _marketDataState.value = MarketDataState.Unavailable("Market data unavailable")
                    _connectionStatus.value = MarketConnectionStatus.DISCONNECTED
                }
            }
        }
    }

    private suspend fun connectWebSocketWithRetry(asset: CryptoAsset) {
        var retryDelay = 2000L
        val maxDelay = 30000L

        while (scope.isActive && currentAsset == asset) {
            val wsUrl = "wss://stream.binance.com:9443/ws/${asset.marketDataSymbol.lowercase()}@ticker"
            val request = Request.Builder().url(wsUrl).build()

            val listener = object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    Log.i(TAG, "Binance WebSocket connected for ${asset.symbol}")
                    _connectionStatus.value = MarketConnectionStatus.CONNECTED
                    retryDelay = 2000L
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    try {
                        val json = JSONObject(text)
                        val quote = parseWebSocketQuote(json, asset)
                        _marketDataState.value = MarketDataState.Success(quote)
                        _connectionStatus.value = MarketConnectionStatus.CONNECTED
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parsing Binance WebSocket ticker JSON", e)
                    }
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                    _connectionStatus.value = MarketConnectionStatus.DISCONNECTED
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    Log.w(TAG, "Binance WebSocket connection error: ${t.message}")
                    _connectionStatus.value = MarketConnectionStatus.DISCONNECTED
                    if (_marketDataState.value !is MarketDataState.Success) {
                        _marketDataState.value = MarketDataState.Unavailable("Market data unavailable")
                    }
                }
            }

            currentWebSocket = client.newWebSocket(request, listener)

            // Keep coroutine alive while monitoring status
            delay(retryDelay)
            if (_connectionStatus.value != MarketConnectionStatus.CONNECTED) {
                retryDelay = (retryDelay * 2).coerceAtMost(maxDelay)
            } else {
                // If connected, check periodic heartbeat every 10 seconds
                while (scope.isActive && currentAsset == asset && _connectionStatus.value == MarketConnectionStatus.CONNECTED) {
                    delay(10000L)
                }
            }
        }
    }

    private fun parseRestQuote(json: JSONObject, asset: CryptoAsset): PriceQuote {
        val lastPrice = json.optDouble("lastPrice", 0.0)
        val priceChange = json.optDouble("priceChange", 0.0)
        val priceChangePercent = json.optDouble("priceChangePercent", 0.0)
        val highPrice = json.optDouble("highPrice", 0.0)
        val lowPrice = json.optDouble("lowPrice", 0.0)
        val volume = json.optDouble("volume", 0.0)

        return PriceQuote(
            asset = asset.symbol,
            exchange = "Binance",
            currentPrice = lastPrice,
            change24hAmount = priceChange,
            change24hPercent = priceChangePercent,
            high24h = highPrice,
            low24h = lowPrice,
            volume24h = String.format(java.util.Locale.US, "%,.2f %s", volume, asset.subtitle),
            lastUpdated = System.currentTimeMillis()
        )
    }

    private fun parseWebSocketQuote(json: JSONObject, asset: CryptoAsset): PriceQuote {
        // Binance @ticker format:
        // 'c': current/close price
        // 'p': price change
        // 'P': price change percent
        // 'h': high price
        // 'l': low price
        // 'v': volume
        val lastPrice = json.optString("c", "0.0").toDoubleOrNull() ?: 0.0
        val priceChange = json.optString("p", "0.0").toDoubleOrNull() ?: 0.0
        val priceChangePercent = json.optString("P", "0.0").toDoubleOrNull() ?: 0.0
        val highPrice = json.optString("h", "0.0").toDoubleOrNull() ?: 0.0
        val lowPrice = json.optString("l", "0.0").toDoubleOrNull() ?: 0.0
        val volume = json.optString("v", "0.0").toDoubleOrNull() ?: 0.0

        return PriceQuote(
            asset = asset.symbol,
            exchange = "Binance",
            currentPrice = lastPrice,
            change24hAmount = priceChange,
            change24hPercent = priceChangePercent,
            high24h = highPrice,
            low24h = lowPrice,
            volume24h = String.format(java.util.Locale.US, "%,.2f %s", volume, asset.subtitle),
            lastUpdated = System.currentTimeMillis()
        )
    }

    companion object {
        private const val TAG = "BinanceMarketData"
    }
}
