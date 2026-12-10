package com.example

import android.Manifest
import android.content.Intent
import android.content.Context
import android.net.Uri
import android.provider.Settings
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AlertStatus
import com.example.service.LkFirebaseMessagingService
import com.example.ui.components.EditAlertDialog
import com.example.ui.screens.AlertDetailsScreen
import com.example.ui.screens.CreateAlertScreen
import com.example.ui.screens.MainAlertsScreen
import com.example.ui.theme.CryptoAlertTheme
import com.example.util.AlertNotificationHelper
import com.example.util.SoundNotifier
import com.example.viewmodel.AlertViewModel
import com.example.viewmodel.AppTab
import com.example.viewmodel.CurrentScreen

class MainActivity : ComponentActivity() {

    private val viewModel: AlertViewModel by viewModels { AlertViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle initial notification tap intent if app opened from push notification
        handleNotificationIntent(intent)

        setContent {
            CryptoAlertTheme {
                RequestNotificationPermissionIfNeeded()
                LKStocksApp(
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        val alertId = intent.getStringExtra(LkFirebaseMessagingService.EXTRA_ALERT_ID)
            ?: intent.getStringExtra("alertId")
            ?: intent.getStringExtra("alert_id")
        val assetId = intent.getStringExtra(LkFirebaseMessagingService.EXTRA_ASSET_ID)
            ?: intent.getStringExtra("assetId")
            ?: intent.getStringExtra("asset_id")

        if (!alertId.isNullOrEmpty() || !assetId.isNullOrEmpty()) {
            viewModel.handleNotificationIntent(alertId, assetId)
        }
    }

    @Composable
    private fun RequestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val context = LocalContext.current
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                if (!isGranted) {
                viewModel.setUserMessage("Permissão de notificações negada. Os alertas continuam aparecendo no app e com som, mas para receber o pop-up, ative as notificações em Configurações > Apps > LK Stocks > Notificações.")
            } else {
                    (application as? LkStocksApplication)?.initializeAndSyncFcmToken()
                }
            }

            LaunchedEffect(Unit) {
                val permission = Manifest.permission.POST_NOTIFICATIONS
                if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                    viewModel.setUserMessage("Ative as notificações para receber um pop-up quando um alerta de preço for acionado."); launcher.launch(permission)
                }
            }
        }
    }
}


// v1.5: abre as definicoes de notificacoes da app
private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    runCatching { context.startActivity(intent) }.onFailure { openBatterySettings(context) }
}


// v1.5: abre os detalhes da app (Bateria > Sem restricoes)
private fun openBatterySettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    intent.data = Uri.parse("package:" + context.packageName)
    context.startActivity(intent)
}

@Composable fun LKStocksApp(
    viewModel: AlertViewModel = androidx.lifecycle.viewmodel.compose.viewModel(factory = AlertViewModel.Factory),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val testOkMessage = "Notificação de teste enviada - verifica o pop-up."
    val testDeniedMessage = "As notificações estão desativadas. Ativa as notificações nas Definições da app."

    // Trigger noise notification whenever an alert is triggered
    LaunchedEffect(uiState.soundNotificationTrigger) {
        if (uiState.soundNotificationTrigger != null) {
            SoundNotifier.playAlertSound(context); AlertNotificationHelper.postTriggeredAlertNotification(context, { viewModel.uiState.value }, uiState.soundNotificationTrigger ?: 0L)
        }
    }
    // v1.5: notifica alertas ja TRIGGERED, uma vez por alerta
    val notifySweep = { AlertNotificationHelper.postUnnotifiedTriggeredAlerts(context, { uiState }, viewModel::markAlertNotificationShown) }
    LaunchedEffect(uiState.triggeredAlerts) { notifySweep() }
    LaunchedEffect(uiState.selectedTab) { if (uiState.selectedTab == AppTab.ALERTS) notifySweep() }

    BackHandler(enabled = uiState.currentScreen != CurrentScreen.Dashboard || uiState.isDeleteMode || uiState.selectedTab != AppTab.STOCKS) {
        if (uiState.isDeleteMode) {
            viewModel.setDeleteMode(false)
        } else if (uiState.currentScreen != CurrentScreen.Dashboard) {
            viewModel.navigateBack()
        } else if (uiState.selectedTab != AppTab.STOCKS) {
            viewModel.selectTab(AppTab.STOCKS)
        }
    }

    when (val screen = uiState.currentScreen) {
        CurrentScreen.Dashboard -> {
            MainAlertsScreen(
                uiState = uiState,
                onSelectTab = { tab -> viewModel.selectTab(tab) },
                onSelectAsset = { asset -> viewModel.selectAsset(asset) },
                onAddNewAsset = { symbol, name, category -> viewModel.addNewAsset(symbol, name, category) },
                onAddNewAssetDirect = { asset -> viewModel.addNewAsset(asset) },
                onToggleDeleteMode = { viewModel.toggleDeleteMode() },
                onPromptDeleteAsset = { asset -> viewModel.promptDeleteAsset(asset) },
                onConfirmDeleteAsset = { asset -> viewModel.confirmDeleteAsset(asset) },
                onDismissDeleteAssetPrompt = { viewModel.dismissDeleteAssetPrompt() },
                onStartEditingAlert = { alert -> viewModel.startEditingAlert(alert) },
                onSaveAlertEdit = { alertId, targetPrice, condition ->
                    viewModel.saveAlertEdit(alertId, targetPrice, condition)
                },
                onDismissEditAlert = { viewModel.dismissEditAlert() },
                onCreateAlertClick = { viewModel.navigateTo(CurrentScreen.CreateAlert) },
                onAlertClick = { id -> viewModel.navigateTo(CurrentScreen.AlertDetails(id)) },
                onClearUserMessage = { viewModel.clearUserMessage() },
                onRestoreBackupClick = { viewModel.restoreBackup() },
                onTestNotificationClick = { viewModel.setUserMessage(if (AlertNotificationHelper.postTestNotification(context)) testOkMessage else testDeniedMessage)},
                onOpenNotificationSettings = { openNotificationSettings(context) },
                onOpenBatterySettings = { openBatterySettings(context) },
                modifier = modifier.fillMaxSize()
            )
        }
        CurrentScreen.CreateAlert -> {
            CreateAlertScreen(
                assets = uiState.supportedAssets,
                initialAsset = uiState.selectedAsset,
                currentPrice = uiState.quote?.currentPrice,
                onBack = { viewModel.navigateBack() },
                onAddNewAsset = { symbol, name, category -> viewModel.addNewAsset(symbol, name, category) },
                onCreateAlert = { asset, targetPrice, condition ->
                    viewModel.createAlert(
                        targetPrice = targetPrice,
                        condition = condition,
                        asset = asset
                    )
                },
                modifier = modifier.fillMaxSize()
            )
        }
        is CurrentScreen.AlertDetails -> {
            val alert = uiState.selectedAlert
            val alertPrice = if (alert != null && alert.asset == uiState.selectedAsset.symbol) {
                uiState.quote?.currentPrice
            } else null

            AlertDetailsScreen(
                alert = alert,
                currentPrice = alertPrice,
                onBack = { viewModel.navigateBack() },
                onToggleStatus = { id -> viewModel.toggleAlertStatus(id) },
                onDeleteAlert = { id -> viewModel.deleteAlert(id) },
                onStartEditingAlert = { alertToEdit ->
                    if (alertToEdit.status == AlertStatus.WAITING) {
                        viewModel.startEditingAlert(alertToEdit)
                    }
                },
                onTriggerTestNotification = { alertId ->
                    viewModel.triggerBackendTestAlert(alertId)
                },
                modifier = modifier.fillMaxSize()
            )
        }
    }

    // Global Edit WAITING Alert Dialog (Accessible from MainAlertsScreen and AlertDetailsScreen)
    uiState.editingAlert?.let { alertToEdit ->
        val currentPrice = uiState.allQuotes[alertToEdit.asset]?.currentPrice
            ?: if (alertToEdit.asset == uiState.selectedAsset.symbol) uiState.quote?.currentPrice else null

        EditAlertDialog(
            alert = alertToEdit,
            currentPrice = currentPrice,
            onDismiss = { viewModel.dismissEditAlert() },
            onSaveAlert = { newTargetPrice, newCondition ->
                viewModel.saveAlertEdit(alertToEdit.id, newTargetPrice, newCondition)
            }
        )
    }
}
