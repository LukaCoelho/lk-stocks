package com.example.model

enum class MarketConnectionStatus(val label: String) {
    CONNECTED("CONNECTED"),
    CONNECTING("CONNECTING"),
    DISCONNECTED("DISCONNECTED"),
    ERROR("UNAVAILABLE")
}

sealed class MarketDataState {
    object Loading : MarketDataState()
    data class Success(val quote: PriceQuote) : MarketDataState()
    data class Unavailable(val message: String = "Market data unavailable") : MarketDataState()

    val currentQuoteOrNull: PriceQuote?
        get() = (this as? Success)?.quote
}
