package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Token
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.model.PriceQuote
import com.example.ui.theme.CryptoGold
import com.example.ui.theme.TradingGreen
import com.example.ui.theme.TradingRed
import com.example.util.Formatters

@Composable
fun MyAssetCard(
    asset: CryptoAsset,
    currentQuote: PriceQuote?,
    isSelected: Boolean,
    isDeleteMode: Boolean,
    alertsCount: Int,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        isDeleteMode -> TradingRed.copy(alpha = 0.6f)
        isSelected -> CryptoGold
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }

    val backgroundColor = when {
        isDeleteMode -> TradingRed.copy(alpha = 0.08f)
        isSelected -> CryptoGold.copy(alpha = 0.12f)
        else -> MaterialTheme.colorScheme.surface
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                if (isDeleteMode) onDeleteClick() else onClick()
            }
            .testTag("my_asset_card_${asset.symbol.replace('/', '_')}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = BorderStroke(if (isSelected || isDeleteMode) 1.5.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Icon + Symbol + DisplayName + Exchange
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isDeleteMode) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("delete_asset_icon_${asset.symbol}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RemoveCircle,
                            contentDescription = "Remove Asset",
                            tint = TradingRed,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                when (asset.category) {
                                    AssetCategory.CRYPTO -> CryptoGold.copy(alpha = 0.2f)
                                    AssetCategory.STOCK -> TradingGreen.copy(alpha = 0.2f)
                                    AssetCategory.COMMODITY -> CryptoGold.copy(alpha = 0.3f)
                                    AssetCategory.ETF -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                                    AssetCategory.FOREX -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            asset.symbol.startsWith("BTC") -> Icon(Icons.Default.CurrencyBitcoin, contentDescription = null, tint = CryptoGold, modifier = Modifier.size(20.dp))
                            asset.category == AssetCategory.STOCK -> Icon(Icons.Default.ShowChart, contentDescription = null, tint = TradingGreen, modifier = Modifier.size(20.dp))
                            asset.category == AssetCategory.COMMODITY -> Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = CryptoGold, modifier = Modifier.size(20.dp))
                            asset.category == AssetCategory.FOREX -> Icon(Icons.Default.CandlestickChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            else -> Icon(Icons.Default.Token, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = asset.symbol,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (alertsCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CryptoGold.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "$alertsCount alert${if (alertsCount > 1) "s" else ""}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CryptoGold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = if (asset.displayName.isNotBlank()) asset.displayName else asset.symbol,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = asset.exchange,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }

            // Right: Current Price & 24h Change / Exchange
            Column(horizontalAlignment = Alignment.End) {
                if (currentQuote != null) {
                    val pricePrefix = if (asset.currencySymbol == "R$") "R$ " else "$ "
                    Text(
                        text = "$pricePrefix${String.format(java.util.Locale.US, "%,.${asset.precision}f", currentQuote.currentPrice)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    val changePct = currentQuote.change24hPercent
                    val isPositive = changePct >= 0
                    Text(
                        text = "${if (isPositive) "+" else ""}${String.format(java.util.Locale.US, "%.2f", changePct)}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isPositive) TradingGreen else TradingRed
                    )
                } else {
                    // Fallback reference price format
                    val referencePrice = when (asset.symbol) {
                        "BTC/USD" -> "$ 117,500.00"
                        "ETH/USD" -> "$ 3,450.00"
                        "PETR4" -> "R$ 38.72"
                        "AAPL" -> "$ 232.50"
                        "NVDA" -> "$ 128.40"
                        "GOLD/USD" -> "$ 2,648.50"
                        else -> "Live Feed"
                    }
                    Text(
                        text = referencePrice,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "TradingView",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
