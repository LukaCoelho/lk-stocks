import Database from 'better-sqlite3';
import { AssetEntity, AssetCategory } from '../types/index.js';

export class AssetRepository {
  constructor(private db: Database.Database) {}

  getAll(userId: string = 'default_user'): AssetEntity[] {
    return this.db
      .prepare('SELECT * FROM assets WHERE user_id = ? ORDER BY created_at ASC')
      .all(userId) as AssetEntity[];
  }

  getBySymbol(symbol: string, userId: string = 'default_user'): AssetEntity | undefined {
    return this.db
      .prepare('SELECT * FROM assets WHERE symbol = ? AND user_id = ?')
      .get(symbol, userId) as AssetEntity | undefined;
  }

  getById(id: string, userId: string = 'default_user'): AssetEntity | undefined {
    return this.db
      .prepare('SELECT * FROM assets WHERE id = ? AND user_id = ?')
      .get(id, userId) as AssetEntity | undefined;
  }

  create(asset: Omit<AssetEntity, 'created_at'> & { created_at?: number }): AssetEntity {
    const createdAt = asset.created_at || Date.now();
    const id = asset.id || asset.symbol.toLowerCase().replace(/[^a-z0-9]/g, '_');
    const stmt = this.db.prepare(`
      INSERT INTO assets (id, symbol, name, asset_type, exchange, market_data_symbol, user_id, created_at)
      VALUES (?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(symbol) DO UPDATE SET
        name = excluded.name,
        asset_type = excluded.asset_type,
        exchange = excluded.exchange,
        market_data_symbol = excluded.market_data_symbol
    `);
    stmt.run(
      id,
      asset.symbol,
      asset.name,
      asset.asset_type,
      asset.exchange,
      asset.market_data_symbol,
      asset.user_id || 'default_user',
      createdAt
    );

    return this.getBySymbol(asset.symbol, asset.user_id || 'default_user')!;
  }

  deleteBySymbol(symbol: string, userId: string = 'default_user'): boolean {
    const info = this.db
      .prepare('DELETE FROM assets WHERE symbol = ? AND user_id = ?')
      .run(symbol, userId);
    return info.changes > 0;
  }
}
