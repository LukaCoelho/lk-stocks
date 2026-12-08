package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.MockAlertRepository
import com.example.data.MockPriceRepository
import com.example.model.AlertCondition
import com.example.model.AlertStatus
import com.example.model.AssetCategory
import com.example.model.CryptoAsset
import com.example.model.MarketDataState
import com.example.viewmodel.AlertViewModel
import com.example.viewmodel.AppTab
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `verify application name is LK Stocks`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("LK Stocks", appName)
  }

  @Test
  fun `verify price repository initial btc price and assets`() = runBlocking {
    val repo = MockPriceRepository(initialPrice = 117500.00)
    val state = repo.observeMarketData(CryptoAsset.BTC).first()
    assertTrue(state is MarketDataState.Success)
    val quote = (state as MarketDataState.Success).quote
    assertEquals(117500.00, quote.currentPrice, 0.01)
    assertEquals("BTC/USD", quote.asset)
  }

  @Test
  fun `verify adding and removing custom asset from watchlist`() = runBlocking {
    val repo = MockPriceRepository()
    val customStock = CryptoAsset.createCustomAsset("PETR4", "Petrobras", AssetCategory.STOCK)
    repo.addCustomAsset(customStock)
    var assets = repo.observeSupportedAssets().first()
    assertTrue(assets.any { it.symbol == "PETR4" })

    // Test asset deletion
    repo.removeAsset("PETR4")
    assets = repo.observeSupportedAssets().first()
    assertFalse(assets.any { it.symbol == "PETR4" })
  }

  @Test
  fun `verify multiple alerts for same asset without duplicating asset`() = runBlocking {
    val alertRepo = MockAlertRepository()
    val alerts = alertRepo.observeAlerts().first()
    val btcAlerts = alerts.filter { it.asset == "BTC/USD" }
    // Verify multiple alerts exist for BTC/USD
    assertTrue(btcAlerts.size >= 2)
  }

  @Test
  fun `verify editing WAITING alert target and condition preserves status and creation date`() = runBlocking {
    val alertRepo = MockAlertRepository()
    val initialAlert = alertRepo.observeAlerts().first().first { it.status == AlertStatus.WAITING }
    val initialCreatedAt = initialAlert.createdAt

    alertRepo.updateAlertTargetAndCondition(
        id = initialAlert.id,
        newTargetPrice = 125000.00,
        newCondition = AlertCondition.GREATER_OR_EQUAL
    )

    val updatedAlert = alertRepo.getAlert(initialAlert.id)
    assertNotNull(updatedAlert)
    assertEquals(125000.00, updatedAlert?.targetPrice ?: 0.0, 0.01)
    assertEquals(AlertCondition.GREATER_OR_EQUAL, updatedAlert?.condition)
    assertEquals(AlertStatus.WAITING, updatedAlert?.status)
    assertEquals(initialCreatedAt, updatedAlert?.createdAt)
  }

  @Test
  fun `verify deleting asset removes all associated alerts`() = runBlocking {
    val alertRepo = MockAlertRepository()
    alertRepo.deleteAlertsForAsset("PETR4")
    val alerts = alertRepo.observeAlerts().first()
    assertFalse(alerts.any { it.asset.equals("PETR4", ignoreCase = true) })
  }

  @Test
  fun `verify alert trigger logic on price movement`() = runBlocking {
    val alertRepo = MockAlertRepository()
    val triggered = alertRepo.checkAndTriggerAlerts("BTC/USD", 121000.00)
    assertTrue(triggered.isNotEmpty())
    val alerts = alertRepo.observeAlerts().first()
    val alert120k = alerts.find { it.targetPrice == 120000.00 }
    assertNotNull(alert120k)
    assertEquals(AlertStatus.TRIGGERED, alert120k?.status)
  }

  // --- STEP 4 SCENARIOS ---

  @Test
  fun `step 4 scenario 1 - 119999 vs 120000 greater-or-equal remains WAITING`() = runBlocking {
    val alertRepo = MockAlertRepository()
    val triggered = alertRepo.checkAndTriggerAlerts("BTC/USD", 119999.00)
    val alert120k = alertRepo.observeAlerts().first().find { it.targetPrice == 120000.00 }
    assertNotNull(alert120k)
    assertEquals(AlertStatus.WAITING, alert120k?.status)
    assertFalse(triggered.any { it.targetPrice == 120000.00 })
  }

  @Test
  fun `step 4 scenario 2 - 120000 vs 120000 greater-or-equal transitions to TRIGGERED`() = runBlocking {
    val alertRepo = MockAlertRepository()
    val triggered = alertRepo.checkAndTriggerAlerts("BTC/USD", 120000.00)
    val alert120k = alertRepo.observeAlerts().first().find { it.targetPrice == 120000.00 }
    assertNotNull(alert120k)
    assertEquals(AlertStatus.TRIGGERED, alert120k?.status)
    assertEquals(120000.00, alert120k?.triggeredPrice ?: 0.0, 0.01)
    assertNotNull(alert120k?.triggeredAt)
    assertTrue(triggered.any { it.targetPrice == 120000.00 })
  }

  @Test
  fun `step 4 scenario 3 - 120001 vs 120000 greater-or-equal transitions to TRIGGERED exactly once`() = runBlocking {
    val alertRepo = MockAlertRepository()
    val triggeredFirst = alertRepo.checkAndTriggerAlerts("BTC/USD", 120001.00)
    assertTrue(triggeredFirst.any { it.targetPrice == 120000.00 })

    // Second check with higher price must NOT trigger again
    val triggeredSecond = alertRepo.checkAndTriggerAlerts("BTC/USD", 120050.00)
    assertFalse(triggeredSecond.any { it.targetPrice == 120000.00 })

    val alert120k = alertRepo.observeAlerts().first().find { it.targetPrice == 120000.00 }
    assertEquals(AlertStatus.TRIGGERED, alert120k?.status)
    assertEquals(120001.00, alert120k?.triggeredPrice ?: 0.0, 0.01)
  }

  @Test
  fun `step 4 scenario 4 - 110001 vs 110000 less-or-equal remains WAITING`() = runBlocking {
    val alertRepo = MockAlertRepository()
    val triggered = alertRepo.checkAndTriggerAlerts("BTC/USD", 110001.00)
    val alert110k = alertRepo.observeAlerts().first().find { it.targetPrice == 110000.00 }
    assertNotNull(alert110k)
    assertEquals(AlertStatus.WAITING, alert110k?.status)
    assertFalse(triggered.any { it.targetPrice == 110000.00 })
  }

  @Test
  fun `step 4 scenario 5 - 110000 vs 110000 less-or-equal transitions to TRIGGERED`() = runBlocking {
    val alertRepo = MockAlertRepository()
    val triggered = alertRepo.checkAndTriggerAlerts("BTC/USD", 110000.00)
    val alert110k = alertRepo.observeAlerts().first().find { it.targetPrice == 110000.00 }
    assertNotNull(alert110k)
    assertEquals(AlertStatus.TRIGGERED, alert110k?.status)
    assertEquals(110000.00, alert110k?.triggeredPrice ?: 0.0, 0.01)
    assertNotNull(alert110k?.triggeredAt)
    assertTrue(triggered.any { it.targetPrice == 110000.00 })
  }

  @Test
  fun `step 4 scenario 6 - multiple assets isolation`() = runBlocking {
    val alertRepo = MockAlertRepository()
    // Trigger PETR4 at 37.50 (<= 38.00)
    val triggeredPetr4 = alertRepo.checkAndTriggerAlerts("PETR4", 37.50)
    assertTrue(triggeredPetr4.any { it.asset.equals("PETR4", ignoreCase = true) })

    // Verify BTC alerts were NOT triggered by PETR4 price
    val alerts = alertRepo.observeAlerts().first()
    val btcAlert110k = alerts.find { it.asset == "BTC/USD" && it.targetPrice == 110000.00 }
    assertEquals(AlertStatus.WAITING, btcAlert110k?.status)

    // Verify ETH price does NOT trigger BTC or PETR4 alerts
    val triggeredEth = alertRepo.checkAndTriggerAlerts("ETH/USD", 3500.00)
    assertTrue(triggeredEth.isEmpty())
  }

  @Test
  fun `step 4 scenario 7 - triggered alerts must not trigger again`() = runBlocking {
    val alertRepo = MockAlertRepository()
    // alert_btc_115k_triggered is already TRIGGERED initially
    val initialAlert = alertRepo.observeAlerts().first().find { it.id == "alert_btc_115k_triggered" }
    assertEquals(AlertStatus.TRIGGERED, initialAlert?.status)
    val initialTriggeredAt = initialAlert?.triggeredAt

    // Check with price that matches condition
    val triggered = alertRepo.checkAndTriggerAlerts("BTC/USD", 116000.00)
    assertFalse(triggered.any { it.id == "alert_btc_115k_triggered" })

    val afterAlert = alertRepo.observeAlerts().first().find { it.id == "alert_btc_115k_triggered" }
    assertEquals(AlertStatus.TRIGGERED, afterAlert?.status)
    assertEquals(initialTriggeredAt, afterAlert?.triggeredAt)
  }

  @Test
  fun `verify viewModel separates stocks and crypto and alerts`() = runBlocking {
    val priceRepo = MockPriceRepository()
    val alertRepo = MockAlertRepository()
    val vm = AlertViewModel(priceRepo, alertRepo)

    val state = vm.uiState.first()
    assertEquals(AppTab.STOCKS, state.selectedTab)

    // Stock assets should only contain non-crypto assets
    assertTrue(state.stockAssets.all { it.category != AssetCategory.CRYPTO })
    assertTrue(state.stockAssets.any { it.symbol == "PETR4" || it.symbol == "AAPL" })

    // Crypto assets should only contain crypto assets
    assertTrue(state.cryptoAssets.all { it.category == AssetCategory.CRYPTO })
    assertTrue(state.cryptoAssets.any { it.symbol == "BTC/USD" })

    // All alerts should contain both waiting and triggered alerts
    assertTrue(state.waitingAlerts.isNotEmpty())
    assertTrue(state.triggeredAlerts.isNotEmpty())
  }

  @Test
  fun `verify 9 preconfigured alerts merge idempotently without wiping saved alerts and backup writes`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.data.LocalPersistence.init(context)

    val customAlert = com.example.model.PriceAlert(
      id = "user_custom_tsla_250",
      asset = "TSLA",
      exchange = "TradingView",
      targetPrice = 250.0,
      condition = AlertCondition.GREATER_OR_EQUAL,
      status = AlertStatus.WAITING
    )
    com.example.data.LocalPersistence.saveAlerts(listOf(customAlert))

    val repo1 = com.example.data.BackendAlertRepository()
    val alertsAfterFirstInit = repo1.observeAlerts().first()
    assertTrue(alertsAfterFirstInit.any { it.id == "user_custom_tsla_250" })

    val expectedSeeds = listOf(
      "DELL" to 300.0,
      "ARKK" to 65.0,
      "GOOGL" to 265.0,
      "VOO" to 635.0,
      "INTR" to 3.58,
      "META" to 623.0,
      "AAPL" to 325.0,
      "DIS" to 115.0,
      "PLTM" to 11.70
    )
    expectedSeeds.forEach { (sym, price) ->
      assertEquals(1, alertsAfterFirstInit.count { it.asset == sym && kotlin.math.abs(it.targetPrice - price) < 1e-6 })
    }

    // Re-instantiating must be idempotent (no duplicates, user alert preserved)
    val repo2 = com.example.data.BackendAlertRepository()
    val alertsAfterSecondInit = repo2.observeAlerts().first()
    assertTrue(alertsAfterSecondInit.any { it.id == "user_custom_tsla_250" })
    expectedSeeds.forEach { (sym, price) ->
      assertEquals(1, alertsAfterSecondInit.count { it.asset == sym && kotlin.math.abs(it.targetPrice - price) < 1e-6 })
    }

    // Verify backup file exists and parses cleanly
    val backupFile = java.io.File(context.filesDir, "lk_stocks_backup.json")
    assertTrue(backupFile.exists())
    val readResult = com.example.data.LocalPersistence.readBackupFile()
    assertTrue(readResult is com.example.data.LocalPersistence.RestoreBackupResult.Success)
    val backupData = (readResult as com.example.data.LocalPersistence.RestoreBackupResult.Success).data
    assertTrue(backupData.timestamp.isNotBlank())
    assertTrue(backupData.alerts.any { it.id == "user_custom_tsla_250" })
  }

  @Test
  fun `verify watchlist seeds missing alert assets without wiping existing saved assets`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.data.LocalPersistence.init(context)

    val customAsset = CryptoAsset.createCustomAsset("NVDA", "NVIDIA Corp.", AssetCategory.STOCK)
    com.example.data.LocalPersistence.saveAssets(listOf(customAsset))

    val priceRepo = com.example.data.BinancePriceRepository()
    val assets = priceRepo.getSupportedAssets()
    assertTrue(assets.any { it.symbol == "NVDA" })
    listOf("DELL", "ARKK", "GOOGL", "VOO", "INTR", "META", "AAPL", "DIS", "PLTM").forEach { symbol ->
      assertTrue("Missing seeded watchlist asset $symbol", assets.any { it.symbol == symbol })
    }
  }

  @Test
  fun `verify removing seeded asset and alerts sticks across relaunch due to once-only seeding flag`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    com.example.data.LocalPersistence.init(context)

    val alertRepo1 = com.example.data.BackendAlertRepository()
    val priceRepo1 = com.example.data.BinancePriceRepository()

    // Confirm DELL was seeded on first v1.2 launch
    assertTrue(alertRepo1.observeAlerts().first().any { it.asset == "DELL" })
    assertTrue(priceRepo1.getSupportedAssets().any { it.symbol == "DELL" })
    assertTrue(com.example.data.LocalPersistence.hasSeededV12Alerts())
    assertTrue(com.example.data.LocalPersistence.hasSeededV12Assets())

    // Simulate user tapping "Remover ação" -> "Confirmar" on DELL
    priceRepo1.removeAsset("DELL")
    alertRepo1.deleteAlertsForAsset("DELL")

    // Simulate app relaunch (new repository instances)
    val alertRepo2 = com.example.data.BackendAlertRepository()
    val priceRepo2 = com.example.data.BinancePriceRepository()

    assertFalse(alertRepo2.observeAlerts().first().any { it.asset == "DELL" })
    assertFalse(priceRepo2.getSupportedAssets().any { it.symbol == "DELL" })
  }
}
