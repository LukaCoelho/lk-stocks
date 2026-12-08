package com.example.model

enum class AlertCondition(val title: String, val description: String, val symbol: String) {
    GREATER_OR_EQUAL(
        title = "Price >= target",
        description = "Triggers when price rises to or above target",
        symbol = "≥"
    ),
    LESS_OR_EQUAL(
        title = "Price <= target",
        description = "Triggers when price drops to or below target",
        symbol = "≤"
    )
}
