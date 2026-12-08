package com.example.util

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Verificacao de atualizacao do app LK Stocks.
 *
 * Limitacao conhecida: o Google AI Studio NAO expoe um endpoint publico de
 * download do APK, entao o app instalado nao consegue baixar sozinho a nova
 * versao direto do AI Studio. O caminho real de atualizacao e abrir o projeto
 * no AI Studio no PC, conectar o celular por USB e clicar em "Install via USB".
 */

/** URL exata do projeto LK Stocks no Google AI Studio. */
const val AI_STUDIO_PROJECT_URL =
    "https://aistudio.google.com/apps/20269be6-4552-4ab8-a1e4-466f256c1703"

// URL do version.json hospedado no GitHub (LukaCoelho/lk-stocks, branch main),
// com os campos versionCode (numero), versionName (texto) e apkUrl (link do APK).
const val UPDATE_INFO_URL =
    "https://raw.githubusercontent.com/LukaCoelho/lk-stocks/main/version.json"

/** Informacoes de uma versao mais recente encontrada no version.json remoto. */
data class RemoteUpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val apkUrl: String
)

/** Versao instalada (versionName e versionCode do pacote do app). */
fun getInstalledAppVersion(context: Context): Pair<String, Long> {
    val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(0)
        )
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    val versionName = packageInfo.versionName ?: "?"
    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        packageInfo.longVersionCode
    } else {
        @Suppress("DEPRECATION")
        packageInfo.versionCode.toLong()
    }
    return versionName to versionCode
}

/**
 * Tenta buscar o version.json remoto. So faz a requisicao quando
 * [UPDATE_INFO_URL] nao esta vazia. Retorna null quando nao ha URL
 * configurada, quando a versao remota nao e mais nova ou quando qualquer
 * erro acontece. Nesses casos o app cai silenciosamente para as
 * instrucoes de atualizacao via AI Studio, sem mostrar erro.
 */
suspend fun checkForRemoteUpdate(context: Context): RemoteUpdateInfo? {
    if (UPDATE_INFO_URL.isBlank()) return null
    return try {
        withContext(Dispatchers.IO) {
            val connection = URL(UPDATE_INFO_URL).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                connection.requestMethod = "GET"
                connection.connect()
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val remoteVersionCode = json.getLong("versionCode")
                val remoteVersionName = json.getString("versionName")
                val apkUrl = json.getString("apkUrl")
                val (_, installedVersionCode) = getInstalledAppVersion(context)
                if (remoteVersionCode > installedVersionCode && apkUrl.isNotBlank()) {
                    RemoteUpdateInfo(remoteVersionCode, remoteVersionName, apkUrl)
                } else {
                    null
                }
            } finally {
                connection.disconnect()
            }
        }
    } catch (_: Exception) {
        null
    }
}

/** Abre o projeto LK Stocks no Google AI Studio no navegador. */
fun openAiStudioProject(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AI_STUDIO_PROJECT_URL)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

/**
 * Baixa o APK com o DownloadManager e, ao concluir o download, abre a
 * tela de instalacao do Android. Se o app ainda nao tem permissao para
 * instalar apps desconhecidos, abre a tela de configuracao correspondente.
 */
fun downloadAndInstallApk(context: Context, apkUrl: String) {
    val appContext = context.applicationContext
    val request = DownloadManager.Request(Uri.parse(apkUrl))
        .setTitle("LK Stocks - nova versao")
        .setDescription("Baixando atualizacao do LK Stocks...")
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "lk-stocks-update.apk")
        .setMimeType("application/vnd.android.package-archive")
    val downloadManager = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val downloadId = downloadManager.enqueue(request)
    Toast.makeText(appContext, "Download da atualizacao iniciado...", Toast.LENGTH_LONG).show()

    val receiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val completedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
            if (completedId != downloadId) return
            try {
                appContext.unregisterReceiver(this)
            } catch (_: IllegalArgumentException) {
            }
            val apkUri = downloadManager.getUriForDownloadedFile(downloadId) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !appContext.packageManager.canRequestPackageInstalls()
            ) {
                Toast.makeText(
                    appContext,
                    "Permita instalar apps desconhecidos para concluir a atualizacao.",
                    Toast.LENGTH_LONG
                ).show()
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                appContext.startActivity(settingsIntent)
                return
            }
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            appContext.startActivity(installIntent)
        }
    }
    ContextCompat.registerReceiver(
        appContext,
        receiver,
        IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
        ContextCompat.RECEIVER_NOT_EXPORTED
    )
}
