import Database from 'better-sqlite3';
import { AlertEntity, AlertStatus, AlertCondition, CreateAlertDto, UpdateAlertDto } from '../types/index.js';
import { randomUUID } from 'crypto';

export class AlertRepository {
  constructor(private db: Database.Database) {}

  getAll(userId: string = 'default_user', status?: AlertStatus, assetId?: string): AlertEntity[] {
    let query = 'SELECT * FROM alerts WHERE user_id = ?';
    const params: any[] = [userId];

    if (status) {
      query += ' AND status = ?';
      params.push(status);
    }

    if (assetId) {
      query += ' AND (asset_id = ? OR asset_id LIKE ?)';
      params.push(assetId, `%${assetId}%`);
    }

    query += ' ORDER BY created_at DESC';
    return this.db.prepare(query).all(...params) as AlertEntity[];
  }

  getById(id: string, userId: string = 'default_user'): AlertEntity | undefined {
    return this.db
      .prepare('SELECT * FROM alerts WHERE id = ? AND user_id = ?')
      .get(id, userId) as AlertEntity | undefined;
  }

  getAlertById(id: string): AlertEntity | undefined {
    return this.db
      .prepare('SELECT * FROM alerts WHERE id = ?')
      .get(id) as AlertEntity | undefined;
  }

  getWaitingAlerts(userId?: string): AlertEntity[] {
    if (userId) {
      return this.db
        .prepare("SELECT * FROM alerts WHERE status = 'WAITING' AND user_id = ?")
        .all(userId) as AlertEntity[];
    }
    return this.db
      .prepare("SELECT * FROM alerts WHERE status = 'WAITING'")
      .all() as AlertEntity[];
  }

  create(dto: CreateAlertDto): AlertEntity {
    const now = Date.now();
    const id = randomUUID();
    const userId = dto.user_id || 'default_user';
    const note = dto.note || '';

    const stmt = this.db.prepare(`
      INSERT INTO alerts (id, asset_id, target_price, condition, status, created_at, updated_at, triggered_at, triggered_price, note, user_id)
      VALUES (?, ?, ?, ?, 'WAITING', ?, ?, NULL, NULL, ?, ?)
    `);

    stmt.run(id, dto.asset_id, dto.target_price, dto.condition, now, now, note, userId);

    return this.getById(id, userId)!;
  }

  update(id: string, dto: UpdateAlertDto, userId: string = 'default_user'): AlertEntity | undefined {
    const existing = this.getById(id, userId);
    if (!existing) return undefined;

    const now = Date.now();
    const targetPrice = dto.target_price !== undefined ? dto.target_price : existing.target_price;
    const condition = dto.condition !== undefined ? dto.condition : existing.condition;
    const status = dto.status !== undefined ? dto.status : existing.status;
    const note = dto.note !== undefined ? dto.note : existing.note;

    let triggeredAt = existing.triggered_at;
    let triggeredPrice = existing.triggered_price;

    // Reset trigger details if status changed back to WAITING
    if (dto.status === 'WAITING' && existing.status !== 'WAITING') {
      triggeredAt = null;
      triggeredPrice = null;
    }

    const stmt = this.db.prepare(`
      UPDATE alerts
      SET target_price = ?, condition = ?, status = ?, note = ?, updated_at = ?, triggered_at = ?, triggered_price = ?
      WHERE id = ? AND user_id = ?
    `);

    stmt.run(targetPrice, condition, status, note, now, triggeredAt, triggeredPrice, id, userId);

    return this.getById(id, userId);
  }

  delete(id: string, userId: string = 'default_user'): boolean {
    const info = this.db.prepare('DELETE FROM alerts WHERE id = ? AND user_id = ?').run(id, userId);
    return info.changes > 0;
  }

  deleteForAsset(assetSymbol: string, userId: string = 'default_user'): number {
    const info = this.db
      .prepare('DELETE FROM alerts WHERE (asset_id = ? OR asset_id LIKE ?) AND user_id = ?')
      .run(assetSymbol, `%${assetSymbol}%`, userId);
    return info.changes;
  }

  /**
   * ATOMIC TRIGGER EXECUTION:
   * Protects against duplicate triggers using a single atomic SQL UPDATE.
   * Only transitions from 'WAITING' -> 'TRIGGERED' if status was still 'WAITING'.
   * If multiple price ticks arrive simultaneously, exactly ONE update succeeds.
   */
  atomicTriggerAlert(id: string, triggeredPrice: number): AlertEntity | null {
    const now = Date.now();
    const stmt = this.db.prepare(`
      UPDATE alerts
      SET status = 'TRIGGERED',
          triggered_at = ?,
          triggered_price = ?,
          updated_at = ?
      WHERE id = ? AND status = 'WAITING'
    `);

    const result = stmt.run(now, triggeredPrice, now, id);
    if (result.changes === 1) {
      return this.db.prepare('SELECT * FROM alerts WHERE id = ?').get(id) as AlertEntity;
    }
    return null;
  }

  getWaitingAlertsForAsset(assetSymbol: string): AlertEntity[] {
    const cleanSymbol = assetSymbol.replace('/USD', '').replace('/', '').trim().toUpperCase();
    const allWaiting = this.db
      .prepare("SELECT * FROM alerts WHERE status = 'WAITING'")
      .all() as AlertEntity[];

    return allWaiting.filter((alert) => {
      const cleanAlert = alert.asset_id.replace('/USD', '').replace('/', '').trim().toUpperCase();
      return cleanAlert === cleanSymbol || alert.asset_id.toUpperCase() === assetSymbol.toUpperCase();
    });
  }

  resetToDefaults(userId: string = 'default_user'): void {
    this.db.prepare('DELETE FROM alerts WHERE user_id = ?').run(userId);
    const now = Date.now();
    const insert = this.db.prepare(`
      INSERT INTO alerts (id, asset_id, target_price, condition, status, created_at, updated_at, triggered_at, triggered_price, note, user_id)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `);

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

    const tx = this.db.transaction(() => {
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
          a.note,
          userId
        );
      }
    });

    tx();
  }
}
