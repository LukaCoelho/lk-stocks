import { Router, Request, Response } from 'express';
import { AlertRepository } from '../database/alertRepository.js';
import { AlertStatus, AlertCondition } from '../types/index.js';

export function createAlertsRouter(alertRepo: AlertRepository): Router {
  const router = Router();

  // GET /api/alerts
  router.get('/', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || (req.query.user_id as string) || 'default_user').toString();
      const status = req.query.status as AlertStatus | undefined;
      const assetId = req.query.asset as string | undefined;

      const alerts = alertRepo.getAll(userId, status, assetId);
      res.json({ success: true, data: alerts });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // GET /api/alerts/:id
  router.get('/:id', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || (req.query.user_id as string) || 'default_user').toString();
      const id = Array.isArray(req.params.id) ? req.params.id[0] : req.params.id;
      const alert = alertRepo.getById(id, userId);
      if (!alert) {
        return res.status(404).json({ success: false, error: 'Alert not found' });
      }
      res.json({ success: true, data: alert });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // POST /api/alerts
  router.post('/', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || req.body.user_id || 'default_user').toString();
      const { asset_id, target_price, condition, note } = req.body;

      if (!asset_id || target_price === undefined || !condition) {
        return res.status(400).json({
          success: false,
          error: 'asset_id, target_price, and condition are required'
        });
      }

      if (!['GREATER_OR_EQUAL', 'LESS_OR_EQUAL'].includes(condition)) {
        return res.status(400).json({
          success: false,
          error: 'condition must be GREATER_OR_EQUAL or LESS_OR_EQUAL'
        });
      }

      const created = alertRepo.create({
        asset_id,
        target_price: Number(target_price),
        condition: condition as AlertCondition,
        note: note || '',
        user_id: userId
      });

      res.status(201).json({ success: true, data: created });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // PUT /api/alerts/:id
  router.put('/:id', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || req.body.user_id || 'default_user').toString();
      const id = Array.isArray(req.params.id) ? req.params.id[0] : req.params.id;
      const { target_price, condition, status, note } = req.body;

      const updated = alertRepo.update(
        id,
        {
          target_price: target_price !== undefined ? Number(target_price) : undefined,
          condition,
          status,
          note
        },
        userId
      );

      if (!updated) {
        return res.status(404).json({ success: false, error: 'Alert not found' });
      }

      res.json({ success: true, data: updated });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // DELETE /api/alerts/:id
  router.delete('/:id', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || (req.query.user_id as string) || 'default_user').toString();
      const id = Array.isArray(req.params.id) ? req.params.id[0] : req.params.id;
      const deleted = alertRepo.delete(id, userId);
      if (!deleted) {
        return res.status(404).json({ success: false, error: 'Alert not found or already deleted' });
      }
      res.json({ success: true, message: 'Alert deleted successfully' });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // DELETE /api/alerts/asset/:symbol
  router.delete('/asset/:symbol', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || (req.query.user_id as string) || 'default_user').toString();
      const symbol = Array.isArray(req.params.symbol) ? req.params.symbol[0] : req.params.symbol;
      const count = alertRepo.deleteForAsset(symbol, userId);
      res.json({ success: true, message: `Deleted ${count} alerts for asset ${symbol}` });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // POST /api/alerts/reset
  router.post('/reset', (req: Request, res: Response) => {
    try {
      const userId = ((req.headers['x-user-id'] as string) || req.body.user_id || 'default_user').toString();
      alertRepo.resetToDefaults(userId);
      const alerts = alertRepo.getAll(userId);
      res.json({ success: true, message: 'Reset alerts to defaults', data: alerts });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  return router;
}
