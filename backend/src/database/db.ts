import Database from 'better-sqlite3';
import path from 'path';
import fs from 'fs';

const DB_DIR = process.env.DB_DIR || path.join(process.cwd(), 'data');
if (!fs.existsSync(DB_DIR)) {
  fs.mkdirSync(DB_DIR, { recursive: true });
}

const DB_PATH = process.env.DB_PATH || path.join(DB_DIR, 'lk_stocks.db');

export function createDatabase(dbFilePath: string = DB_PATH): Database.Database {
  const db = new Database(dbFilePath);
  db.pragma('journal_mode = WAL');
  db.pragma('foreign_keys = ON');

  // Initialize schema
  db.exec(`
    CREATE TABLE IF NOT EXISTS assets (
      id TEXT PRIMARY KEY,
      symbol TEXT NOT NULL UNIQUE,
      name TEXT NOT NULL,
      asset_type TEXT NOT NULL,
      exchange TEXT NOT NULL,
      market_data_symbol TEXT NOT NULL,
      user_id TEXT NOT NULL DEFAULT 'default_user',
      created_at INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS alerts (
      id TEXT PRIMARY KEY,
      asset_id TEXT NOT NULL,
      target_price REAL NOT NULL,
      condition TEXT NOT NULL,
      status TEXT NOT NULL DEFAULT 'WAITING',
      created_at INTEGER NOT NULL,
      updated_at INTEGER NOT NULL,
      triggered_at INTEGER,
      triggered_price REAL,
      note TEXT NOT NULL DEFAULT '',
      user_id TEXT NOT NULL DEFAULT 'default_user'
    );

    CREATE TABLE IF NOT EXISTS fcm_tokens (
      token TEXT PRIMARY KEY,
      user_id TEXT NOT NULL DEFAULT 'default_user',
      device_name TEXT,
      created_at INTEGER NOT NULL,
      updated_at INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS fcm_notification_history (
      id TEXT PRIMARY KEY,
      alert_id TEXT NOT NULL,
      user_id TEXT NOT NULL,
      title TEXT NOT NULL,
      body TEXT NOT NULL,
      target_price REAL NOT NULL,
      triggered_price REAL NOT NULL,
      tokens_count INTEGER NOT NULL,
      sent_at INTEGER NOT NULL,
      success INTEGER NOT NULL
    );

    CREATE INDEX IF NOT EXISTS idx_alerts_user_status ON alerts(user_id, status);
    CREATE INDEX IF NOT EXISTS idx_alerts_asset_status ON alerts(asset_id, status);
    CREATE INDEX IF NOT EXISTS idx_assets_user ON assets(user_id);
    CREATE INDEX IF NOT EXISTS idx_fcm_tokens_user ON fcm_tokens(user_id);
    CREATE INDEX IF NOT EXISTS idx_fcm_history_alert ON fcm_notification_history(alert_id);
  `);

  seedDefaultAssets(db);
  seedDefaultAlerts(db);

  return db;
}

function seedDefaultAssets(db: Database.Database) {
  const count = (db.prepare('SELECT COUNT(*) as cnt FROM assets').get() as { cnt: number }).cnt;
  if (count > 0) return;

  const insert = db.prepare(`
    INSERT OR IGNORE INTO assets (id, symbol, name, asset_type, exchange, market_data_symbol, user_id, created_at)
    VALUES (?, ?, ?, ?, ?, ?, 'default_user', ?)
  `);

  const now = Date.now();
  const defaultAssets = [
    { id: 'petr4', symbol: 'PETR4', name: 'Petrobras PN', asset_type: 'STOCKS', exchange: 'TradingView (B3)', market_data_symbol: 'PETR4.SA' },
    { id: 'vale3', symbol: 'VALE3', name: 'Vale ON', asset_type: 'STOCKS', exchange: 'TradingView (B3)', market_data_symbol: 'VALE3.SA' },
    { id: 'itub4', symbol: 'ITUB4', name: 'Itaú Unibanco', asset_type: 'STOCKS', exchange: 'TradingView (B3)', market_data_symbol: 'ITUB4.SA' },
    { id: 'aapl', symbol: 'AAPL', name: 'Apple Inc.', asset_type: 'STOCKS', exchange: 'TradingView', market_data_symbol: 'AAPL' },
    { id: 'nvda', symbol: 'NVDA', name: 'Nvidia Corp.', asset_type: 'STOCKS', exchange: 'TradingView', market_data_symbol: 'NVDA' },
    { id: 'tsla', symbol: 'TSLA', name: 'Tesla Inc.', asset_type: 'STOCKS', exchange: 'TradingView', market_data_symbol: 'TSLA' },
    { id: 'spy', symbol: 'SPY', name: 'SPDR S&P 500 ETF', asset_type: 'INDEX', exchange: 'TradingView', market_data_symbol: 'SPY' },
    { id: 'qqq', symbol: 'QQQ', name: 'Invesco QQQ', asset_type: 'INDEX', exchange: 'TradingView', market_data_symbol: 'QQQ' },
    { id: 'gold', symbol: 'Gold', name: 'Gold Futures (GC)', asset_type: 'COMMODITY', exchange: 'TradingView (COMEX)', market_data_symbol: 'GC=F' },
    { id: 'silver', symbol: 'Silver', name: 'Silver Futures (SI)', asset_type: 'COMMODITY', exchange: 'TradingView (COMEX)', market_data_symbol: 'SI=F' },
    { id: 'oil', symbol: 'Crude Oil', name: 'Crude Oil WTI', asset_type: 'COMMODITY', exchange: 'TradingView (NYMEX)', market_data_symbol: 'CL=F' },
    { id: 'eurusd', symbol: 'EUR/USD', name: 'Euro / US Dollar', asset_type: 'FOREX', exchange: 'TradingView (FX)', market_data_symbol: 'EURUSD=X' },
    { id: 'btc_usd', symbol: 'BTC/USD', name: 'Bitcoin', asset_type: 'CRYPTO', exchange: 'TradingView', market_data_symbol: 'BTCUSDT' },
    { id: 'eth_usd', symbol: 'ETH/USD', name: 'Ethereum', asset_type: 'CRYPTO', exchange: 'TradingView', market_data_symbol: 'ETHUSDT' },
    { id: 'sol_usd', symbol: 'SOL/USD', name: 'Solana', asset_type: 'CRYPTO', exchange: 'TradingView', market_data_symbol: 'SOLUSDT' },
    { id: 'xrp_usd', symbol: 'XRP/USD', name: 'XRP', asset_type: 'CRYPTO', exchange: 'TradingView', market_data_symbol: 'XRPUSDT' },
    { id: 'doge_usd', symbol: 'DOGE/USD', name: 'Dogecoin', asset_type: 'CRYPTO', exchange: 'TradingView', market_data_symbol: 'DOGEUSDT' }
  ];

  const transaction = db.transaction(() => {
    for (const a of defaultAssets) {
      insert.run(a.id, a.symbol, a.name, a.asset_type, a.exchange, a.market_data_symbol, now);
    }
  });

  transaction();
}

function seedDefaultAlerts(db: Database.Database) {
  const count = (db.prepare('SELECT COUNT(*) as cnt FROM alerts').get() as { cnt: number }).cnt;
  if (count > 0) return;

  const insert = db.prepare(`
    INSERT OR IGNORE INTO alerts (id, asset_id, target_price, condition, status, created_at, updated_at, triggered_at, triggered_price, note, user_id)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'default_user')
  `);

  const now = Date.now();
  const defaultAlerts = [
    {
      id: 'alert_btc_120k',
      asset_id: 'BTC/USD',
      target_price: 120000.0,
      condition: 'GREATER_OR_EQUAL',
      status: 'WAITING',
      created_at: now - 3600000 * 4,
      updated_at: now - 3600000 * 4,
      triggered_at: null,
      triggered_price: null,
      note: 'Bullish breakout target'
    },
    {
      id: 'alert_btc_110k',
      asset_id: 'BTC/USD',
      target_price: 110000.0,
      condition: 'LESS_OR_EQUAL',
      status: 'WAITING',
      created_at: now - 3600000 * 12,
      updated_at: now - 3600000 * 12,
      triggered_at: null,
      triggered_price: null,
      note: 'Dip buy support'
    },
    {
      id: 'alert_btc_130k',
      asset_id: 'BTC/USD',
      target_price: 130000.0,
      condition: 'GREATER_OR_EQUAL',
      status: 'WAITING',
      created_at: now - 3600000 * 24,
      updated_at: now - 3600000 * 24,
      triggered_at: null,
      triggered_price: null,
      note: 'ATH milestone target'
    },
    {
      id: 'alert_petr4_38',
      asset_id: 'PETR4',
      target_price: 38.0,
      condition: 'LESS_OR_EQUAL',
      status: 'WAITING',
      created_at: now - 3600000 * 10,
      updated_at: now - 3600000 * 10,
      triggered_at: null,
      triggered_price: null,
      note: 'B3 support level'
    },
    {
      id: 'alert_btc_115k_triggered',
      asset_id: 'BTC/USD',
      target_price: 115000.0,
      condition: 'GREATER_OR_EQUAL',
      status: 'TRIGGERED',
      created_at: now - 3600000 * 48,
      updated_at: now - 3600000 * 6,
      triggered_at: now - 3600000 * 6,
      triggered_price: 115023.0,
      note: 'Triggered at $115,023'
    },
    {
      id: 'alert_aapl_230_triggered',
      asset_id: 'AAPL',
      target_price: 230.0,
      condition: 'GREATER_OR_EQUAL',
      status: 'TRIGGERED',
      created_at: now - 3600000 * 36,
      updated_at: now - 3600000 * 14,
      triggered_at: now - 3600000 * 14,
      triggered_price: 231.45,
      note: 'Triggered at $231.45'
    }
  ];

  const transaction = db.transaction(() => {
    for (const a of defaultAlerts) {
      insert.run(
        a.id,
        a.asset_id,
        a.target_price,
        a.condition,
        a.status,
        a.created_at,
        a.updated_at,
        a.triggered_at,
        a.triggered_price,
        a.note
      );
    }
  });

  transaction();
}

export const defaultDb = createDatabase();
