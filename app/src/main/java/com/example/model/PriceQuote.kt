package com.example.model

data class PriceQuote(
    val asset: String = "BTC/USD",
    val exchange: String = "Binance",
    val currentPrice: Double = 117500.00,
    val change24hAmount: Double = 2750.00,
    val change24hPercent: Double = 2.40,
    val high24h: Double = 118900.00,
    val low24h: Double = 114200.00,
    val volume24h: String = "42,850 BTC",
    val lastUpdated: Long = System.currentTimeMillis()
)
