import express, { Express } from 'express';
import cors from 'cors';
import fs from 'fs';
import path from 'path';
import { createDatabase } from './database/db.js';
import { AssetRepository } from './database/assetRepository.js';
import { AlertRepository } from './database/alertRepository.js';
import { FcmRepository } from './database/fcmRepository.js';
import { MarketDataService } from './services/marketDataService.js';
import { AlertEngine } from './services/alertEngine.js';
import { FcmService } from './services/fcmService.js';
import { CatalogService } from './services/catalogService.js';
import { createAssetsRouter } from './routes/assets.js';
import { createAlertsRouter } from './routes/alerts.js';
import { createPricesRouter } from './routes/prices.js';
import { createFcmRouter } from './routes/fcm.js';

export interface AppContext {
  app: Express;
  db: ReturnType<typeof createDatabase>;
  assetRepo: AssetRepository;
  alertRepo: AlertRepository;
  fcmRepo: FcmRepository;
  fcmService: FcmService;
  marketDataService: MarketDataService;
  alertEngine: AlertEngine;
  catalogService: CatalogService;
}

export function createApp(dbPath?: string): AppContext {
  const app = express();
  app.use(cors());
  app.use(express.json());

  const db = createDatabase(dbPath);
  const assetRepo = new AssetRepository(db);
  const alertRepo = new AlertRepository(db);
  const fcmRepo = new FcmRepository(db);
  const fcmService = new FcmService(fcmRepo);
  const catalogService = new CatalogService();
  const marketDataService = new MarketDataService();
  const alertEngine = new AlertEngine(alertRepo, marketDataService, fcmService);

  // Health check
  app.get('/api/health', (_req, res) => {
    res.json({
      status: 'ok',
      service: 'lk-stocks-backend',
      fcm: {
        registeredTokensCount: fcmRepo.getTokens().length
      },
      timestamp: Date.now(),
      uptime: process.uptime()
    });
  });

  // REST Routers
  app.use('/api/assets', createAssetsRouter(assetRepo, catalogService));
  app.use('/api/alerts', createAlertsRouter(alertRepo));
  app.use('/api/prices', createPricesRouter(marketDataService));
  app.use('/api/fcm', createFcmRouter(fcmRepo, fcmService, alertEngine, alertRepo));
  app.use('/api/device', createFcmRouter(fcmRepo, fcmService, alertEngine, alertRepo));

  // Legacy root routes mapping for flexibility
  app.use('/assets', createAssetsRouter(assetRepo, catalogService));
  app.use('/alerts', createAlertsRouter(alertRepo));
  app.use('/prices', createPricesRouter(marketDataService));
  app.use('/fcm', createFcmRouter(fcmRepo, fcmService, alertEngine, alertRepo));

  // Direct APK Download routes
  const apkPath = path.resolve(process.cwd(), 'LKStocks.apk');
  const fallbackApkPath = path.resolve(process.cwd(), 'backend', 'LKStocks.apk');
  const rootApkPath = path.resolve(process.cwd(), '..', 'LKStocks.apk');

  const serveApk = (_req: any, res: any) => {
    if (fs.existsSync(apkPath)) {
      return res.download(apkPath, 'LKStocks.apk');
    } else if (fs.existsSync(fallbackApkPath)) {
      return res.download(fallbackApkPath, 'LKStocks.apk');
    } else if (fs.existsSync(rootApkPath)) {
      return res.download(rootApkPath, 'LKStocks.apk');
    } else {
      res.status(404).send('APK file not found on server.');
    }
  };

  app.get('/download/apk', serveApk);
  app.get('/LKStocks.apk', serveApk);
  app.get('/apk', serveApk);
  app.get('/', (_req, res) => {
    res.send(`
      <!DOCTYPE html>
      <html>
        <head>
          <title>LK Stocks — Android APK Download</title>
          <meta name="viewport" content="width=device-width, initial-scale=1">
          <style>
            body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; background: #0b0e14; color: #ffffff; display: flex; align-items: center; justify-content: center; min-height: 100vh; margin: 0; padding: 20px; text-align: center; }
            .card { background: #151922; border: 1px solid #232b3b; border-radius: 20px; padding: 40px 30px; max-width: 420px; width: 100%; box-shadow: 0 12px 30px rgba(0,0,0,0.5); }
            h1 { font-size: 24px; margin-bottom: 8px; color: #4e95ff; }
            p { color: #8e9bb2; font-size: 14px; line-height: 1.5; margin-bottom: 25px; }
            .btn { display: inline-block; background: #2563eb; color: #ffffff; text-decoration: none; font-weight: 600; padding: 14px 28px; border-radius: 12px; font-size: 16px; transition: background 0.2s; box-shadow: 0 4px 14px rgba(37,99,235,0.4); }
            .btn:hover { background: #1d4ed8; }
            .status { margin-top: 20px; font-size: 12px; color: #10b981; }
          </style>
        </head>
        <body>
          <div class="card">
            <h1>LK Stocks Alerting</h1>
            <p>Real-time crypto and stock price monitoring with closed-app push notifications.</p>
            <a href="/download/apk" class="btn">📲 Download APK</a>
            <div class="status">● Backend Server & Alert Engine Active</div>
          </div>
        </body>
      </html>
    `);
  });

  return {
    app,
    db,
    assetRepo,
    alertRepo,
    fcmRepo,
    fcmService,
    marketDataService,
    alertEngine,
    catalogService
  };
}
