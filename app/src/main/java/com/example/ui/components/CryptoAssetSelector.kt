package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Token
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AssetCategory
import com.example.model.CryptoAsset
import com.example.ui.theme.CryptoGold
import com.example.ui.theme.TradingGreen

@Composable
fun CryptoAssetSelector(
    assets: List<CryptoAsset>,
    selectedAsset: CryptoAsset,
    selectedCategory: AssetCategory?,
    onSelectAsset: (CryptoAsset) -> Unit,
    onSelectCategory: (AssetCategory?) -> Unit,
    onOpenAddDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Category Filter & Add Button Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All", fontSize = 12.sp) },
                    modifier = Modifier.testTag("category_filter_all"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CryptoGold.copy(alpha = 0.2f),
                        selectedLabelColor = CryptoGold
                    )
                )

                AssetCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { onSelectCategory(if (selectedCategory == category) null else category) },
                        label = { Text(category.label, fontSize = 12.sp) },
                        modifier = Modifier.testTag("category_filter_${category.name.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CryptoGold.copy(alpha = 0.2f),
                            selectedLabelColor = CryptoGold
                        )
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenAddDialog,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, CryptoGold),
                modifier = Modifier.testTag("add_coin_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Coin / Stock",
                    tint = CryptoGold,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Add",
                    color = CryptoGold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Horizontal Market Cards Row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
            modifier = Modifier.fillMaxWidth().testTag("crypto_asset_selector")
        ) {
            val displayList = if (selectedCategory == null) assets else assets.filter { it.category == selectedCategory }

            items(displayList, key = { it.symbol }) { asset ->
                val isSelected = asset.symbol == selectedAsset.symbol
                AssetSelectorChip(
                    asset = asset,
                    isSelected = isSelected,
                    onClick = { onSelectAsset(asset) }
                )
            }
        }
    }
}

@Composable
private fun AssetSelectorChip(
    asset: CryptoAsset,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isSelected) {
        CryptoGold
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }

    val backgroundColor = if (isSelected) {
        CryptoGold.copy(alpha = 0.15f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag("asset_chip_${asset.symbol.replace('/', '_')}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        when (asset.category) {
                            AssetCategory.CRYPTO -> CryptoGold.copy(alpha = 0.2f)
                            AssetCategory.STOCK -> TradingGreen.copy(alpha = 0.2f)
                            AssetCategory.COMMODITY -> CryptoGold.copy(alpha = 0.3f)
                            AssetCategory.FOREX -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            AssetCategory.ETF -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    asset.symbol.startsWith("BTC") -> {
                        Icon(Icons.Default.CurrencyBitcoin, contentDescription = null, tint = CryptoGold, modifier = Modifier.size(18.dp))
                    }
                    asset.category == AssetCategory.STOCK -> {
                        Icon(Icons.Default.ShowChart, contentDescription = null, tint = TradingGreen, modifier = Modifier.size(18.dp))
                    }
                    asset.category == AssetCategory.COMMODITY -> {
                        Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = CryptoGold, modifier = Modifier.size(18.dp))
                    }
                    asset.category == AssetCategory.FOREX -> {
                        Icon(Icons.Default.CandlestickChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                    else -> {
                        Icon(Icons.Default.Token, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = asset.symbol,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (isSelected) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = CryptoGold,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = asset.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = TradingGreen.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "LIVE",
                            color = TradingGreen,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}
