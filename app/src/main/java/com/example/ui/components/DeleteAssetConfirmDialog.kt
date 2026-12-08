package com.example.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import com.example.model.CryptoAsset
import com.example.ui.theme.TradingRed

@Composable
fun DeleteAssetConfirmDialog(
    asset: CryptoAsset,
    waitingAlertsCount: Int,
    totalAlertsCount: Int,
    onDismiss: () -> Unit,
    onConfirmRemove: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Remove this asset?",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            val alertWarning = when {
                waitingAlertsCount > 0 -> "\n\n⚠️ WARNING: This asset has $waitingAlertsCount active WAITING alert(s) (and $totalAlertsCount total alert(s)). Removing this asset will also remove all its associated alerts."
                totalAlertsCount > 0 -> "\n\nNote: $totalAlertsCount associated alert(s) for this asset will also be removed."
                else -> ""
            }

            Text(
                text = "Are you sure you want to remove ${asset.symbol} (${asset.displayName}) from your monitored assets?$alertWarning",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmRemove,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TradingRed,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_remove_asset_btn")
            ) {
                Text("REMOVE", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_remove_asset_btn")
            ) {
                Text("CANCEL")
            }
        }
    )
}
