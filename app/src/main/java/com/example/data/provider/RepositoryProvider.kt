package com.example.data.provider

import com.example.data.AlertRepository
import com.example.data.BackendAlertRepository
import com.example.data.BinancePriceRepository
import com.example.data.PriceRepository

object RepositoryProvider {
    val alertRepository: AlertRepository by lazy {
        BackendAlertRepository()
    }

    val priceRepository: PriceRepository by lazy {
        BinancePriceRepository()
    }
}
