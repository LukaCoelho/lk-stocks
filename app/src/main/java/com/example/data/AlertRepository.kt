package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AlertCondition
import com.example.model.AlertStatus
import com.example.model.AssetCategory
import com.example.model.CryptoAsset
import com.example.model.PriceAlert
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Interface for managing price alerts.
 */
interface AlertRepository {
    fun observeAlerts(): Flow<List<PriceAlert>>
    suspend fun getAlert(id: String): PriceAlert?
    suspend fun addAlert(alert: PriceAlert): String
    suspend fun updateAlert(alert: PriceAlert)
    suspend fun updateAlertTargetAndCondition(id: String, newTargetPrice: Double, newCondition: AlertCondition)
    suspend fun toggleAlertStatus(id: String)
    suspend fun deleteAlert(id: String)
    suspend fun deleteAlertsForAsset(assetSymbol: String)
    suspend fun checkAndTriggerAlerts(assetSymbol: String, currentPrice: Double): List<PriceAlert>
    suspend fun resetDefaults()
    suspend fun restoreAlerts(alerts: List<PriceAlert>)
}

// Persistencia local (SharedPreferences + org.json) e backup automatico em arquivo:
// os alertas e a watchlist sao guardados no dispositivo e carregados no arranque;
// os valores predefinidos so sao usados quando ainda nao ha nada guardado.
object LocalPersistence {
    private const val PREFS_NAME = "lk_stocks_local_persistence"
    private const val KEY_ALERTS = "saved_price_alerts_json"
    private const val KEY_ASSETS = "saved_watchlist_json"
    private const val KEY_V12_ALERTS_SEEDED = "v1_2_preconfigured_alerts_seeded"
    private const val KEY_V12_ASSETS_SEEDED = "v1_2_preconfigured_assets_seeded"
    private const val BACKUP_FILE_NAME = "lk_stocks_backup.json"

    data class LocalBackupData(
        val alerts: List<PriceAlert>,
        val assets: List<CryptoAsset>,
        val timestamp: String
    )

    sealed class RestoreBackupResult {
        data class Success(val data: LocalBackupData) : RestoreBackupResult()
        data object NotFound : RestoreBackupResult()
        data class Error(val message: String) : RestoreBackupResult()
    }

    @Volatile
    private var prefs: SharedPreferences? = null

    @Volatile
    private var appFilesDir: File? = null

    @Volatile
    private var cachedAlerts: List<PriceAlert>? = null

    @Volatile
    private var cachedAssets: List<CryptoAsset>? = null

    private val backupLock = Any()

    fun init(context: Context) {
        val appContext = context.applicationContext
        val newFilesDir = appContext.filesDir
        if (appFilesDir != newFilesDir) {
            cachedAlerts = null
            cachedAssets = null
        }
        prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        appFilesDir = newFilesDir
    }

    fun isInitialized(): Boolean = prefs != null

    fun hasSeededV12Alerts(): Boolean =
        prefs?.getBoolean(KEY_V12_ALERTS_SEEDED, false) ?: false

    fun markV12AlertsSeeded() {
        prefs?.edit()?.putBoolean(KEY_V12_ALERTS_SEEDED, true)?.apply()
    }

    fun hasSeededV12Assets(): Boolean =
        prefs?.getBoolean(KEY_V12_ASSETS_SEEDED, false) ?: false

    fun markV12AssetsSeeded() {
        prefs?.edit()?.putBoolean(KEY_V12_ASSETS_SEEDED, true)?.apply()
    }

    fun loadAlerts(): List<PriceAlert>? {
        val stored = prefs?.getString(KEY_ALERTS, null) ?: return null
        return try {
            val array = JSONArray(stored)
            val result = ArrayList<PriceAlert>(array.length())
            for (i in 0 until array.length()) {
                result.add(parseAlert(array.getJSONObject(i)))
            }
            cachedAlerts = result
            result
        } catch (e: Exception) {
            null
        }
    }

    fun saveAlerts(alerts: List<PriceAlert>) {
        val target = prefs ?: return
        val savedSuccessfully = try {
            val array = JSONArray()
            for (alert in alerts) {
                array.put(serializeAlert(alert))
            }
            target.edit().putString(KEY_ALERTS, array.toString()).apply()
            cachedAlerts = alerts
            true
        } catch (e: Exception) {
            false
        }
        if (savedSuccessfully) {
            writeBackupSafely(
                alerts = alerts,
                assets = cachedAssets ?: loadAssets() ?: emptyList()
            )
        }
    }

    fun loadAssets(): List<CryptoAsset>? {
        val stored = prefs?.getString(KEY_ASSETS, null) ?: return null
        return try {
            val array = JSONArray(stored)
            val result = ArrayList<CryptoAsset>(array.length())
            for (i in 0 until array.length()) {
                result.add(parseAsset(array.getJSONObject(i)))
            }
            cachedAssets = result
            result
        } catch (e: Exception) {
            null
        }
    }

    fun saveAssets(assets: List<CryptoAsset>) {
        val target = prefs ?: return
        val savedSuccessfully = try {
            val array = JSONArray()
            for (asset in assets) {
                array.put(serializeAsset(asset))
            }
            target.edit().putString(KEY_ASSETS, array.toString()).apply()
            cachedAssets = assets
            true
        } catch (e: Exception) {
            false
        }
        if (savedSuccessfully) {
            writeBackupSafely(
                alerts = cachedAlerts ?: loadAlerts() ?: emptyList(),
                assets = assets
            )
        }
    }

    private fun writeBackupSafely(alerts: List<PriceAlert>, assets: List<CryptoAsset>) {
        val dir = appFilesDir ?: return
        try {
            synchronized(backupLock) {
                val alertsArray = JSONArray()
                for (alert in alerts) {
                    alertsArray.put(serializeAlert(alert))
                }
                val assetsArray = JSONArray()
                for (asset in assets) {
                    assetsArray.put(serializeAsset(asset))
                }
                val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val backupJson = JSONObject().apply {
                    put("timestamp", isoFormat.format(Date()))
                    put("alerts", alertsArray)
                    put("assets", assetsArray)
                }
                val backupFile = File(dir, BACKUP_FILE_NAME)
                backupFile.writeText(backupJson.toString(2))
            }
        } catch (_: Exception) {
            // Backup local automatico: falhas aqui nunca devem impedir o save normal em SharedPreferences.
        }
    }

    fun readBackupFile(): RestoreBackupResult {
        val dir = appFilesDir ?: return RestoreBackupResult.NotFound
        val backupFile = File(dir, BACKUP_FILE_NAME)
        if (!backupFile.exists()) {
            return RestoreBackupResult.NotFound
        }
        return try {
            val raw = synchronized(backupLock) { backupFile.readText() }
            val root = JSONObject(raw)
            val alertsArray = root.getJSONArray("alerts")
            val assetsArray = root.getJSONArray("assets")
            val parsedAlerts = ArrayList<PriceAlert>(alertsArray.length())
            for (i in 0 until alertsArray.length()) {
                parsedAlerts.add(parseAlert(alertsArray.getJSONObject(i)))
            }
            val parsedAssets = ArrayList<CryptoAsset>(assetsArray.length())
            for (i in 0 until assetsArray.length()) {
                parsedAssets.add(parseAsset(assetsArray.getJSONObject(i)))
            }
            val timestamp = root.optString("timestamp", "")
            RestoreBackupResult.Success(
                LocalBackupData(
                    alerts = parsedAlerts,
                    assets = parsedAssets,
                    timestamp = timestamp
                )
            )
        } catch (e: Exception) {
            RestoreBackupResult.Error(e.message ?: "Formato de backup invalido")
        }
    }

    /**
     * TODO (Google Drive Backup - NOT CALLED):
     * Este projeto ainda nao possui configuracao de OAuth / Google Sign-In nem Client ID
     * no Google Cloud, portanto o envio para o Google Drive nao e executado.
     *
     * O que ainda seria necessario para ativar o upload de lk_stocks_backup.json para o Drive:
     * 1. Criar um Google Cloud OAuth 2.0 Client ID para Android (com package name e SHA-1).
     * 2. Implementar autenticacao do usuario com Google Sign-In / Jetpack Credential Manager.
     * 3. Solicitar o escopo do Google Drive `https://www.googleapis.com/auth/drive.file` (`drive.file`).
     * 4. Enviar o arquivo local `lk_stocks_backup.json` via Google Drive REST API v3 usando o token OAuth.
     */
    @Suppress("unused")
    fun uploadBackupToDrive(context: Context) {
        // Intencionalmente nao implementado/nao chamado: requer OAuth Client ID, login Google e escopo drive.file.
    }

    private fun serializeAlert(alert: PriceAlert): JSONObject {
        val json = JSONObject()
        json.put("id", alert.id)
        json.put("asset", alert.asset)
        json.put("exchange", alert.exchange)
        json.put("targetPrice", alert.targetPrice)
        json.put("condition", alert.condition.name)
        json.put("status", alert.status.name)
        json.put("createdAt", alert.createdAt)
        if (alert.triggeredAt != null) {
            json.put("triggeredAt", alert.triggeredAt)
        }
        if (alert.triggeredPrice != null) {
            json.put("triggeredPrice", alert.triggeredPrice)
        }
        json.put("note", alert.note)
        json.put("notificationShown", alert.notificationShown)
        return json
    }

    private fun parseAlert(json: JSONObject): PriceAlert {
        val condition = try {
            AlertCondition.valueOf(json.optString("condition", "GREATER_OR_EQUAL"))
        } catch (e: IllegalArgumentException) {
            AlertCondition.GREATER_OR_EQUAL
        }
        val status = try {
            AlertStatus.valueOf(json.optString("status", "WAITING"))
        } catch (e: IllegalArgumentException) {
            AlertStatus.WAITING
        }
        return PriceAlert(
            id = json.optString("id"),
            asset = json.optString("asset", "BTC/USD"),
            exchange = json.optString("exchange", "TradingView"),
            targetPrice = json.optDouble("targetPrice"),
            condition = condition,
            status = status,
            createdAt = json.optLong("createdAt", System.currentTimeMillis()),
            triggeredAt = if (json.has("triggeredAt")) json.optLong("triggeredAt") else null,
            triggeredPrice = if (json.has("triggeredPrice")) json.optDouble("triggeredPrice") else null,
            note = json.optString("note", ""),
            notificationShown = json.optBoolean("notificationShown", false)
        )
    }

    private fun serializeAsset(asset: CryptoAsset): JSONObject {
        val json = JSONObject()
        json.put("symbol", asset.symbol)
        json.put("displayName", asset.displayName)
        json.put("exchange", asset.exchange)
        json.put("supported", asset.supported)
        json.put("marketDataSymbol", asset.marketDataSymbol)
        json.put("subtitle", asset.subtitle)
        json.put("precision", asset.precision)
        json.put("currencySymbol", asset.currencySymbol)
        json.put("category", asset.category.name)
        return json
    }

    private fun parseAsset(json: JSONObject): CryptoAsset {
        val category = try {
            AssetCategory.valueOf(json.optString("category", "CRYPTO"))
        } catch (e: IllegalArgumentException) {
            AssetCategory.CRYPTO
        }
        return CryptoAsset(
            symbol = json.optString("symbol"),
            displayName = json.optString("displayName"),
            exchange = json.optString("exchange", "TradingView"),
            supported = json.optBoolean("supported", true),
            marketDataSymbol = json.optString("marketDataSymbol"),
            subtitle = json.optString("subtitle"),
            precision = json.optInt("precision", 2),
            currencySymbol = json.optString("currencySymbol", "$"),
            category = category
        )
    }
}