import { Router } from 'express';
import { FcmRepository } from '../database/fcmRepository.js';
import { FcmService } from '../services/fcmService.js';
import { AlertEngine } from '../services/alertEngine.js';
import { AlertRepository } from '../database/alertRepository.js';

export function createFcmRouter(
  fcmRepo: FcmRepository,
  fcmService: FcmService,
  alertEngine: AlertEngine,
  alertRepo: AlertRepository
): Router {
  const router = Router();

  // Register device FCM token
  router.post('/token', (req, res) => {
    try {
      const { token, userId, deviceName } = req.body;
      const effectiveUserId = (req.headers['x-user-id'] as string) || userId || 'default_user';

      if (!token || typeof token !== 'string') {
        res.status(400).json({ success: false, error: 'Valid FCM token string is required' });
        return;
      }

      const entity = fcmRepo.saveToken(token.trim(), effectiveUserId, deviceName);
      console.log(`[FcmRouter] Registered FCM token for user ${effectiveUserId}: ${token.substring(0, 15)}...`);
      res.status(200).json({ success: true, data: entity });
    } catch (err: any) {
      console.error('[FcmRouter] Error registering token:', err);
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // Get active tokens for user
  router.get('/tokens', (req, res) => {
    try {
      const userId = (req.headers['x-user-id'] as string) || (req.query.userId as string);
      const tokens = fcmRepo.getTokens(userId);
      res.json({ success: true, data: tokens });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // Unregister token
  router.delete('/token/:token', (req, res) => {
    try {
      const { token } = req.params;
      const success = fcmRepo.removeToken(token);
      res.json({ success });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // Direct test push notification endpoint
  router.post('/test', async (req, res) => {
    try {
      const { token, assetId, targetPrice, triggeredPrice } = req.body;
      const result = await fcmService.sendTestNotification(
        token,
        assetId || 'BTC/USD',
        targetPrice || 120000,
        triggeredPrice || 120005
      );
      res.json({ success: true, data: result });
    } catch (err: any) {
      console.error('[FcmRouter] Error sending test notification:', err);
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // Get notification dispatch history
  router.get('/logs', (req, res) => {
    try {
      const logs = fcmRepo.getNotificationLogs();
      res.json({ success: true, data: logs });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // Safe development test trigger: Simulate alert reached target price
  // Flows through AlertEngine -> DB atomic transition -> FCM notification -> Android
  router.post('/test-trigger', async (req, res) => {
    try {
      const { alertId, assetId, simulatedPrice } = req.body;
      let targetAlertId = alertId;

      if (!targetAlertId && assetId) {
        const waiting = alertRepo.getWaitingAlertsForAsset(assetId);
        if (waiting.length > 0) {
          targetAlertId = waiting[0].id;
        }
      }

      if (!targetAlertId) {
        // Fallback: pick any WAITING alert
        const allWaiting = alertRepo.getWaitingAlerts();
        if (allWaiting.length > 0) {
          targetAlertId = allWaiting[0].id;
        } else {
          res.status(404).json({ success: false, error: 'No WAITING alert available to trigger' });
          return;
        }
      }

      const triggered = await alertEngine.triggerTestAlert(targetAlertId, simulatedPrice);
      if (!triggered) {
        res.status(400).json({
          success: false,
          error: `Alert ${targetAlertId} could not be triggered (it may already be TRIGGERED or DISABLED)`
        });
        return;
      }

      res.json({
        success: true,
        message: `Alert ${triggered.id} successfully triggered via backend test mode`,
        data: triggered
      });
    } catch (err: any) {
      console.error('[FcmRouter] Error in test-trigger:', err);
      res.status(500).json({ success: false, error: err.message });
    }
  });

  return router;
}
