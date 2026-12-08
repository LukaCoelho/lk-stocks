import { describe, it, before, after } from 'node:test';
import assert from 'node:assert';
import { createApp, AppContext } from '../app.js';
import fs from 'fs';
import path from 'path';

describe('LK Stocks Backend Alert Monitoring & Engine Tests', () => {
  let context: AppContext;
  const testDbPath = path.join(process.cwd(), 'data', 'test_lk_stocks.db');

  before(() => {
    if (fs.existsSync(testDbPath)) {
      fs.unlinkSync(testDbPath);
    }
    context = createApp(testDbPath);
    context.alertEngine.start();
  });

  after(() => {
    context.alertEngine.stop();
    context.marketDataService.stop();
    context.db.close();
    if (fs.existsSync(testDbPath)) {
      fs.unlinkSync(testDbPath);
    }
  });

  it('1 & 2: Create alert and verify in database', () => {
    const newAlert = context.alertRepo.create({
      asset_id: 'BTC/USD',
      target_price: 125000.0,
      condition: 'GREATER_OR_EQUAL',
      note: 'Target 125k breakout',
      user_id: 'user_test'
    });

    assert.ok(newAlert.id, 'Alert ID should be generated');
    assert.strictEqual(newAlert.status, 'WAITING');
    assert.strictEqual(newAlert.target_price, 125000.0);
    assert.strictEqual(newAlert.condition, 'GREATER_OR_EQUAL');

    const fetched = context.alertRepo.getById(newAlert.id, 'user_test');
    assert.ok(fetched, 'Alert must exist in database');
    assert.strictEqual(fetched?.id, newAlert.id);
  });

  it('3 & 4: Edit alert and verify update in database', () => {
    const newAlert = context.alertRepo.create({
      asset_id: 'PETR4',
      target_price: 40.0,
      condition: 'GREATER_OR_EQUAL',
      user_id: 'user_test'
    });

    const updated = context.alertRepo.update(
      newAlert.id,
      {
        target_price: 42.5,
        condition: 'LESS_OR_EQUAL',
        note: 'Updated dip level'
      },
      'user_test'
    );

    assert.ok(updated);
    assert.strictEqual(updated?.target_price, 42.5);
    assert.strictEqual(updated?.condition, 'LESS_OR_EQUAL');
    assert.strictEqual(updated?.note, 'Updated dip level');

    const inDb = context.alertRepo.getById(newAlert.id, 'user_test');
    assert.strictEqual(inDb?.target_price, 42.5);
    assert.strictEqual(inDb?.condition, 'LESS_OR_EQUAL');
  });

  it('5 & 6: Delete alert and verify backend database removal', () => {
    const toDelete = context.alertRepo.create({
      asset_id: 'SOL/USD',
      target_price: 250.0,
      condition: 'GREATER_OR_EQUAL',
      user_id: 'user_test'
    });

    const deleted = context.alertRepo.delete(toDelete.id, 'user_test');
    assert.strictEqual(deleted, true);

    const check = context.alertRepo.getById(toDelete.id, 'user_test');
    assert.strictEqual(check, undefined, 'Alert should no longer exist');
  });

  it('7 & 8: Alert Engine receives price and transitions WAITING -> TRIGGERED at target', () => {
    const alert = context.alertRepo.create({
      asset_id: 'BTC/USD',
      target_price: 120000.0,
      condition: 'GREATER_OR_EQUAL',
      user_id: 'user_test_trigger'
    });

    assert.strictEqual(alert.status, 'WAITING');

    // 1. Price below target: should not trigger
    context.marketDataService.injectPrice('BTC/USD', 119900.0);
    let current = context.alertRepo.getById(alert.id, 'user_test_trigger');
    assert.strictEqual(current?.status, 'WAITING');

    // 2. Price reaches target: triggers
    context.marketDataService.injectPrice('BTC/USD', 120005.0);
    current = context.alertRepo.getById(alert.id, 'user_test_trigger');
    assert.strictEqual(current?.status, 'TRIGGERED');
    assert.strictEqual(current?.triggered_price, 120005.0);
    assert.ok(current?.triggered_at, 'Trigger timestamp should be recorded');
  });

  it('9: Alert triggers ONLY ONCE even with rapid subsequent ticks', () => {
    const alert = context.alertRepo.create({
      asset_id: 'ETH/USD',
      target_price: 3500.0,
      condition: 'GREATER_OR_EQUAL',
      user_id: 'user_test_once'
    });

    // Rapid price stream above target
    const tick1 = context.alertEngine.evaluatePrice('ETH/USD', 3501.0);
    assert.strictEqual(tick1.length, 1, 'First qualifying tick triggers alert');
    const firstTriggeredAt = tick1[0].triggered_at;
    const firstTriggeredPrice = tick1[0].triggered_price;

    const tick2 = context.alertEngine.evaluatePrice('ETH/USD', 3510.0);
    assert.strictEqual(tick2.length, 0, 'Second tick should not re-trigger');

    const tick3 = context.alertEngine.evaluatePrice('ETH/USD', 3550.0);
    assert.strictEqual(tick3.length, 0, 'Third tick should not re-trigger');

    const finalAlert = context.alertRepo.getById(alert.id, 'user_test_once');
    assert.strictEqual(finalAlert?.status, 'TRIGGERED');
    assert.strictEqual(finalAlert?.triggered_price, firstTriggeredPrice);
    assert.strictEqual(finalAlert?.triggered_at, firstTriggeredAt);
  });

  it('10: Multiple alerts on same asset evaluate independently', () => {
    const alertHigh = context.alertRepo.create({
      asset_id: 'BTC/USD',
      target_price: 130000.0,
      condition: 'GREATER_OR_EQUAL',
      user_id: 'user_test_multi'
    });

    const alertLow = context.alertRepo.create({
      asset_id: 'BTC/USD',
      target_price: 110000.0,
      condition: 'LESS_OR_EQUAL',
      user_id: 'user_test_multi'
    });

    // Price drops to 109,500
    context.marketDataService.injectPrice('BTC/USD', 109500.0);

    const lowCheck = context.alertRepo.getById(alertLow.id, 'user_test_multi');
    const highCheck = context.alertRepo.getById(alertHigh.id, 'user_test_multi');

    assert.strictEqual(lowCheck?.status, 'TRIGGERED', 'Low alert should trigger');
    assert.strictEqual(highCheck?.status, 'WAITING', 'High alert must remain WAITING');
  });

  it('11: Multiple assets evaluate independently without cross-talk', () => {
    const btcAlert = context.alertRepo.create({
      asset_id: 'BTC/USD',
      target_price: 150000.0,
      condition: 'GREATER_OR_EQUAL',
      user_id: 'user_test_isolation'
    });

    const aaplAlert = context.alertRepo.create({
      asset_id: 'AAPL',
      target_price: 250.0,
      condition: 'GREATER_OR_EQUAL',
      user_id: 'user_test_isolation'
    });

    // AAPL reaches 255
    context.marketDataService.injectPrice('AAPL', 255.0);

    const aaplState = context.alertRepo.getById(aaplAlert.id, 'user_test_isolation');
    const btcState = context.alertRepo.getById(btcAlert.id, 'user_test_isolation');

    assert.strictEqual(aaplState?.status, 'TRIGGERED', 'AAPL alert should trigger');
    assert.strictEqual(btcState?.status, 'WAITING', 'BTC alert must NOT trigger from AAPL price');
  });

  it('12, 13, 14 & 15: Background persistence & reopen state verification', () => {
    // 1. Create alert
    const bgAlert = context.alertRepo.create({
      asset_id: 'PETR4',
      target_price: 37.5,
      condition: 'LESS_OR_EQUAL',
      user_id: 'user_bg_test'
    });

    // 2. Simulate price tick happening on backend while client is closed
    context.marketDataService.injectPrice('PETR4', 37.2);

    // 3. Simulate client reopening and querying GET /api/alerts
    const allAlerts = context.alertRepo.getAll('user_bg_test');
    const target = allAlerts.find((a) => a.id === bgAlert.id);

    assert.ok(target, 'Alert must be returned');
    assert.strictEqual(target?.status, 'TRIGGERED');
    assert.strictEqual(target?.triggered_price, 37.2);
    assert.ok(target?.triggered_at !== null);
  });

  it('16: FCM Token registration and retrieval', () => {
    const token = 'fcm_sample_token_android_12345';
    const registered = context.fcmRepo.saveToken(token, 'user_fcm_test', 'Pixel 9 Pro');

    assert.strictEqual(registered.token, token);
    assert.strictEqual(registered.user_id, 'user_fcm_test');

    const list = context.fcmRepo.getTokens('user_fcm_test');
    assert.strictEqual(list.length, 1);
    assert.strictEqual(list[0].token, token);
  });

  it('17: FCM Dispatch on alert trigger while app is closed', async () => {
    const token = 'fcm_closed_app_token_99999';
    context.fcmRepo.saveToken(token, 'user_closed_app', 'Galaxy S24');

    const alert = context.alertRepo.create({
      asset_id: 'BTC/USD',
      target_price: 120000.0,
      condition: 'GREATER_OR_EQUAL',
      user_id: 'user_closed_app'
    });

    // Simulate market tick on backend when app is completely closed
    context.marketDataService.injectPrice('BTC/USD', 120050.0);

    const check = context.alertRepo.getById(alert.id, 'user_closed_app');
    assert.strictEqual(check?.status, 'TRIGGERED');
    assert.strictEqual(check?.triggered_price, 120050.0);

    const logs = context.fcmRepo.getNotificationLogs();
    const alertLog = logs.find(l => l.alert_id === alert.id);
    assert.ok(alertLog, 'FCM notification log must exist for triggered alert');
    assert.strictEqual(alertLog?.title, 'LK Stocks — Price Alert');
    assert.ok(alertLog?.body.includes('BTC/USD reached $120,050.00'), `Body should include target info: ${alertLog?.body}`);
  });

  it('18: Development Test Trigger mode runs exact FCM pipeline', async () => {
    const testAlert = context.alertRepo.create({
      asset_id: 'BTC/USD',
      target_price: 120000.0,
      condition: 'GREATER_OR_EQUAL',
      user_id: 'user_dev_test'
    });

    context.fcmRepo.saveToken('fcm_test_mode_token', 'user_dev_test', 'Emulator');

    const triggered = await context.alertEngine.triggerTestAlert(testAlert.id, 120005.0);
    assert.ok(triggered, 'Test trigger must succeed');
    assert.strictEqual(triggered.status, 'TRIGGERED');
    assert.strictEqual(triggered.triggered_price, 120005.0);

    // Duplicate test trigger on already-triggered alert must fail (Single-trigger protection)
    const duplicateTrigger = await context.alertEngine.triggerTestAlert(testAlert.id, 120010.0);
    assert.strictEqual(duplicateTrigger, null, 'Duplicate trigger must return null and not re-notify');
  });
});
