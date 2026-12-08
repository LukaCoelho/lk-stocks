package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.util.RemoteUpdateInfo
import com.example.util.UPDATE_INFO_URL
import com.example.util.checkForRemoteUpdate
import com.example.util.downloadAndInstallApk
import com.example.util.getInstalledAppVersion
import com.example.util.openAiStudioProject

/**
 * Dialogo de atualizacao do LK Stocks.
 *
 * Mostra a versao instalada e explica que o AI Studio nao permite que o app
 * baixe a nova versao diretamente, indicando o caminho real de atualizacao
 * (abrir o projeto no AI Studio no PC, conectar o celular por USB e clicar
 * em "Install via USB"). Se UPDATE_INFO_URL estiver configurada e houver uma
 * versao mais nova, oferece tambem o download do APK.
 */
@Composable
fun UpdateDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val (versionName, versionCode) = remember { getInstalledAppVersion(context) }
    var remoteUpdate by remember { mutableStateOf<RemoteUpdateInfo?>(null) }
    var checkingRemote by remember { mutableStateOf(UPDATE_INFO_URL.isNotBlank()) }

    // Verificacao remota opcional: silenciosa quando nao configurada ou se falhar.
    LaunchedEffect(Unit) {
        if (UPDATE_INFO_URL.isNotBlank()) {
            remoteUpdate = checkForRemoteUpdate(context)
            checkingRemote = false
        }
    }

    val update = remoteUpdate
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Atualizar LK Stocks") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(text = "Versão instalada: $versionName (código $versionCode)")
                Spacer(modifier = Modifier.height(12.dp))
                if (update != null) {
                    Text(
                        text = "Nova versão disponível: ${update.versionName}",
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                Text(
                    text = "O AI Studio não permite que o app baixe a nova versão " +
                        "diretamente por conta própria, pois não há um link público " +
                        "de download do APK."
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Para atualizar pelo computador: abra este projeto no AI Studio no PC, " +
                        "conecte o celular por USB e clique em \"Install via USB\"."
                )
                if (checkingRemote) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Verificando se há uma versão mais nova...")
                }
                if (update != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            downloadAndInstallApk(context, update.apkUrl)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "Baixar e instalar v${update.versionName}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    openAiStudioProject(context)
                    onDismiss()
                }
            ) {
                Text(text = "Abrir AI Studio")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Fechar")
            }
        }
    )
}
