package com.example.model

enum class AssetCategory(val label: String) {
    CRYPTO("Crypto"),
    STOCK("Stocks"),
    COMMODITY("Commodities"),
    FOREX("Forex"),
    ETF("ETFs"),
    INDEX("Indices")
}

data class CryptoAsset(
    val symbol: String, // e.g. "BTC/USD", "AAPL", "PETR4", "NVDA", "GOLD/USD"
    val displayName: String, // e.g. "Bitcoin", "Apple Inc.", "Petrobras", "NVIDIA"
    val exchange: String = "TradingView",
    val supported: Boolean = true,
    val marketDataSymbol: String = "BTCUSDT",
    val subtitle: String = "BTC",
    val precision: Int = 2,
    val currencySymbol: String = "$",
    val category: AssetCategory = AssetCategory.CRYPTO
) {
    fun sanitized(): CryptoAsset {
        val cleanSym = cleanText(symbol)
        val cleanName = cleanText(displayName)
        val cleanSub = cleanText(subtitle)
        val cleanMarket = cleanText(marketDataSymbol)
        val cleanExch = cleanText(exchange)
        return if (cleanSym != symbol || cleanName != displayName || cleanSub != subtitle || cleanMarket != marketDataSymbol || cleanExch != exchange) {
            copy(
                symbol = cleanSym,
                displayName = cleanName.ifEmpty { cleanSym },
                subtitle = cleanSub.ifEmpty { cleanSym.split("/").first() },
                marketDataSymbol = cleanMarket.ifEmpty { cleanSym },
                exchange = cleanExch
            )
        } else this
    }

    companion object {
        private fun cleanText(input: String): String {
            if (input.isEmpty()) return ""
            return input.replace(Regex("<[^>]*>"), "")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .trim()
        }

        // Cryptocurrencies
        val BTC = CryptoAsset(
            symbol = "BTC/USD",
            displayName = "Bitcoin",
            exchange = "TradingView (Coinbase)",
            supported = true,
            marketDataSymbol = "BTCUSDT",
            subtitle = "BTC",
            precision = 2,
            currencySymbol = "$",
            category = AssetCategory.CRYPTO
        )
        val ETH = CryptoAsset(
            symbol = "ETH/USD",
            displayName = "Ethereum",
            exchange = "TradingView (Coinbase)",
            supported = true,
            marketDataSymbol = "ETHUSDT",
            subtitle = "ETH",
            precision = 2,
            currencySymbol = "$",
            category = AssetCategory.CRYPTO
        )
        val SOL = CryptoAsset(
            symbol = "SOL/USD",
            displayName = "Solana",
            exchange = "TradingView (Coinbase)",
            supported = true,
            marketDataSymbol = "SOLUSDT",
            subtitle = "SOL",
            precision = 2,
            currencySymbol = "$",
            category = AssetCategory.CRYPTO
        )
        val BNB = CryptoAsset(
            symbol = "BNB/USD",
            displayName = "BNB",
            exchange = "TradingView (Binance)",
            supported = true,
            marketDataSymbol = "BNBUSDT",
            subtitle = "BNB",
            precision = 2,
            currencySymbol = "$",
            category = AssetCategory.CRYPTO
        )
        val XRP = CryptoAsset(
            symbol = "XRP/USD",
            displayName = "XRP",
            exchange = "TradingView (Kraken)",
            supported = true,
            marketDataSymbol = "XRPUSDT",
            subtitle = "XRP",
            precision = 4,
            currencySymbol = "$",
            category = AssetCategory.CRYPTO
        )

        // Stocks & Equities (US & Global/Brazilian like PETR4)
        val AAPL = CryptoAsset(
            symbol = "AAPL",
            displayName = "Apple Inc.",
            exchange = "TradingView (NASDAQ)",
            supported = true,
            marketDataSymbol = "AAPL",
            subtitle = "AAPL",
            precision = 2,
            currencySymbol = "$",
            category = AssetCategory.STOCK
        )
        val NVDA = CryptoAsset(
            symbol = "NVDA",
            displayName = "NVIDIA Corp.",
            exchange = "TradingView (NASDAQ)",
            supported = true,
            marketDataSymbol = "NVDA",
            subtitle = "NVDA",
            precision = 2,
            currencySymbol = "$",
            category = AssetCategory.STOCK
        )
        val TSLA = CryptoAsset(
            symbol = "TSLA",
            displayName = "Tesla, Inc.",
            exchange = "TradingView (NASDAQ)",
            supported = true,
            marketDataSymbol = "TSLA",
            subtitle = "TSLA",
            precision = 2,
            currencySymbol = "$",
            category = AssetCategory.STOCK
        )
        val PETR4 = CryptoAsset(
            symbol = "PETR4",
            displayName = "Petrobras",
            exchange = "TradingView (B3)",
            supported = true,
            marketDataSymbol = "PETR4",
            subtitle = "PETR4",
            precision = 2,
            currencySymbol = "R$",
            category = AssetCategory.STOCK
        )
        val SPY = CryptoAsset(
            symbol = "SPY",
            displayName = "S&P 500 ETF",
            exchange = "TradingView (NYSE Arca)",
            supported = true,
            marketDataSymbol = "SPY",
            subtitle = "SPY",
            precision = 2,
            currencySymbol = "$",
            category = AssetCategory.ETF
        )
        val GOLD = CryptoAsset(
            symbol = "GOLD/USD",
            displayName = "Gold Spot",
            exchange = "TradingView (OANDA)",
            supported = true,
            marketDataSymbol = "XAUUSD",
            subtitle = "XAU",
            precision = 2,
            currencySymbol = "$",
            category = AssetCategory.COMMODITY
        )

        // Popular catalogue of assets available for quick addition & offline search fallback
        val POPULAR_CATALOGUE = listOf(
            // B3 Brazilian Equities
            CryptoAsset("PETR4", "Petróleo Brasileiro S.A. - Petrobras", "TradingView (B3)", true, "PETR4.SA", "PETR4", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("VALE3", "Vale S.A.", "TradingView (B3)", true, "VALE3.SA", "VALE3", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("ITUB4", "Itaú Unibanco Holding S.A.", "TradingView (B3)", true, "ITUB4.SA", "ITUB4", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("BBDC4", "Banco Bradesco S.A.", "TradingView (B3)", true, "BBDC4.SA", "BBDC4", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("B3SA3", "B3 S.A. - Brasil, Bolsa, Balcão", "TradingView (B3)", true, "B3SA3.SA", "B3SA3", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("BBAS3", "Banco do Brasil S.A.", "TradingView (B3)", true, "BBAS3.SA", "BBAS3", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("ABEV3", "Ambev S.A.", "TradingView (B3)", true, "ABEV3.SA", "ABEV3", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("WEGE3", "WEG S.A.", "TradingView (B3)", true, "WEGE3.SA", "WEGE3", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("RENT3", "Localiza Rent a Car S.A.", "TradingView (B3)", true, "RENT3.SA", "RENT3", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("MGLU3", "Magazine Luiza S.A.", "TradingView (B3)", true, "MGLU3.SA", "MGLU3", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("PRIO3", "PRIO S.A.", "TradingView (B3)", true, "PRIO3.SA", "PRIO3", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("EMBR3", "Embraer S.A.", "TradingView (B3)", true, "EMBR3.SA", "EMBR3", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("BOVA11", "iShares Ibovespa Fundo de Índice", "TradingView (B3)", true, "BOVA11.SA", "BOVA11", 2, "R$", AssetCategory.ETF),
            CryptoAsset("SMAL11", "iShares Small Cap Fundo de Índice", "TradingView (B3)", true, "SMAL11.SA", "SMAL11", 2, "R$", AssetCategory.ETF),
            CryptoAsset("IVVB11", "iShares S&P 500 Fundo de Índice", "TradingView (B3)", true, "IVVB11.SA", "IVVB11", 2, "R$", AssetCategory.ETF),

            // NASDAQ & US Equities
            CryptoAsset("AAPL", "Apple Inc.", "TradingView (NASDAQ)", true, "AAPL", "AAPL", 2, "$", AssetCategory.STOCK),
            CryptoAsset("MSFT", "Microsoft Corp.", "TradingView (NASDAQ)", true, "MSFT", "MSFT", 2, "$", AssetCategory.STOCK),
            CryptoAsset("NVDA", "NVIDIA Corp.", "TradingView (NASDAQ)", true, "NVDA", "NVDA", 2, "$", AssetCategory.STOCK),
            CryptoAsset("AMZN", "Amazon.com Inc.", "TradingView (NASDAQ)", true, "AMZN", "AMZN", 2, "$", AssetCategory.STOCK),
            CryptoAsset("GOOGL", "Alphabet Inc.", "TradingView (NASDAQ)", true, "GOOGL", "GOOGL", 2, "$", AssetCategory.STOCK),
            CryptoAsset("META", "Meta Platforms, Inc.", "TradingView (NASDAQ)", true, "META", "META", 2, "$", AssetCategory.STOCK),
            CryptoAsset("TSLA", "Tesla, Inc.", "TradingView (NASDAQ)", true, "TSLA", "TSLA", 2, "$", AssetCategory.STOCK),
            CryptoAsset("DELL", "Dell Technologies Inc.", "TradingView (NYSE)", true, "DELL", "DELL", 2, "$", AssetCategory.STOCK),
            CryptoAsset("PLTR", "Palantir Technologies Inc.", "TradingView (NYSE)", true, "PLTR", "PLTR", 2, "$", AssetCategory.STOCK),
            CryptoAsset("MSTR", "MicroStrategy Incorporated", "TradingView (NASDAQ)", true, "MSTR", "MSTR", 2, "$", AssetCategory.STOCK),
            CryptoAsset("COIN", "Coinbase Global, Inc.", "TradingView (NASDAQ)", true, "COIN", "COIN", 2, "$", AssetCategory.STOCK),
            CryptoAsset("NFLX", "Netflix, Inc.", "TradingView (NASDAQ)", true, "NFLX", "NFLX", 2, "$", AssetCategory.STOCK),
            CryptoAsset("AMD", "Advanced Micro Devices", "TradingView (NASDAQ)", true, "AMD", "AMD", 2, "$", AssetCategory.STOCK),
            CryptoAsset("INTC", "Intel Corporation", "TradingView (NASDAQ)", true, "INTC", "INTC", 2, "$", AssetCategory.STOCK),
            CryptoAsset("DIS", "The Walt Disney Company", "TradingView (NYSE)", true, "DIS", "DIS", 2, "$", AssetCategory.STOCK),
            CryptoAsset("UBER", "Uber Technologies, Inc.", "TradingView (NYSE)", true, "UBER", "UBER", 2, "$", AssetCategory.STOCK),
            CryptoAsset("INTR", "Inter & Co, Inc.", "TradingView (NASDAQ)", true, "INTR", "INTR", 2, "$", AssetCategory.STOCK),

            // ETFs
            CryptoAsset("SPY", "SPDR S&P 500 ETF Trust", "TradingView (NYSE Arca)", true, "SPY", "SPY", 2, "$", AssetCategory.ETF),
            CryptoAsset("QQQ", "Invesco QQQ Trust", "TradingView (NASDAQ)", true, "QQQ", "QQQ", 2, "$", AssetCategory.ETF),
            CryptoAsset("ARKK", "ARK Innovation ETF", "TradingView (NYSE Arca)", true, "ARKK", "ARKK", 2, "$", AssetCategory.ETF),
            CryptoAsset("VOO", "Vanguard S&P 500 ETF", "TradingView (NYSE Arca)", true, "VOO", "VOO", 2, "$", AssetCategory.ETF),
            CryptoAsset("IWM", "iShares Russell 2000 ETF", "TradingView (NYSE Arca)", true, "IWM", "IWM", 2, "$", AssetCategory.ETF),
            CryptoAsset("PLTM", "GraniteShares Platinum Trust", "TradingView (NYSE Arca)", true, "PLTM", "PLTM", 2, "$", AssetCategory.ETF),

            // Crypto Assets
            BTC, ETH, SOL, BNB, XRP,
            CryptoAsset("DOGE/USD", "Dogecoin", "TradingView (Coinbase)", true, "DOGEUSDT", "DOGE", 4, "$", AssetCategory.CRYPTO),
            CryptoAsset("ADA/USD", "Cardano", "TradingView (Coinbase)", true, "ADAUSDT", "ADA", 4, "$", AssetCategory.CRYPTO),
            CryptoAsset("AVAX/USD", "Avalanche", "TradingView (Coinbase)", true, "AVAXUSDT", "AVAX", 2, "$", AssetCategory.CRYPTO),
            CryptoAsset("LINK/USD", "Chainlink", "TradingView (Coinbase)", true, "LINKUSDT", "LINK", 2, "$", AssetCategory.CRYPTO),
            CryptoAsset("SUI/USD", "Sui Network", "TradingView (Coinbase)", true, "SUIUSDT", "SUI", 4, "$", AssetCategory.CRYPTO),
            CryptoAsset("NEAR/USD", "NEAR Protocol", "TradingView (Coinbase)", true, "NEARUSDT", "NEAR", 2, "$", AssetCategory.CRYPTO),

            // Commodities & Forex
            GOLD,
            CryptoAsset("SILVER/USD", "Silver Spot", "TradingView (COMEX)", true, "SI=F", "SILVER", 2, "$", AssetCategory.COMMODITY),
            CryptoAsset("CRUDE_OIL", "Crude Oil WTI", "TradingView (NYMEX)", true, "CL=F", "OIL", 2, "$", AssetCategory.COMMODITY),
            CryptoAsset("EUR/USD", "Euro / US Dollar", "TradingView (FX)", true, "EURUSD=X", "EUR", 4, "$", AssetCategory.FOREX),
            CryptoAsset("USD/BRL", "US Dollar / Brazilian Real", "TradingView (FX)", true, "USDBRL=X", "USDBRL", 4, "R$", AssetCategory.FOREX)
        )

        val DEFAULT_ASSETS = listOf(
            // Primary Stocks & Assets
            PETR4,
            CryptoAsset("VALE3", "Vale S.A.", "TradingView (B3)", true, "VALE3.SA", "VALE3", 2, "R$", AssetCategory.STOCK),
            CryptoAsset("ITUB4", "Itaú Unibanco", "TradingView (B3)", true, "ITUB4.SA", "ITUB4", 2, "R$", AssetCategory.STOCK),
            AAPL,
            NVDA,
            TSLA,
            SPY,
            GOLD,
            // Primary Crypto Assets
            BTC,
            ETH,
            SOL,
            XRP,
            BNB
        )

        fun createCustomAsset(
            symbol: String,
            displayName: String,
            category: AssetCategory = AssetCategory.STOCK
        ): CryptoAsset {
            val cleanSymbol = cleanText(symbol).uppercase()
            val cleanName = cleanText(displayName).ifEmpty { cleanSymbol }
            val isCrypto = category == AssetCategory.CRYPTO
            val finalSymbol = if (isCrypto && !cleanSymbol.contains("/")) "$cleanSymbol/USD" else cleanSymbol
            val subtitle = finalSymbol.split("/").first()
            val isB3 = cleanSymbol.endsWith("3") || cleanSymbol.endsWith("4") || cleanSymbol.endsWith("11") || cleanSymbol.endsWith("6") || cleanSymbol.contains(".SA")
            val currencySymbol = if (isB3) "R$" else "$"
            val marketSymbol = when {
                isCrypto -> finalSymbol.replace("/", "").replace("USD", "USDT")
                isB3 && !cleanSymbol.endsWith(".SA") -> "$cleanSymbol.SA"
                else -> cleanSymbol
            }
            val exchange = when {
                isCrypto -> "TradingView"
                isB3 -> "TradingView (B3)"
                category == AssetCategory.STOCK -> "TradingView (NASDAQ)"
                category == AssetCategory.ETF -> if (isB3) "TradingView (B3)" else "TradingView (NYSE)"
                category == AssetCategory.COMMODITY -> "TradingView (COMEX)"
                category == AssetCategory.FOREX -> "TradingView (FX)"
                else -> "TradingView"
            }

            return CryptoAsset(
                symbol = finalSymbol,
                displayName = cleanName,
                exchange = exchange,
                supported = true,
                marketDataSymbol = marketSymbol,
                subtitle = subtitle,
                precision = if (isCrypto && (finalSymbol.startsWith("DOGE") || finalSymbol.startsWith("SHIB") || finalSymbol.startsWith("XRP"))) 4 else if (category == AssetCategory.FOREX) 4 else 2,
                currencySymbol = currencySymbol,
                category = category
            )
        }

        fun findBySymbol(symbol: String, customList: List<CryptoAsset> = DEFAULT_ASSETS): CryptoAsset {
            val clean = cleanText(symbol)
            return customList.find { cleanText(it.symbol).equals(clean, ignoreCase = true) }
                ?: POPULAR_CATALOGUE.find { cleanText(it.symbol).equals(clean, ignoreCase = true) }
                ?: DEFAULT_ASSETS.find { cleanText(it.symbol).equals(clean, ignoreCase = true) }
                ?: createCustomAsset(clean, clean)
        }
    }
}
