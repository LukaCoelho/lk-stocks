import { Router, Request, Response } from 'express';
import { MarketDataService } from '../services/marketDataService.js';

export function createPricesRouter(marketDataService: MarketDataService): Router {
  const router = Router();

  // GET /api/prices
  router.get('/', (_req: Request, res: Response) => {
    try {
      const quotes = marketDataService.getAllQuotes();
      res.json({ success: true, data: quotes });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // GET /api/prices/:symbol
  router.get('/:symbol', (req: Request, res: Response) => {
    try {
      const symbol = Array.isArray(req.params.symbol) ? req.params.symbol[0] : req.params.symbol;
      const rawSymbol = decodeURIComponent(symbol);
      const quote = marketDataService.getLatestQuote(rawSymbol);
      if (!quote) {
        return res.status(404).json({ success: false, error: `Quote for ${rawSymbol} not found` });
      }
      res.json({ success: true, data: quote });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  // POST /api/prices/mock - Used for testing price triggers deterministically
  router.post('/mock', (req: Request, res: Response) => {
    try {
      const { symbol, price, exchange } = req.body;
      if (!symbol || price === undefined) {
        return res.status(400).json({ success: false, error: 'symbol and price are required' });
      }
      const quote = marketDataService.injectPrice(symbol, Number(price), exchange);
      res.json({ success: true, message: `Price injected for ${symbol}`, data: quote });
    } catch (err: any) {
      res.status(500).json({ success: false, error: err.message });
    }
  });

  return router;
}
