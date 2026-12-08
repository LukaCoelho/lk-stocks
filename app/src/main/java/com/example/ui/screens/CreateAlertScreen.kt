package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlertCondition
import com.example.model.AssetCategory
import com.example.model.CryptoAsset
import com.example.ui.components.AddMarketAssetDialog
import com.example.ui.components.CryptoAssetSelector
import com.example.ui.theme.CryptoGold
import com.example.ui.theme.TradingGreen
import com.example.ui.theme.TradingRed
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAlertScreen(
    assets: List<CryptoAsset>,
    initialAsset: CryptoAsset,
    currentPrice: Double?,
    onBack: () -> Unit,
    onAddNewAsset: (symbol: String, name: String, category: AssetCategory) -> Unit,
    onCreateAlert: (asset: CryptoAsset, targetPrice: Double, condition: AlertCondition) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedAsset by remember { mutableStateOf(initialAsset) }
    var selectedCategory by remember { mutableStateOf<AssetCategory?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    var targetInput by remember(selectedAsset) {
        val defaultTarget = when (selectedAsset.symbol) {
            "BTC/USD" -> if (currentPrice != null && currentPrice > 0) String.format(java.util.Locale.US, "%.2f", currentPrice * 1.02) else "120000.00"
            "ETH/USD" -> "3600.00"
            "SOL/USD" -> "220.00"
            "BNB/USD" -> "750.00"
            "XRP/USD" -> "2.85"
            "AAPL" -> "235.00"
            "NVDA" -> "135.00"
            "TSLA" -> "220.00"
            "SPY" -> "560.00"
            "GOLD/USD" -> "2650.00"
            else -> "100.00"
        }
        mutableStateOf(defaultTarget)
    }

    var selectedCondition by remember { mutableStateOf(AlertCondition.GREATER_OR_EQUAL) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val parsedTarget = targetInput.toDoubleOrNull()
    val distanceStr = if (parsedTarget != null && currentPrice != null) Formatters.formatDistance(currentPrice, parsedTarget) else "—"
    val distancePct = if (parsedTarget != null && currentPrice != null) Formatters.formatDistancePercent(currentPrice, parsedTarget) else "—"

    if (showAddDialog) {
        AddMarketAssetDialog(
            onDismiss = { showAddDialog = false },
            onAddAsset = { symbol, name, category ->
                onAddNewAsset(symbol, name, category)
                selectedAsset = CryptoAsset.createCustomAsset(symbol, name, category)
            },
            onAddAssetDirect = { asset ->
                onAddNewAsset(asset.symbol, asset.displayName, asset.category)
                selectedAsset = asset
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Create Alert", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Part 1: Market / Asset Selector
            Text("Select Market / Asset", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            CryptoAssetSelector(
                assets = assets,
                selectedAsset = selectedAsset,
                selectedCategory = selectedCategory,
                onSelectAsset = { newAsset ->
                    selectedAsset = newAsset
                    errorText = null
                },
                onSelectCategory = { selectedCategory = it },
                onOpenAddDialog = { showAddDialog = true }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Current Reference Price Banner
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Current Price (${selectedAsset.symbol}):", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (currentPrice != null) Formatters.formatCurrency(currentPrice) else "Streaming TradingView Data...",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (currentPrice != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Target Price Input Field
            Text("Target price", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = targetInput,
                onValueChange = {
                    targetInput = it
                    errorText = null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("target_price_input"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                prefix = { Text("$ ", fontWeight = FontWeight.Bold, color = CryptoGold) },
                isError = errorText != null,
                supportingText = {
                    if (errorText != null) {
                        Text(errorText!!, color = TradingRed)
                    } else if (parsedTarget != null && currentPrice != null) {
                        Text("Distance: $distanceStr ($distancePct)", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CryptoGold,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )

            // Quick Target Presets
            if (currentPrice != null) {
                Spacer(modifier = Modifier.height(8.dp))
                val presets = listOf(
                    currentPrice * 0.95,
                    currentPrice * 0.98,
                    currentPrice * 1.02,
                    currentPrice * 1.05
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(presets) { preset ->
                        Surface(
                            modifier = Modifier.clickable {
                                targetInput = String.format(java.util.Locale.US, "%.2f", preset)
                                selectedCondition = if (preset >= currentPrice) AlertCondition.GREATER_OR_EQUAL else AlertCondition.LESS_OR_EQUAL
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        ) {
                            Text(
                                Formatters.formatCurrency(preset),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Condition Selection
            Text("Condition", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(10.dp))

            ConditionOptionCard(
                condition = AlertCondition.GREATER_OR_EQUAL,
                isSelected = selectedCondition == AlertCondition.GREATER_OR_EQUAL,
                onClick = { selectedCondition = AlertCondition.GREATER_OR_EQUAL }
            )

            Spacer(modifier = Modifier.height(10.dp))

            ConditionOptionCard(
                condition = AlertCondition.LESS_OR_EQUAL,
                isSelected = selectedCondition == AlertCondition.LESS_OR_EQUAL,
                onClick = { selectedCondition = AlertCondition.LESS_OR_EQUAL }
            )

            Spacer(modifier = Modifier.height(28.dp))

            // CREATE ALERT Button
            Button(
                onClick = {
                    val price = targetInput.toDoubleOrNull()
                    if (price == null || price <= 0.0) {
                        errorText = "Please enter a valid target price"
                    } else {
                        onCreateAlert(selectedAsset, price, selectedCondition)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("create_alert_submit_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CryptoGold,
                    contentColor = Color.Black
                )
            ) {
                Text("CREATE ALERT", fontWeight = FontWeight.Bold, fontSize = 16.sp, letterSpacing = 0.5.sp)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ConditionOptionCard(
    condition: AlertCondition,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val isGreater = condition == AlertCondition.GREATER_OR_EQUAL
    val tint = if (isGreater) TradingGreen else TradingRed

    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("condition_${if (isGreater) "gte" else "lte"}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (isSelected) tint.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            if (isSelected) tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isGreater) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = condition.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = condition.description,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isSelected) {
                Icon(Icons.Default.Check, contentDescription = "Selected", tint = tint, modifier = Modifier.size(20.dp))
            }
        }
    }
}
