package com.example.data.remote

import android.util.Log
import com.example.model.AssetCategory
import com.example.model.CryptoAsset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Universal TradingView & Multi-Market Asset Search Provider.
 * Allows searching any stock (US, Brazil B3, Global), Crypto, ETF, Commodity, or Forex.
 */
object TradingViewSearchProvider {
    private const val TAG = "TVSearch"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    /**
     * Search across all markets using TradingView, Yahoo Finance, Backend API, and offline catalog.
     */
    suspend fun search(query: String, categoryFilter: AssetCategory?): List<CryptoAsset> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            return CryptoAsset.POPULAR_CATALOGUE.filter { asset ->
                categoryFilter == null || asset.category == categoryFilter
            }
        }

        return withContext(Dispatchers.IO) {
            val results = mutableListOf<CryptoAsset>()
            val seenKeys = mutableSetOf<String>()

            fun addIfUnique(asset: CryptoAsset) {
                val key = asset.symbol.uppercase()
                if (!seenKeys.contains(key)) {
                    if (categoryFilter == null || asset.category == categoryFilter) {
                        seenKeys.add(key)
                        results.add(asset)
                    }
                }
            }

            // 1. Direct TradingView Symbol Search API
            try {
                val tvResults = searchTradingView(cleanQuery)
                for (item in tvResults) {
                    addIfUnique(item)
                }
            } catch (e: Exception) {
                Log.d(TAG, "TradingView search notice: ${e.message}")
            }

            // 2. Direct Yahoo Finance Symbol Search API
            try {
                val yahooResults = searchYahooFinance(cleanQuery)
                for (item in yahooResults) {
                    addIfUnique(item)
                }
            } catch (e: Exception) {
                Log.d(TAG, "Yahoo search notice: ${e.message}")
            }

            // 3. Backend Catalog API search
            try {
                val categoryParam = categoryFilter?.name
                val response = BackendClient.getService().searchAssets(cleanQuery, categoryParam)
                if (response.isSuccessful && response.body()?.success == true) {
                    val remoteList = response.body()?.data ?: emptyList()
                    for (remote in remoteList) {
                        addIfUnique(remote.toCryptoAsset())
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "Backend search notice: ${e.message}")
            }

            // 4. Match against built-in extensive catalogue
            val catalogMatches = CryptoAsset.POPULAR_CATALOGUE.filter { asset ->
                val matchesCat = categoryFilter == null || asset.category == categoryFilter
                val matchesText = asset.symbol.contains(cleanQuery, ignoreCase = true) ||
                        asset.displayName.contains(cleanQuery, ignoreCase = true) ||
                        asset.subtitle.contains(cleanQuery, ignoreCase = true)
                matchesCat && matchesText
            }
            for (match in catalogMatches) {
                addIfUnique(match)
            }

            // 5. If exact ticker isn't already present, create a direct instant match
            if (results.none { it.symbol.equals(cleanQuery, ignoreCase = true) }) {
                val category = categoryFilter ?: autoDetectCategory(cleanQuery)
                val directAsset = CryptoAsset.createCustomAsset(cleanQuery, cleanQuery.uppercase(), category)
                results.add(directAsset)
            }

            results
        }
    }

    private fun cleanHtml(input: String): String {
        if (input.isEmpty()) return ""
        return input.replace(Regex("<[^>]*>"), "")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }

    private fun searchTradingView(query: String): List<CryptoAsset> {
        val url = "https://symbol-search.tradingview.com/symbol_search/v3/?text=${java.net.URLEncoder.encode(query, "UTF-8")}&hl=1"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Origin", "https://www.tradingview.com")
            .build()

        val list = mutableListOf<CryptoAsset>()
        httpClient.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val body = response.body?.string() ?: return emptyList()
                val json = JSONObject(body)
                val symbols = json.optJSONArray("symbols") ?: return emptyList()

                for (i in 0 until symbols.length()) {
                    val item = symbols.getJSONObject(i)
                    val rawSymbol = cleanHtml(item.optString("symbol", "")).uppercase()
                    if (rawSymbol.isEmpty()) continue

                    val rawDesc = item.optString("description", rawSymbol)
                    val desc = cleanHtml(rawDesc).ifEmpty { rawSymbol }
                    val exch = cleanHtml(item.optString("exchange", "")).uppercase()
                    val type = cleanHtml(item.optString("type", "")).lowercase()

                    val category = mapTvTypeToCategory(type, rawSymbol, exch)
                    val isB3 = exch.contains("BMFBOVESPA") || exch.contains("B3") || exch.contains("SAO") ||
                            rawSymbol.endsWith("3") || rawSymbol.endsWith("4") || rawSymbol.endsWith("11")
                    val isCrypto = category == AssetCategory.CRYPTO

                    val formattedSymbol = when {
                        isCrypto && !rawSymbol.contains("/") -> "$rawSymbol/USD"
                        else -> rawSymbol
                    }

                    val currencySymbol = if (isB3) "R$" else "$"
                    val displayExchange = when {
                        isB3 -> "TradingView (B3)"
                        exch.isNotEmpty() -> "TradingView ($exch)"
                        else -> "TradingView"
                    }

                    val marketSymbol = when {
                        isCrypto -> formattedSymbol.replace("/", "").replace("USD", "USDT")
                        isB3 && !rawSymbol.endsWith(".SA") -> "$rawSymbol.SA"
                        else -> rawSymbol
                    }

                    list.add(
                        CryptoAsset(
                            symbol = formattedSymbol,
                            displayName = desc.ifEmpty { formattedSymbol },
                            exchange = displayExchange,
                            supported = true,
                            marketDataSymbol = marketSymbol,
                            subtitle = formattedSymbol.split("/").first(),
                            precision = if (isCrypto && (formattedSymbol.contains("DOGE") || formattedSymbol.contains("XRP") || formattedSymbol.contains("SHIB"))) 4 else 2,
                            currencySymbol = currencySymbol,
                            category = category
                        )
                    )
                }
            }
        }
        return list
    }

    private fun searchYahooFinance(query: String): List<CryptoAsset> {
        val url = "https://query2.finance.yahoo.com/v1/finance/search?q=${java.net.URLEncoder.encode(query, "UTF-8")}&quotesCount=15&newsCount=0"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()

        val list = mutableListOf<CryptoAsset>()
        httpClient.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                val body = response.body?.string() ?: return emptyList()
                val json = JSONObject(body)
                val quotes = json.optJSONArray("quotes") ?: return emptyList()

                for (i in 0 until quotes.length()) {
                    val item = quotes.getJSONObject(i)
                    val rawSymbol = cleanHtml(item.optString("symbol", "")).uppercase()
                    if (rawSymbol.isEmpty()) continue

                    val name = cleanHtml(item.optString("shortname", item.optString("longname", rawSymbol)))
                    val exch = cleanHtml(item.optString("exchange", "")).uppercase()
                    val quoteType = cleanHtml(item.optString("quoteType", "")).uppercase()

                    val category = mapYahooTypeToCategory(quoteType, rawSymbol)
                    val isB3 = rawSymbol.endsWith(".SA") || exch == "SAO" || exch == "B3"
                    val cleanSymbol = if (isB3 && rawSymbol.endsWith(".SA")) rawSymbol.removeSuffix(".SA") else rawSymbol
                    val isCrypto = category == AssetCategory.CRYPTO

                    val formattedSymbol = when {
                        isCrypto && rawSymbol.endsWith("-USD") -> rawSymbol.replace("-USD", "/USD")
                        isCrypto && !cleanSymbol.contains("/") -> "$cleanSymbol/USD"
                        else -> cleanSymbol
                    }

                    val currencySymbol = if (isB3) "R$" else "$"
                    val displayExchange = when {
                        isB3 -> "TradingView (B3)"
                        exch.isNotEmpty() -> "TradingView ($exch)"
                        else -> "TradingView"
                    }

                    list.add(
                        CryptoAsset(
                            symbol = formattedSymbol,
                            displayName = name.ifEmpty { formattedSymbol },
                            exchange = displayExchange,
                            supported = true,
                            marketDataSymbol = if (isB3 && !cleanSymbol.endsWith(".SA")) "$cleanSymbol.SA" else rawSymbol,
                            subtitle = formattedSymbol.split("/").first(),
                            precision = 2,
                            currencySymbol = currencySymbol,
                            category = category
                        )
                    )
                }
            }
        }
        return list
    }

    private fun mapTvTypeToCategory(type: String, symbol: String, exch: String): AssetCategory {
        return when {
            type.contains("crypto") || exch.contains("BINANCE") || exch.contains("COINBASE") || exch.contains("KRAKEN") -> AssetCategory.CRYPTO
            type.contains("etf") || type.contains("fund") -> AssetCategory.ETF
            type.contains("index") -> AssetCategory.INDEX
            type.contains("commodity") || type.contains("futures") -> AssetCategory.COMMODITY
            type.contains("forex") -> AssetCategory.FOREX
            else -> AssetCategory.STOCK
        }
    }

    private fun mapYahooTypeToCategory(quoteType: String, symbol: String): AssetCategory {
        return when {
            quoteType == "CRYPTOCURRENCY" || symbol.endsWith("-USD") -> AssetCategory.CRYPTO
            quoteType == "ETF" || quoteType == "MUTUALFUND" -> AssetCategory.ETF
            quoteType == "INDEX" -> AssetCategory.INDEX
            quoteType == "CURRENCY" -> AssetCategory.FOREX
            quoteType == "FUTURE" || symbol.endsWith("=F") -> AssetCategory.COMMODITY
            else -> AssetCategory.STOCK
        }
    }

    private fun autoDetectCategory(symbol: String): AssetCategory {
        val clean = symbol.uppercase().trim()
        return when {
            clean in listOf("BTC", "ETH", "SOL", "BNB", "XRP", "DOGE", "ADA", "AVAX", "LINK", "SUI", "NEAR", "PEPE", "SHIB") || clean.contains("/USD") || clean.contains("USDT") -> AssetCategory.CRYPTO
            clean in listOf("SPY", "QQQ", "VOO", "IVV", "VTI", "ARKK", "BOVA11", "SMAL11", "IVVB11", "HASH11") -> AssetCategory.ETF
            clean in listOf("GOLD", "SILVER", "OIL", "GC=F", "SI=F", "CL=F") || clean.startsWith("XAU") || clean.startsWith("XAG") -> AssetCategory.COMMODITY
            clean in listOf("EUR/USD", "GBP/USD", "USD/BRL", "USD/JPY") || clean.endsWith("=X") -> AssetCategory.FOREX
            else -> AssetCategory.STOCK
        }
    }
}
