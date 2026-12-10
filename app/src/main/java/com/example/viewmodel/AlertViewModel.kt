package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AlertRepository
import com.example.data.BackendAlertRepository
import com.example.data.BackendSyncStatus
import com.example.data.BinancePriceRepository
import com.example.data.LocalPersistence
import com.example.data.PriceRepository
import com.example.model.AlertCondition
import com.example.model.AlertStatus
import com.example.model.AssetCategory
import com.example.model.CryptoAsset
import com.example.model.MarketConnectionStatus
import com.example.model.MarketDataState
import com.example.model.PriceAlert
import com.example.model.PriceQuote
import com.example.util.Formatters
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow

import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val title: String, val testTag: String) {
    STOCKS("Stocks", "tab_stocks"),
    CRYPTO("Crypto", "tab_crypto"),
    ALERTS("Alerts", "tab_alerts")
}

sealed interface CurrentScreen {
    data object Dashboard : CurrentScreen
    data object CreateAlert : CurrentScreen
    data class AlertDetails(val alertId: String) : CurrentScreen
}

data class AlertUiState(
    val selectedTab: AppTab = AppTab.STOCKS,
    val selectedAsset: CryptoAsset = CryptoAsset.PETR4,
    val marketDataState: MarketDataState = MarketDataState.Loading,
    val connectionStatus: MarketConnectionStatus = MarketConnectionStatus.CONNECTING,
    val supportedAssets: List<CryptoAsset> = CryptoAsset.DEFAULT_ASSETS,
    val allQuotes: Map<String, PriceQuote> = emptyMap(),
    val alerts: List<PriceAlert> = emptyList(),
    val isDeleteMode: Boolean = false,
    val currentScreen: CurrentScreen = CurrentScreen.Dashboard,
    val selectedAlert: PriceAlert? = null,
    val editingAlert: PriceAlert? = null,
    val assetPendingDelete: CryptoAsset? = null,
    val userMessage: String? = null,
    val soundNotificationTrigger: Long? = null,
    val syncStatus: BackendSyncStatus = BackendSyncStatus.SYNCED,
    val priceHistory: Map<String, List<Double>> = emptyMap(),
    val isRefreshingPrices: Boolean = false,
    val lastPriceUpdateMillis: Long? = null
) {
    val quote: PriceQuote?
        get() = marketDataState.currentQuoteOrNull ?: allQuotes[selectedAsset.symbol]

    fun getQuoteForAsset(symbol: String): PriceQuote? {
        return allQuotes[symbol]
    }

    fun getPriceHistoryForAsset(symbol: String): List<Double> {
        return priceHistory[symbol].orEmpty()
    }

    val stockAssets: List<CryptoAsset>
        get() = supportedAssets.filter { it.category != AssetCategory.CRYPTO }

    val cryptoAssets: List<CryptoAsset>
        get() = supportedAssets.filter { it.category == AssetCategory.CRYPTO }

    val waitingAlerts: List<PriceAlert>
        get() = alerts.filter { it.status == AlertStatus.WAITING }

    val triggeredAlerts: List<PriceAlert>
        get() = alerts.filter { it.status == AlertStatus.TRIGGERED }

    val disabledAlerts: List<PriceAlert>
        get() = alerts.filter { it.status == AlertStatus.DISABLED }

    val primaryAlert: PriceAlert?
        get() = alerts.firstOrNull { it.asset == selectedAsset.symbol && it.status == AlertStatus.WAITING }
            ?: alerts.firstOrNull { it.asset == selectedAsset.symbol }
            ?: alerts.firstOrNull()

    fun getAlertsCountForAsset(symbol: String): Int {
        return alerts.count { it.asset.equals(symbol, ignoreCase = true) }
    }

    fun getWaitingAlertsCountForAsset(symbol: String): Int {
        return alerts.count { it.asset.equals(symbol, ignoreCase = true) && it.status == AlertStatus.WAITING }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AlertViewModel(
    private val priceRepository: PriceRepository = com.example.data.provider.RepositoryProvider.priceRepository,
    private val alertRepository: AlertRepository = com.example.data.provider.RepositoryProvider.alertRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppTab.STOCKS)
    private val _selectedAsset = MutableStateFlow(CryptoAsset.PETR4)
    // v1.6: true while a foreground price refresh is running (drives "Atualizando..." in the list)
    private val _isRefreshingPrices = MutableStateFlow(false)
    private val _isDeleteMode = MutableStateFlow(false)
    private val _currentScreen = MutableStateFlow<CurrentScreen>(CurrentScreen.Dashboard)
    private val _selectedAlertId = MutableStateFlow<String?>(null)
    private val _editingAlert = MutableStateFlow<PriceAlert?>(null)
    private val _assetPendingDelete = MutableStateFlow<CryptoAsset?>(null)
    private val _userMessage = MutableStateFlow<String?>(null)
    private val _soundNotificationTrigger = MutableStateFlow<Long?>(null)

    private val _syncStatusFlow: Flow<BackendSyncStatus> =
        (alertRepository as? BackendAlertRepository)?.observeSyncStatus()
            ?: kotlinx.coroutines.flow.flowOf(BackendSyncStatus.SYNCED)

    // Stream market data for current selected asset
    private val _marketDataFlow = _selectedAsset.flatMapLatest { asset ->
        priceRepository.observeMarketData(asset)
    }

    init {
        // Synchronize alerts on startup and start quote polling for all watchlist assets
        refreshAlerts()
        viewModelScope.launch {
            refreshPrices()
        }
        viewModelScope.launch {
            while (true) {
                delay(45_000)
                refreshPrices()
            }
        }

        // Collect live market data across all quotes and evaluate alerts
        viewModelScope.launch {
            priceRepository.observeAllQuotes().collect { quotesMap ->
                quotesMap.forEach { (assetSymbol, quote) ->
                    val newlyTriggered = alertRepository.checkAndTriggerAlerts(
                        assetSymbol = assetSymbol,
                        currentPrice = quote.currentPrice
                    )
                    if (newlyTriggered.isNotEmpty()) {
                        _soundNotificationTrigger.value = System.currentTimeMillis()
                        val targetStr = Formatters.formatCurrency(newlyTriggered.first().targetPrice)
                        _userMessage.value = "🚨 Alert Triggered: ${newlyTriggered.first().asset} reached ${newlyTriggered.first().condition.symbol} $targetStr"
                    }
                }
            }
        }
    }

    val uiState: StateFlow<AlertUiState> = combine(
        _selectedTab,
        _selectedAsset,
        _marketDataFlow,
        priceRepository.observeConnectionStatus(),
        alertRepository.observeAlerts(),
        priceRepository.observeSupportedAssets(),
        priceRepository.observeAllQuotes(),
        _isDeleteMode,
        _currentScreen,
        _selectedAlertId,
        _editingAlert,
        _assetPendingDelete,
        _soundNotificationTrigger,
        _syncStatusFlow,
        priceRepository.observePriceHistory(),        _isRefreshingPrices
    ) { args: Array<Any?> ->
        val tab = args[0] as AppTab
        val asset = args[1] as CryptoAsset
        val marketData = args[2] as MarketDataState
        val connStatus = args[3] as MarketConnectionStatus
        @Suppress("UNCHECKED_CAST")
        val alerts = args[4] as List<PriceAlert>
        @Suppress("UNCHECKED_CAST")
        val assetsList = args[5] as List<CryptoAsset>
        @Suppress("UNCHECKED_CAST")
        val quotesMap = args[6] as Map<String, PriceQuote>
        val isDelMode = args[7] as Boolean
        val screen = args[8] as CurrentScreen
        val selectedId = args[9] as? String
        val editAlert = args[10] as? PriceAlert
        val pendingDel = args[11] as? CryptoAsset
        val soundTrigger = args[12] as? Long
        val syncStatus = (args[13] as? BackendSyncStatus) ?: BackendSyncStatus.SYNCED
        @Suppress("UNCHECKED_CAST")
        val historyMap = (args[14] as? Map<String, List<Double>>) ?: emptyMap()
        val isRefreshing = args[15] as Boolean

        val selected = if (selectedId != null) {
            alerts.find { it.id == selectedId }
        } else null

        // Make sure selectedAsset is valid in the assets list
        val currentSelected = if (assetsList.none { it.symbol == asset.symbol }) {
            assetsList.firstOrNull() ?: CryptoAsset.PETR4
        } else {
            asset
        }

        AlertUiState(
            selectedTab = tab,
            selectedAsset = currentSelected,
            marketDataState = marketData,
            connectionStatus = connStatus,
            supportedAssets = assetsList,
            allQuotes = quotesMap,
            alerts = alerts,
            isDeleteMode = isDelMode,
            currentScreen = screen,
            selectedAlert = selected,
            editingAlert = editAlert,
            assetPendingDelete = pendingDel,
            userMessage = _userMessage.value,
            soundNotificationTrigger = soundTrigger,
            syncStatus = syncStatus,
            priceHistory = historyMap,
            isRefreshingPrices = isRefreshing,
            lastPriceUpdateMillis = quotesMap.values.maxOfOrNull { it.lastUpdated }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AlertUiState()
    )

    fun refreshAlerts() {
        (alertRepository as? BackendAlertRepository)?.syncWithBackend()
    }

    fun refreshPrices() {
        if (_isRefreshingPrices.value) return
        viewModelScope.launch {
            _isRefreshingPrices.value = true
            try {
                priceRepository.refreshAllAssets(priceRepository.getSupportedAssets())
            } finally {
                _isRefreshingPrices.value = false
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
        _isDeleteMode.value = false // Exit delete mode when switching tabs

        val assetsList = priceRepository.getSupportedAssets()
        if (tab == AppTab.STOCKS) {
            val stocks = assetsList.filter { it.category != AssetCategory.CRYPTO }
            if (stocks.isNotEmpty() && _selectedAsset.value.category == AssetCategory.CRYPTO) {
                _selectedAsset.value = stocks.first()
            }
        } else if (tab == AppTab.CRYPTO) {
            val cryptos = assetsList.filter { it.category == AssetCategory.CRYPTO }
            if (cryptos.isNotEmpty() && _selectedAsset.value.category != AssetCategory.CRYPTO) {
                _selectedAsset.value = cryptos.first()
            }
        }
    }

    fun selectAsset(asset: CryptoAsset) {
        _selectedAsset.value = asset.sanitized()
    }

    fun toggleDeleteMode() {
        _isDeleteMode.value = !_isDeleteMode.value
    }

    fun setDeleteMode(enabled: Boolean) {
        _isDeleteMode.value = enabled
    }

    fun promptDeleteAsset(asset: CryptoAsset) {
        _assetPendingDelete.value = asset.sanitized()
    }

    fun dismissDeleteAssetPrompt() {
        _assetPendingDelete.value = null
    }

    fun confirmDeleteAsset(asset: CryptoAsset) {
        val cleanAsset = asset.sanitized()
        viewModelScope.launch {
            // Remove asset and delete its alerts
            priceRepository.removeAsset(asset.symbol)
            priceRepository.removeAsset(cleanAsset.symbol)
            alertRepository.deleteAlertsForAsset(asset.symbol)
            alertRepository.deleteAlertsForAsset(cleanAsset.symbol)
            _assetPendingDelete.value = null
            _isDeleteMode.value = false

            // Notify backend about asset removal
            try {
                com.example.data.remote.BackendClient.getService().deleteAsset(cleanAsset.symbol)
            } catch (e: Exception) {
                // Ignore background sync errors
            }

            // Update selected asset if we deleted the currently selected one
            val remaining = priceRepository.getSupportedAssets()
            if (remaining.isNotEmpty() && (_selectedAsset.value.symbol == asset.symbol || _selectedAsset.value.symbol == cleanAsset.symbol)) {
                _selectedAsset.value = remaining.first()
            }

            _userMessage.value = "Removed ${cleanAsset.symbol} and its associated alerts"
        }
    }

    fun addNewAsset(asset: CryptoAsset) {
        val cleanAsset = asset.sanitized()
        viewModelScope.launch {
            priceRepository.addCustomAsset(cleanAsset)
            _selectedAsset.value = cleanAsset
            if (cleanAsset.category == AssetCategory.CRYPTO) {
                _selectedTab.value = AppTab.CRYPTO
            } else {
                _selectedTab.value = AppTab.STOCKS
            }
            _userMessage.value = "Added ${cleanAsset.symbol} to watchlist"
            priceRepository.refreshAllAssets(priceRepository.getSupportedAssets())

            // Notify backend to track asset and start quote polling
            try {
                val dto = com.example.data.remote.dto.RemoteAssetDto(
                    id = cleanAsset.symbol.lowercase().replace("/", "_"),
                    symbol = cleanAsset.symbol,
                    name = cleanAsset.displayName,
                    assetType = cleanAsset.category.name,
                    exchange = cleanAsset.exchange,
                    marketDataSymbol = cleanAsset.marketDataSymbol
                )
                com.example.data.remote.BackendClient.getService().createAsset(dto)
            } catch (e: Exception) {
                // Ignore background sync errors
            }
        }
    }

    fun addNewAsset(symbol: String, name: String, category: AssetCategory) {
        val newAsset = CryptoAsset.createCustomAsset(symbol, name, category)
        addNewAsset(newAsset)
    }

    fun startEditingAlert(alert: PriceAlert) {
        if (alert.status == AlertStatus.WAITING) {
            _editingAlert.value = alert
        } else {
            _userMessage.value = "Only WAITING alerts can be edited. Create a new alert instead."
        }
    }

    fun dismissEditAlert() {
        _editingAlert.value = null
    }

    fun saveAlertEdit(alertId: String, newTargetPrice: Double, newCondition: AlertCondition) {
        viewModelScope.launch {
            alertRepository.updateAlertTargetAndCondition(alertId, newTargetPrice, newCondition)
            _editingAlert.value = null
            _userMessage.value = "Alert updated successfully"
        }
    }

    fun navigateTo(screen: CurrentScreen) {
        _currentScreen.value = screen
        if (screen is CurrentScreen.AlertDetails) {
            _selectedAlertId.value = screen.alertId
        }
    }

    fun navigateBack() {
        _currentScreen.value = CurrentScreen.Dashboard
        _selectedAlertId.value = null
    }

    fun createAlert(
        targetPrice: Double,
        condition: AlertCondition,
        asset: CryptoAsset = _selectedAsset.value,
        note: String = ""
    ) {
        viewModelScope.launch {
            val alert = PriceAlert(
                asset = asset.symbol,
                exchange = asset.exchange,
                targetPrice = targetPrice,
                condition = condition,
                status = AlertStatus.WAITING,
                note = note
            )
            alertRepository.addAlert(alert)
            _userMessage.value = "Alert created for ${asset.symbol} at $${String.format(java.util.Locale.US, "%,.2f", targetPrice)}"
            _selectedTab.value = AppTab.ALERTS
            navigateTo(CurrentScreen.Dashboard)
        }
    }

    fun toggleAlertStatus(alertId: String) {
        viewModelScope.launch {
            alertRepository.toggleAlertStatus(alertId)
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch {
            alertRepository.deleteAlert(alertId)
            if (_selectedAlertId.value == alertId) {
                navigateBack()
            }
            _userMessage.value = "Alert deleted"
        }
    }

    fun triggerTestAlertSound() {
        _soundNotificationTrigger.value = System.currentTimeMillis()
    }
    fun markAlertNotificationShown(alert: PriceAlert) {
        if (!alert.notificationShown) {
            viewModelScope.launch { alertRepository.updateAlert(alert.copy(notificationShown = true)) }
        }
    }

    fun handleNotificationIntent(alertId: String?, assetId: String?) {
        if (!alertId.isNullOrEmpty()) {
            _selectedAlertId.value = alertId
            _currentScreen.value = CurrentScreen.AlertDetails(alertId)
            _selectedTab.value = AppTab.ALERTS
            _userMessage.value = "Viewing triggered alert"
        } else if (!assetId.isNullOrEmpty()) {
            val asset = CryptoAsset.DEFAULT_ASSETS.firstOrNull { it.symbol.equals(assetId, ignoreCase = true) }
            if (asset != null) {
                selectAsset(asset)
            }
        }
    }

    fun triggerBackendTestAlert(alertId: String) {
        viewModelScope.launch {
            val repo = alertRepository as? BackendAlertRepository
            if (repo != null) {
                val triggered = repo.triggerBackendTestAlert(alertId)
                if (triggered != null) {
                    _userMessage.value = "Backend test alert triggered! FCM push notification dispatched."
                    _soundNotificationTrigger.value = System.currentTimeMillis()
                } else {
                    _userMessage.value = "Test alert was not triggered (may already be TRIGGERED or offline)."
                }
            } else {
                _userMessage.value = "Backend repository not active."
            }
        }
    }

    fun setUserMessage(message: String) {
        _userMessage.value = message
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }

    fun restoreBackup() {
        viewModelScope.launch {
            when (val result = LocalPersistence.readBackupFile()) {
                is LocalPersistence.RestoreBackupResult.Success -> {
                    val data = result.data
                    alertRepository.restoreAlerts(data.alerts)
                    priceRepository.restoreAssets(data.assets)
                    priceRepository.refreshAllAssets(priceRepository.getSupportedAssets())
                    _userMessage.value = "Backup restaurado: ${data.alerts.size} alertas e ${data.assets.size} ativos."
                }
                is LocalPersistence.RestoreBackupResult.NotFound -> {
                    _userMessage.value = "Nenhum backup encontrado."
                }
                is LocalPersistence.RestoreBackupResult.Error -> {
                    _userMessage.value = "Erro ao ler backup: ${result.message}"
                }
            }
        }
    }

    fun resetDefaults() {
        viewModelScope.launch {
            alertRepository.resetDefaults()
            _userMessage.value = "Alerts reset to defaults"
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AlertViewModel() as T
            }
        }
    }
}
