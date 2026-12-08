package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    fun formatCurrency(amount: Double, currencySymbol: String = "$"): String {
        return if (currencySymbol == "R$") {
            String.format(Locale.US, "R$ %,.2f", amount)
        } else if (currencySymbol.isNotBlank() && currencySymbol != "$") {
            String.format(Locale.US, "%s %,.2f", currencySymbol, amount)
        } else {
            currencyFormat.format(amount)
        }
    }

    fun formatDistance(currentPrice: Double, targetPrice: Double, currencySymbol: String = "$"): String {
        val delta = targetPrice - currentPrice
        val sign = if (delta >= 0) "+" else "-"
        val formattedAmount = if (currencySymbol == "R$") {
            String.format(Locale.US, "R$ %,.2f", Math.abs(delta))
        } else {
            currencyFormat.format(Math.abs(delta))
        }
        return "$sign$formattedAmount"
    }

    fun formatDistancePercent(currentPrice: Double, targetPrice: Double): String {
        if (currentPrice == 0.0) return "0.00%"
        val percent = ((targetPrice - currentPrice) / currentPrice) * 100.0
        val sign = if (percent >= 0) "+" else ""
        return String.format(Locale.US, "%s%.2f%%", sign, percent)
    }

    fun formatPercent(percent: Double): String {
        val sign = if (percent >= 0) "+" else ""
        return String.format(Locale.US, "%s%.2f%%", sign, percent)
    }

    fun formatDateTime(timestamp: Long?): String {
        if (timestamp == null || timestamp <= 0) return "—"
        val sdf = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.US)
        return sdf.format(Date(timestamp))
    }
}
