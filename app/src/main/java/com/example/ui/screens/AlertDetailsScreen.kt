package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Token
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AlertStatus
import com.example.model.PriceAlert
import com.example.ui.components.ConditionBadge
import com.example.ui.components.StatusBadge
import com.example.ui.theme.BinanceYellow
import com.example.ui.theme.CryptoGold
import com.example.ui.theme.TradingGreen
import com.example.ui.theme.TradingRed
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertDetailsScreen(
    alert: PriceAlert?,
    currentPrice: Double?,
    onBack: () -> Unit,
    onToggleStatus: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onStartEditingAlert: ((PriceAlert) -> Unit)? = null,
    onTriggerTestNotification: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Alert Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (alert != null) {
                        if (alert.status == AlertStatus.WAITING && onStartEditingAlert != null) {
                            IconButton(
                                onClick = { onStartEditingAlert(alert) },
                                modifier = Modifier.testTag("edit_alert_header_btn")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Alert", tint = CryptoGold)
                            }
                        }
                        IconButton(
                            onClick = { onDeleteAlert(alert.id) },
                            modifier = Modifier.testTag("delete_alert_btn")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Alert", tint = TradingRed)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        if (alert == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Alert not found", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val distanceStr = if (currentPrice != null) Formatters.formatDistance(currentPrice, alert.targetPrice) else "—"
            val distancePercentStr = if (currentPrice != null) Formatters.formatDistancePercent(currentPrice, alert.targetPrice) else "—"
            val isPositive = distanceStr.startsWith("+")

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                // Primary Target Status Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (alert.asset == "BTC/USD") CryptoGold.copy(alpha = 0.2f)
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (alert.asset == "BTC/USD") {
                                        Icon(Icons.Default.CurrencyBitcoin, contentDescription = null, tint = CryptoGold, modifier = Modifier.size(22.dp))
                                    } else {
                                        Icon(Icons.Default.Token, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(alert.asset, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text(alert.exchange, style = MaterialTheme.typography.labelSmall, color = BinanceYellow, fontWeight = FontWeight.Bold)
                                }
                            }
                            StatusBadge(status = alert.status)
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Target Price & Distance Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Target price", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(Formatters.formatCurrency(alert.targetPrice), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Distance to target", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    if (currentPrice != null) "$distanceStr ($distancePercentStr)" else "—",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPositive) TradingGreen else TradingRed
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Detail Specifications Breakdown
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Alert Specifications", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(14.dp))

                        DetailRow(label = "Asset", value = alert.asset)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        DetailRow(label = "Exchange", value = alert.exchange)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        DetailRow(
                            label = "Current price",
                            value = if (currentPrice != null) Formatters.formatCurrency(currentPrice) else "Market data unavailable"
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        DetailRow(label = "Target price", value = Formatters.formatCurrency(alert.targetPrice))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Condition", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                            ConditionBadge(condition = alert.condition)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        DetailRow(label = "Status", value = alert.status.label)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        DetailRow(label = "Created date", value = Formatters.formatDateTime(alert.createdAt))
                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        DetailRow(
                            label = "Triggered date",
                            value = if (alert.triggeredAt != null) Formatters.formatDateTime(alert.triggeredAt) else "Not triggered yet"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Actions Section
                Text("Actions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))

                // If alert is WAITING, show Edit Alert button
                if (alert.status == AlertStatus.WAITING && onStartEditingAlert != null) {
                    Button(
                        onClick = { onStartEditingAlert(alert) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("edit_waiting_alert_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CryptoGold,
                            contentColor = Color.Black
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Edit Alert Parameters (✏)", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Toggle Enable / Disable
                OutlinedButton(
                    onClick = { onToggleStatus(alert.id) },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("toggle_status_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = if (alert.status == AlertStatus.WAITING) Icons.Default.NotificationsOff else Icons.Default.Notifications,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when (alert.status) {
                            AlertStatus.WAITING -> "Disable Alert"
                            AlertStatus.DISABLED -> "Enable Alert (Set to WAITING)"
                            AlertStatus.TRIGGERED -> "Re-Arm Alert (Set to WAITING)"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }

                if (alert.status == AlertStatus.WAITING && onTriggerTestNotification != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { onTriggerTestNotification(alert.id) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_fcm_notification_btn"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Test Notification (Backend → FCM)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}
