import Database from 'better-sqlite3';
import { FcmTokenEntity } from '../types/index.js';

export interface NotificationLogEntry {
  id: string;
  alert_id: string;
  user_id: string;
  title: string;
  body: string;
  target_price: number;
  triggered_price: number;
  tokens_count: number;
  sent_at: number;
  success: number;
}

export class FcmRepository {
  constructor(private db: Database.Database) {}

  public saveToken(token: string, userId: string = 'default_user', deviceName?: string): FcmTokenEntity {
    const now = Date.now();
    const stmt = this.db.prepare(`
      INSERT INTO fcm_tokens (token, user_id, device_name, created_at, updated_at)
      VALUES (?, ?, ?, ?, ?)
      ON CONFLICT(token) DO UPDATE SET
        user_id = excluded.user_id,
        device_name = COALESCE(excluded.device_name, fcm_tokens.device_name),
        updated_at = excluded.updated_at
    `);

    stmt.run(token, userId, deviceName || 'Android Device', now, now);

    return {
      token,
      user_id: userId,
      device_name: deviceName || 'Android Device',
      created_at: now,
      updated_at: now
    };
  }

  public getTokens(userId?: string): FcmTokenEntity[] {
    if (userId) {
      const stmt = this.db.prepare('SELECT * FROM fcm_tokens WHERE user_id = ? ORDER BY updated_at DESC');
      return stmt.all(userId) as FcmTokenEntity[];
    }
    const stmt = this.db.prepare('SELECT * FROM fcm_tokens ORDER BY updated_at DESC');
    return stmt.all() as FcmTokenEntity[];
  }

  public removeToken(token: string): boolean {
    const stmt = this.db.prepare('DELETE FROM fcm_tokens WHERE token = ?');
    const result = stmt.run(token);
    return result.changes > 0;
  }

  public logNotification(entry: NotificationLogEntry): void {
    const stmt = this.db.prepare(`
      INSERT INTO fcm_notification_history (
        id, alert_id, user_id, title, body, target_price, triggered_price, tokens_count, sent_at, success
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    `);
    stmt.run(
      entry.id,
      entry.alert_id,
      entry.user_id,
      entry.title,
      entry.body,
      entry.target_price,
      entry.triggered_price,
      entry.tokens_count,
      entry.sent_at,
      entry.success
    );
  }

  public getNotificationLogs(limit: number = 50): NotificationLogEntry[] {
    const stmt = this.db.prepare('SELECT * FROM fcm_notification_history ORDER BY sent_at DESC LIMIT ?');
    return stmt.all(limit) as NotificationLogEntry[];
  }
}
