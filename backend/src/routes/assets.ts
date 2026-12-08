import { Router, Request, Response } from 'express';
import { AssetRepository } from '../database/assetRepository.js';
import { CatalogService } from '../services/catalogService.js';

export function createAssetsRouter(assetRepo: AssetRepository, catalogService: CatalogService = new CatalogService()): Router {
  const router = Router();

  // GET /api/assets/search?q=PETR4&category=STOCK
  router.get('/search', async (req: Request, res: Response) => {
    try {
      const query = (req.query.q || req.query.query || '').toString();
      const category = req.query.category ? req.query.category.toString() : undefined;
      const results = await catalogService.search(query, category);
      res.json({ success: true, data: results });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // GET /api/assets
  router.get('/', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || (req.query.user_id as string) || 'default_user').toString();
      const assets = assetRepo.getAll(userId);
      res.json({ success: true, data: assets });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // GET /api/assets/:symbol
  router.get('/:symbol', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || (req.query.user_id as string) || 'default_user').toString();
      const symbol = Array.isArray(req.params.symbol) ? req.params.symbol[0] : req.params.symbol;
      const asset = assetRepo.getBySymbol(symbol, userId);
      if (!asset) {
        return res.status(404).json({ success: false, error: 'Asset not found' });
      }
      res.json({ success: true, data: asset });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // POST /api/assets
  router.post('/', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || req.body.user_id || 'default_user').toString();
      const { symbol, name, asset_type, exchange, market_data_symbol } = req.body;

      if (!symbol || !name || !asset_type) {
        return res.status(400).json({ success: false, error: 'symbol, name, and asset_type are required' });
      }

      const created = assetRepo.create({
        id: req.body.id || symbol.toLowerCase().replace(/[^a-z0-9]/g, '_'),
        symbol,
        name,
        asset_type,
        exchange: exchange || 'TradingView',
        market_data_symbol: market_data_symbol || symbol,
        user_id: userId
      });

      res.status(201).json({ success: true, data: created });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // DELETE /api/assets/:symbol
  router.delete('/:symbol', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || (req.query.user_id as string) || 'default_user').toString();
      const symbol = Array.isArray(req.params.symbol) ? req.params.symbol[0] : req.params.symbol;
      const deleted = assetRepo.deleteBySymbol(symbol, userId);
      if (!deleted) {
        return res.status(404).json({ success: false, error: 'Asset not found or already deleted' });
      }
      res.json({ success: true, message: `Asset ${symbol} deleted successfully` });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  return router;
}
