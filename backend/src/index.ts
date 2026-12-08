import { createApp } from './app.js';
import dotenv from 'dotenv';

dotenv.config();

const PORT = parseInt(process.env.PORT || '3000', 10);
const HOST = process.env.HOST || '0.0.0.0';

const context = createApp();

// Start Market Data polling and Alert Engine
context.marketDataService.start();
context.alertEngine.start();

const server = context.app.listen(PORT, HOST, () => {
  console.log(`🚀 LK Stocks Continuous Alert Backend running on http://${HOST}:${PORT}`);
  console.log(`📡 Endpoints:`);
  console.log(`   - GET  /api/health`);
  console.log(`   - GET  /api/assets`);
  console.log(`   - GET  /api/alerts`);
  console.log(`   - POST /api/alerts`);
  console.log(`   - PUT  /api/alerts/:id`);
  console.log(`   - DEL  /api/alerts/:id`);
  console.log(`   - GET  /api/prices`);
});

// Graceful shutdown
function shutdown() {
  console.log('\n🛑 Shutting down backend...');
  context.alertEngine.stop();
  context.marketDataService.stop();
  server.close(() => {
    console.log('✅ Server closed.');
    process.exit(0);
  });
}

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
