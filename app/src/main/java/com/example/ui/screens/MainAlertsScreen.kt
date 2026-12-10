package com.example.ui.screens
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import com.example.util.AlertNotificationHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlertCondition
import com.example.model.AssetCategory
import com.example.model.CryptoAsset
import com.example.model.PriceAlert
import com.example.ui.components.AddMarketAssetDialog
import com.example.ui.components.AssetDetailDialog
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.DeleteAssetConfirmDialog
import com.example.ui.components.EditAlertDialog
import com.example.ui.components.MarketHeroCard
import com.example.ui.components.MyAssetCard
import com.example.ui.components.TriggeredAlertItemCard
import com.example.ui.components.UpdateDialog
import com.example.ui.components.WaitingAlertItemCard
import com.example.ui.theme.CryptoGold
import com.example.ui.theme.TradingGreen
import com.example.ui.theme.TradingRed
import com.example.viewmodel.AlertUiState
import com.example.viewmodel.AppTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAlertsScreen(
    uiState: AlertUiState,
    onSelectTab: (AppTab) -> Unit,
    onSelectAsset: (CryptoAsset) -> Unit,
    onAddNewAsset: (symbol: String, name: String, category: AssetCategory) -> Unit,
    onAddNewAssetDirect: ((CryptoAsset) -> Unit)? = null,
    onToggleDeleteMode: () -> Unit,
    onPromptDeleteAsset: (CryptoAsset) -> Unit,
    onConfirmDeleteAsset: (CryptoAsset) -> Unit,
    onDismissDeleteAssetPrompt: () -> Unit,
    onStartEditingAlert: (PriceAlert) -> Unit,
    onSaveAlertEdit: (alertId: String, newTargetPrice: Double, newCondition: AlertCondition) -> Unit,
    onDismissEditAlert: () -> Unit,
    onCreateAlertClick: () -> Unit,
    onAlertClick: (String) -> Unit,
    onClearUserMessage: () -> Unit,
    onRestoreBackupClick: () -> Unit = {},
    onTestNotificationClick: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenBatterySettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddAssetDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var detailAssetSymbol by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var notificationPermissionGranted by remember { mutableStateOf(AlertNotificationHelper.hasNotificationPermission(context)) }
    var lastCheckMillis by remember { mutableStateOf(0L) }
    LaunchedEffect(uiState.selectedTab) {
        notificationPermissionGranted = AlertNotificationHelper.hasNotificationPermission(context)
        lastCheckMillis = context.getSharedPreferences("lk_stocks_background_check", Context.MODE_PRIVATE).getLong("last_check_millis", 0L)
    }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            onClearUserMessage()
        }
    }

    // Add Asset Dialog
    if (showAddAssetDialog) {
        AddMarketAssetDialog(
            existingAssets = uiState.supportedAssets,
            onDismiss = { showAddAssetDialog = false },
            onAddAsset = { symbol, name, category ->
                onAddNewAsset(symbol, name, category)
            },
            onAddAssetDirect = { asset ->
                if (onAddNewAssetDirect != null) {
                    onAddNewAssetDirect(asset)
                } else {
                    onAddNewAsset(asset.symbol, asset.displayName, asset.category)
                }
            }
        )
    }

    // Delete Asset Confirmation Dialog
    uiState.assetPendingDelete?.let { assetToDelete ->
        DeleteAssetConfirmDialog(
            asset = assetToDelete,
            waitingAlertsCount = uiState.getWaitingAlertsCountForAsset(assetToDelete.symbol),
            totalAlertsCount = uiState.getAlertsCountForAsset(assetToDelete.symbol),
            onDismiss = onDismissDeleteAssetPrompt,
            onConfirmRemove = {
                onConfirmDeleteAsset(assetToDelete)
            }
        )
    }

    // Update Dialog
    if (showUpdateDialog) {
        UpdateDialog(onDismiss = { showUpdateDialog = false })
    }

    // Asset Detail Dialog
    val detailAsset = detailAssetSymbol?.let { symbol ->
        uiState.supportedAssets.firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
    }
    if (detailAsset != null) {
        val detailQuote = uiState.allQuotes[detailAsset.symbol]
            ?: if (detailAsset.symbol == uiState.selectedAsset.symbol) uiState.quote else null
        val detailHistory = uiState.getPriceHistoryForAsset(detailAsset.symbol)
        val detailAlerts = uiState.alerts.filter {
            it.asset.equals(detailAsset.symbol, ignoreCase = true)
        }
        AssetDetailDialog(
            asset = detailAsset,
            currentQuote = detailQuote,
            priceHistory = detailHistory,
            assetAlerts = detailAlerts,
            onDismiss = { detailAssetSymbol = null },
            onConfirmRemoveAsset = { assetToRemove ->
                detailAssetSymbol = null
                onConfirmDeleteAsset(assetToRemove)
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = when (uiState.selectedTab) {
                                    AppTab.STOCKS -> Icons.Default.ShowChart
                                    AppTab.CRYPTO -> Icons.Default.CurrencyBitcoin
                                    AppTab.ALERTS -> Icons.Default.NotificationsActive
                                },
                                contentDescription = "LK Stocks",
                                tint = CryptoGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (uiState.selectedTab) {
                                    AppTab.STOCKS -> "LK Stocks"
                                    AppTab.CRYPTO -> "LK Stocks — Crypto"
                                    AppTab.ALERTS -> "LK Stocks — Alerts"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ConnectionStatusBadge(
                                status = uiState.connectionStatus,
                                modifier = Modifier.padding(end = 2.dp)
                            )
                            OutlinedButton(
                                onClick = onRestoreBackupClick,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(32.dp)
                                    .testTag("restore_backup_button")
                            ) {
                                Text(
                                    text = "Restaurar backup",
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { showUpdateDialog = true },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(32.dp)
                                    .testTag("update_app_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Atualizar",
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            LKStocksBottomNavigation(
                selectedTab = uiState.selectedTab,
                onSelectTab = onSelectTab,
                waitingAlertsCount = uiState.waitingAlerts.size
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateAlertClick,
                modifier = Modifier.testTag("create_alert_fab"),
                containerColor = CryptoGold,
                contentColor = Color.Black,
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = "Create Alert") },
                text = { Text("NEW ALERT", fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        when (uiState.selectedTab) {
            AppTab.STOCKS -> {
                StocksTabContent(
                    uiState = uiState,
                    paddingValues = innerPadding,
                    onSelectAsset = { asset ->
                        onSelectAsset(asset)
                        detailAssetSymbol = asset.symbol
                    },
                    onToggleDeleteMode = onToggleDeleteMode,
                    onOpenAddDialog = { showAddAssetDialog = true },
                    onPromptDeleteAsset = onPromptDeleteAsset
                )
            }
            AppTab.CRYPTO -> {
                CryptoTabContent(
                    uiState = uiState,
                    paddingValues = innerPadding,
                    onSelectAsset = { asset ->
                        onSelectAsset(asset)
                        detailAssetSymbol = asset.symbol
                    },
                    onToggleDeleteMode = onToggleDeleteMode,
                    onOpenAddDialog = { showAddAssetDialog = true },
                    onPromptDeleteAsset = onPromptDeleteAsset
                )
            }
            AppTab.ALERTS -> {
                AlertsTabContent(
                    uiState = uiState,
                    paddingValues = innerPadding,
                    onStartEditingAlert = onStartEditingAlert,
                    onAlertClick = onAlertClick,
                    onTestNotificationClick = onTestNotificationClick,
                    notificationPermissionGranted = notificationPermissionGranted,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onOpenBatterySettings = onOpenBatterySettings,
                    lastCheckMillis = lastCheckMillis
                )
            }
        }
    }
}

/**
 * Android Material 3 Bottom Navigation Bar
 */
@Composable
private fun LKStocksBottomNavigation(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    waitingAlertsCount: Int,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        modifier = modifier.testTag("bottom_nav_bar"),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp
    ) {
        NavigationBarItem(
            selected = selectedTab == AppTab.STOCKS,
            onClick = { onSelectTab(AppTab.STOCKS) },
            icon = { Icon(Icons.Default.ShowChart, contentDescription = "Stocks") },
            label = { Text("Stocks", fontWeight = if (selectedTab == AppTab.STOCKS) FontWeight.Bold else FontWeight.Normal) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = CryptoGold,
                selectedTextColor = CryptoGold,
                indicatorColor = CryptoGold.copy(alpha = 0.18f)
            ),
            modifier = Modifier.testTag("tab_stocks")
        )

        NavigationBarItem(
            selected = selectedTab == AppTab.CRYPTO,
            onClick = { onSelectTab(AppTab.CRYPTO) },
            icon = { Icon(Icons.Default.CurrencyBitcoin, contentDescription = "Crypto") },
            label = { Text("Crypto", fontWeight = if (selectedTab == AppTab.CRYPTO) FontWeight.Bold else FontWeight.Normal) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = CryptoGold,
                selectedTextColor = CryptoGold,
                indicatorColor = CryptoGold.copy(alpha = 0.18f)
            ),
            modifier = Modifier.testTag("tab_crypto")
        )

        NavigationBarItem(
            selected = selectedTab == AppTab.ALERTS,
            onClick = { onSelectTab(AppTab.ALERTS) },
            icon = {
                BadgedBox(
                    badge = {
                        if (waitingAlertsCount > 0) {
                            Badge(
                                containerColor = CryptoGold,
                                contentColor = Color.Black
                            ) {
                                Text("$waitingAlertsCount", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                ) {
                    Icon(
                        if (selectedTab == AppTab.ALERTS) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                        contentDescription = "Alerts"
                    )
                }
            },
            label = { Text("Alerts", fontWeight = if (selectedTab == AppTab.ALERTS) FontWeight.Bold else FontWeight.Normal) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = CryptoGold,
                selectedTextColor = CryptoGold,
                indicatorColor = CryptoGold.copy(alpha = 0.18f)
            ),
            modifier = Modifier.testTag("tab_alerts")
        )
    }
}

/**
 * STOCKS TAB: View only stock assets, current price, add (+), delete (-)
 */
@Composable
private fun StocksTabContent(
    uiState: AlertUiState,
    paddingValues: PaddingValues,
    onSelectAsset: (CryptoAsset) -> Unit,
    onToggleDeleteMode: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onPromptDeleteAsset: (CryptoAsset) -> Unit
) {
    val stockAssets = uiState.stockAssets
val priceStatusText = if (uiState.isRefreshingPrices) "Atualizando preços..." else uiState.lastPriceUpdateMillis?.let { millis -> "Preços atualizados às " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis)) } ?: "Preços indisponíveis" // v1.6: header status
    val selectedStock = if (uiState.selectedAsset.category != AssetCategory.CRYPTO) {
        uiState.selectedAsset
    } else {
        stockAssets.firstOrNull() ?: uiState.selectedAsset
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(paddingValues)
            .testTag("stocks_tab_view"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Market Overview Card for Selected Stock
        item {
            MarketHeroCard(
                asset = selectedStock,
                marketDataState = uiState.marketDataState,
                connectionStatus = uiState.connectionStatus,
                primaryAlert = uiState.primaryAlert
            )
        }

        // Section Header: STOCKS
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "STOCK ASSETS",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "${stockAssets.size} monitored stocks  •  " + priceStatusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Delete Asset "-" Button
                    OutlinedIconButton(
                        onClick = onToggleDeleteMode,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isDeleteMode) TradingRed else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        ),
                        colors = IconButtonDefaults.outlinedIconButtonColors(
                            containerColor = if (uiState.isDeleteMode) TradingRed.copy(alpha = 0.15f) else Color.Transparent
                        ),
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("delete_asset_mode_btn")
                    ) {
                        Icon(
                            imageVector = if (uiState.isDeleteMode) Icons.Default.Close else Icons.Default.Remove,
                            contentDescription = if (uiState.isDeleteMode) "Exit Delete Mode" else "Remove Stock",
                            tint = if (uiState.isDeleteMode) TradingRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Add Stock "+" Button
                    Button(
                        onClick = onOpenAddDialog,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CryptoGold,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("add_asset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Stock",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ADD",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (uiState.isDeleteMode) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = TradingRed.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, TradingRed.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Delete mode: Tap a stock to remove it",
                            style = MaterialTheme.typography.labelSmall,
                            color = TradingRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // List of Stock Assets
        if (stockAssets.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No stock assets in watchlist. Click ADD (+) to add stocks.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(
                items = stockAssets,
                key = { it.symbol }
            ) { asset ->
                val isSelected = asset.symbol == selectedStock.symbol
                val assetQuote = if (isSelected) uiState.quote else uiState.allQuotes[asset.symbol]
                val alertsCount = uiState.getAlertsCountForAsset(asset.symbol)

                MyAssetCard(
                    asset = asset,
                    currentQuote = assetQuote,
                    isSelected = isSelected,
                    isDeleteMode = uiState.isDeleteMode,
                    alertsCount = alertsCount,            isRefreshingPrices = uiState.isRefreshingPrices,
                    onClick = { onSelectAsset(asset) },
                    onDeleteClick = { onPromptDeleteAsset(asset) }
                )
            }
        }
    }
}

/**
 * CRYPTO TAB: View only crypto assets, current price, add (+), delete (-)
 */
@Composable
private fun CryptoTabContent(
    uiState: AlertUiState,
    paddingValues: PaddingValues,
    onSelectAsset: (CryptoAsset) -> Unit,
    onToggleDeleteMode: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onPromptDeleteAsset: (CryptoAsset) -> Unit
) {
    val cryptoAssets = uiState.cryptoAssets
val priceStatusText = if (uiState.isRefreshingPrices) "Atualizando preços..." else uiState.lastPriceUpdateMillis?.let { millis -> "Preços atualizados às " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis)) } ?: "Preços indisponíveis" // v1.6: header status
    val selectedCrypto = if (uiState.selectedAsset.category == AssetCategory.CRYPTO) {
        uiState.selectedAsset
    } else {
        cryptoAssets.firstOrNull() ?: uiState.selectedAsset
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(paddingValues)
            .testTag("crypto_tab_view"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Market Overview Card for Selected Crypto
        item {
            MarketHeroCard(
                asset = selectedCrypto,
                marketDataState = uiState.marketDataState,
                connectionStatus = uiState.connectionStatus,
                primaryAlert = uiState.primaryAlert
            )
        }

        // Section Header: CRYPTO
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CRYPTO ASSETS",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "${cryptoAssets.size} monitored crypto assets  •  " + priceStatusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Delete Asset "-" Button
                    OutlinedIconButton(
                        onClick = onToggleDeleteMode,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isDeleteMode) TradingRed else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                        ),
                        colors = IconButtonDefaults.outlinedIconButtonColors(
                            containerColor = if (uiState.isDeleteMode) TradingRed.copy(alpha = 0.15f) else Color.Transparent
                        ),
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("delete_asset_mode_btn")
                    ) {
                        Icon(
                            imageVector = if (uiState.isDeleteMode) Icons.Default.Close else Icons.Default.Remove,
                            contentDescription = if (uiState.isDeleteMode) "Exit Delete Mode" else "Remove Crypto",
                            tint = if (uiState.isDeleteMode) TradingRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Add Crypto "+" Button
                    Button(
                        onClick = onOpenAddDialog,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CryptoGold,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("add_asset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Crypto",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ADD",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (uiState.isDeleteMode) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = TradingRed.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, TradingRed.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Delete mode: Tap a crypto asset to remove it",
                            style = MaterialTheme.typography.labelSmall,
                            color = TradingRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // List of Crypto Assets
        if (cryptoAssets.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No crypto assets in watchlist. Click ADD (+) to add crypto.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(
                items = cryptoAssets,
                key = { it.symbol }
            ) { asset ->
                val isSelected = asset.symbol == selectedCrypto.symbol
                val assetQuote = if (isSelected) uiState.quote else uiState.allQuotes[asset.symbol]
                val alertsCount = uiState.getAlertsCountForAsset(asset.symbol)

                MyAssetCard(
                    asset = asset,
                    currentQuote = assetQuote,
                    isSelected = isSelected,
                    isDeleteMode = uiState.isDeleteMode,
                    alertsCount = alertsCount,            isRefreshingPrices = uiState.isRefreshingPrices,
                    onClick = { onSelectAsset(asset) },
                    onDeleteClick = { onPromptDeleteAsset(asset) }
                )
            }
        }
    }
}

/**
 * ALERTS TAB: Displays ALL alerts (Stocks + Crypto), grouped into WAITING and TRIGGERED.
 * Waiting alerts have ✏ (Edit) button. Triggered alerts are read-only.
 */
@Composable
private fun AlertsTabContent(
    uiState: AlertUiState,
    paddingValues: PaddingValues,
    onStartEditingAlert: (PriceAlert) -> Unit,
    onAlertClick: (String) -> Unit,
    onTestNotificationClick: () -> Unit = {},
    notificationPermissionGranted: Boolean = true,
    onOpenNotificationSettings: () -> Unit = {},
    onOpenBatterySettings: () -> Unit = {},
    lastCheckMillis: Long = 0L
) {
    val lastCheckText = if (lastCheckMillis == 0L) "Última verificação em segundo plano: ainda sem verificação" else "Última verificação em segundo plano: " + SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR")).format(Date(lastCheckMillis))
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(paddingValues)
            .testTag("alerts_tab_view"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Overview Banner
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Waiting stats card
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = CryptoGold.copy(alpha = 0.12f)),
                    border = BorderStroke(1.dp, CryptoGold.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("WAITING", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = CryptoGold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${uiState.waitingAlerts.size}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    }
                }

                // Triggered stats card
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = TradingGreen.copy(alpha = 0.12f)),
                    border = BorderStroke(1.dp, TradingGreen.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("TRIGGERED", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TradingGreen)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${uiState.triggeredAlerts.size}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        
        // v1.5: teste de notificacao e estado da verificacao em segundo plano
        item {
OutlinedButton(onClick = onTestNotificationClick, modifier = Modifier.testTag("test_notification_button")) {
    Text(text = "Testar notificação")
}
        }
        item {
            Text(text = lastCheckText, style = MaterialTheme.typography.labelMedium)
        }
        if (!notificationPermissionGranted) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = TradingRed.copy(alpha = 0.12f))) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(text = "As notificações estão desativadas. Ativa as notificações para receberes os alertas de preço.")
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = onOpenNotificationSettings) {
                            Text(text = "Abrir Configurações")
                        }
                    }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(text = "A verificação em segundo plano corre a cada 15 minutos. Com a otimização de bateria ligada, o Android e a Samsung pausam-na depois de muito tempo sem abrir a app. Define a bateria como Sem restrições e, na Samsung, mantém o LK Stocks fora das apps em suspensão.")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = onOpenBatterySettings) {
                        Text(text = "Abrir definições de bateria")
                    }
                }
            }
        }
        // SECTION 1: WAITING ALERTS
        // ==========================================
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "WAITING ALERTS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = "${uiState.waitingAlerts.size} active",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CryptoGold
                )
            }
        }

        if (uiState.waitingAlerts.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.NotificationsNone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "No waiting alerts active",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(
                items = uiState.waitingAlerts,
                key = { it.id }
            ) { alert ->
                val alertPrice = if (alert.asset == uiState.selectedAsset.symbol) {
                    uiState.quote?.currentPrice
                } else null

                WaitingAlertItemCard(
                    alert = alert,
                    currentPrice = alertPrice,
                    onCardClick = { onAlertClick(alert.id) },
                    onEditClick = { onStartEditingAlert(alert) }
                )
            }
        }

        // ==========================================
        // SECTION 2: TRIGGERED ALERTS
        // ==========================================
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TRIGGERED ALERTS",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = 0.5.sp
                )
                Text(
                    text = "${uiState.triggeredAlerts.size} triggered",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = TradingGreen
                )
            }
        }

        if (uiState.triggeredAlerts.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No triggered alerts yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = uiState.triggeredAlerts,
                key = { it.id }
            ) { alert ->
                TriggeredAlertItemCard(
                    alert = alert,
                    onCardClick = { onAlertClick(alert.id) }
                )
            }
        }
    }
}
