package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.remote.BackendClient
import com.example.data.remote.TradingViewSearchProvider
import com.example.model.AssetCategory
import com.example.model.CryptoAsset
import com.example.ui.theme.CryptoGold
import kotlinx.coroutines.delay

@Composable
fun AddMarketAssetDialog(
    existingAssets: List<CryptoAsset> = emptyList(),
    onDismiss: () -> Unit,
    onAddAsset: (symbol: String, name: String, category: AssetCategory) -> Unit,
    onAddAssetDirect: ((CryptoAsset) -> Unit)? = null
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf<AssetCategory?>(null) }
    var searchResults by remember { mutableStateOf<List<CryptoAsset>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isCustomEntryMode by remember { mutableStateOf(false) }
    var customSymbolInput by remember { mutableStateOf("") }
    var customNameInput by remember { mutableStateOf("") }
    var customCategory by remember { mutableStateOf(AssetCategory.STOCK) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Live search query with multi-source TradingView & Yahoo Search Provider
    LaunchedEffect(searchQuery, selectedCategoryFilter) {
        val query = searchQuery.trim()
        if (query.isEmpty()) {
            searchResults = CryptoAsset.POPULAR_CATALOGUE.filter { asset ->
                selectedCategoryFilter == null || asset.category == selectedCategoryFilter
            }
            isLoading = false
            return@LaunchedEffect
        }

        isLoading = true
        delay(200) // Responsive debounce

        try {
            searchResults = TradingViewSearchProvider.search(query, selectedCategoryFilter)
        } catch (e: Exception) {
            searchResults = CryptoAsset.POPULAR_CATALOGUE.filter { asset ->
                val matchesCat = selectedCategoryFilter == null || asset.category == selectedCategoryFilter
                val matchesText = asset.symbol.contains(query, ignoreCase = true) ||
                        asset.displayName.contains(query, ignoreCase = true)
                matchesCat && matchesText
            }
        } finally {
            isLoading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isCustomEntryMode) "Add Custom Asset" else "Add Asset to Watchlist",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (!isCustomEntryMode) {
                    // Search Bar
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search ticker or company (PETR4, AAPL...)") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = CryptoGold)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_asset_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CryptoGold,
                            focusedLeadingIconColor = CryptoGold
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Category Filter Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryFilter == null,
                            onClick = { selectedCategoryFilter = null },
                            label = { Text("All", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CryptoGold.copy(alpha = 0.2f),
                                selectedLabelColor = CryptoGold
                            )
                        )
                        listOf(AssetCategory.STOCK, AssetCategory.CRYPTO, AssetCategory.ETF, AssetCategory.COMMODITY).forEach { category ->
                            FilterChip(
                                selected = selectedCategoryFilter == category,
                                onClick = {
                                    selectedCategoryFilter = if (selectedCategoryFilter == category) null else category
                                },
                                label = { Text(category.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CryptoGold.copy(alpha = 0.2f),
                                    selectedLabelColor = CryptoGold
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Search Results List
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                    ) {
                        if (isLoading && searchResults.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(32.dp),
                                    color = CryptoGold,
                                    strokeWidth = 2.dp
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(searchResults, key = { it.symbol }) { asset ->
                                    val isAlreadyAdded = existingAssets.any {
                                        it.symbol.equals(asset.symbol, ignoreCase = true)
                                    }

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isAlreadyAdded) {
                                                if (onAddAssetDirect != null) {
                                                    onAddAssetDirect(asset)
                                                } else {
                                                    onAddAsset(asset.symbol, asset.displayName, asset.category)
                                                }
                                                onDismiss()
                                            }
                                            .testTag("catalog_item_${asset.symbol}"),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isAlreadyAdded)
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                            else
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isAlreadyAdded) MaterialTheme.colorScheme.outline.copy(alpha = 0.15f)
                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = asset.symbol,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = if (isAlreadyAdded) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                                        else MaterialTheme.colorScheme.onSurface
                                                    )

                                                    // Exchange Badge
                                                    val isB3 = asset.exchange.contains("B3", ignoreCase = true)
                                                    val isNasdaq = asset.exchange.contains("NASDAQ", ignoreCase = true)
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = if (isB3) Color(0xFF1B5E20).copy(alpha = 0.25f)
                                                        else if (isNasdaq) Color(0xFF0D47A1).copy(alpha = 0.25f)
                                                        else MaterialTheme.colorScheme.surfaceVariant,
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (isB3) Color(0xFF4CAF50).copy(alpha = 0.4f)
                                                            else if (isNasdaq) Color(0xFF42A5F5).copy(alpha = 0.4f)
                                                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                                        )
                                                    ) {
                                                        Text(
                                                            text = asset.exchange.replace("TradingView (", "").replace(")", ""),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (isB3) Color(0xFF81C784)
                                                            else if (isNasdaq) Color(0xFF90CAF9)
                                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }

                                                Text(
                                                    text = asset.displayName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }

                                            if (isAlreadyAdded) {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    modifier = Modifier.padding(start = 8.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Check,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "In Watchlist",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 10.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            } else {
                                                IconButton(
                                                    onClick = {
                                                        if (onAddAssetDirect != null) {
                                                            onAddAssetDirect(asset)
                                                        } else {
                                                            onAddAsset(asset.symbol, asset.displayName, asset.category)
                                                        }
                                                        onDismiss()
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Add,
                                                        contentDescription = "Add to watchlist",
                                                        tint = CryptoGold,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (searchResults.isEmpty()) {
                                    item {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 24.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = "No results found for \"$searchQuery\"",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = "You can add it directly using custom symbol below.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            isCustomEntryMode = true
                            if (searchQuery.isNotBlank() && searchResults.isEmpty()) {
                                customSymbolInput = searchQuery.uppercase()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("switch_to_custom_asset_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("+ Enter Custom Ticker / Symbol")
                    }
                } else {
                    // Custom Asset Entry Form
                    Text(
                        text = "Asset Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(AssetCategory.STOCK, AssetCategory.CRYPTO, AssetCategory.ETF, AssetCategory.COMMODITY).forEach { category ->
                            FilterChip(
                                selected = customCategory == category,
                                onClick = { customCategory = category },
                                label = { Text(category.label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CryptoGold.copy(alpha = 0.2f),
                                    selectedLabelColor = CryptoGold
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = customSymbolInput,
                        onValueChange = {
                            customSymbolInput = it.uppercase()
                            errorMessage = null
                        },
                        label = {
                            Text(
                                when (customCategory) {
                                    AssetCategory.STOCK -> "Stock Symbol (e.g. PETR4, AAPL, VALE3)"
                                    AssetCategory.CRYPTO -> "Crypto Symbol (e.g. BTC, ETH, SOL)"
                                    AssetCategory.ETF -> "ETF Ticker (e.g. SPY, QQQ, BOVA11)"
                                    AssetCategory.COMMODITY -> "Commodity (e.g. GOLD, OIL)"
                                    else -> "Symbol"
                                }
                            )
                        },
                        singleLine = true,
                        isError = errorMessage != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_custom_symbol_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CryptoGold,
                            focusedLabelColor = CryptoGold
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = customNameInput,
                        onValueChange = { customNameInput = it },
                        label = { Text("Display Name (optional)") },
                        placeholder = { Text("e.g. Petrobras, Apple, Bitcoin") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_custom_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CryptoGold,
                            focusedLabelColor = CryptoGold
                        )
                    )

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = errorMessage ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { isCustomEntryMode = false },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("← Back to Search & Presets")
                    }
                }
            }
        },
        confirmButton = {
            if (isCustomEntryMode) {
                Button(
                    onClick = {
                        val clean = customSymbolInput.trim()
                        if (clean.isEmpty()) {
                            errorMessage = "Please enter a symbol"
                        } else {
                            val newAsset = CryptoAsset.createCustomAsset(clean, customNameInput.trim().ifEmpty { clean }, customCategory)
                            if (onAddAssetDirect != null) {
                                onAddAssetDirect(newAsset)
                            } else {
                                onAddAsset(clean, customNameInput.trim(), customCategory)
                            }
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CryptoGold,
                        contentColor = Color.Black
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("confirm_add_custom_asset_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Asset", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("cancel_add_asset_btn")
            ) {
                Text("Close")
            }
        }
    )
}
