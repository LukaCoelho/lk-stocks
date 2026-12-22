import { EventEmitter } from 'events';
import WebSocket from 'ws';
import { PriceQuote } from '../types/index.js';

export interface MarketPriceUpdate {
  symbol: string; // e.g. BTC/USD, PETR4, AAPL
  price: number;
  quote: PriceQuote;
}

export class MarketDataService extends EventEmitter {
  private latestQuotes: Map<string, PriceQuote> = new Map();
  private trackedTickers: Map<string, string> = new Map(); // symbol -> query (e.g. 'B3SA3' -> 'B3SA3.SA')
  private wsClients: Map<string, WebSocket> = new Map();
  private pollingTimer: NodeJS.Timeout | null = null;
  private isRunning: boolean = false;

  constructor() {
    super();
    this.seedInitialQuotes();
    this.seedTrackedTickers();
  }

  private seedTrackedTickers() {
    const defaultTickers: Array<[string, string]> = [
      ['AAPL', 'AAPL'],
      ['MSFT', 'MSFT'],
      ['NVDA', 'NVDA'],
      ['AMZN', 'AMZN'],
      ['GOOGL', 'GOOGL'],
      ['META', 'META'],
      ['TSLA', 'TSLA'],
      ['SPY', 'SPY'],
      ['QQQ', 'QQQ'],
      ['PETR4', 'PETR4.SA'],
      ['VALE3', 'VALE3.SA'],
      ['ITUB4', 'ITUB4.SA'],
      ['B3SA3', 'B3SA3.SA'],
      ['BBAS3', 'BBAS3.SA'],
      ['ABEV3', 'ABEV3.SA'],
      ['WEGE3', 'WEGE3.SA'],
      ['RENT3', 'RENT3.SA'],
      ['MGLU3', 'MGLU3.SA'],
      ['BOVA11', 'BOVA11.SA'],
      ['Gold', 'GC=F'],
      ['Silver', 'SI=F'],
      ['Crude Oil', 'CL=F'],
      ['EUR/USD', 'EURUSD=X']
    ];
    for (const [sym, q] of defaultTickers) {
      this.trackedTickers.set(sym, q);
    }
  }

  public registerTrackedAsset(symbol: string, marketDataSymbol?: string): void {
    const cleanSym = symbol.trim().toUpperCase();
    if (!this.trackedTickers.has(cleanSym)) {
      const query = marketDataSymbol || (
        cleanSym.endsWith('3') || cleanSym.endsWith('4') || cleanSym.endsWith('11') || cleanSym.endsWith('6')
          ? `${cleanSym}.SA`
          : cleanSym
      );
      this.trackedTickers.set(cleanSym, query);
      this.fetchYahooQuote(cleanSym, query);
    }
  }

  private seedInitialQuotes() {
    const baselines: Array<[string, string, number]> = [
      ['BTC/USD', 'TradingView', 116500.0],
      ['ETH/USD', 'TradingView', 3450.0],
      ['SOL/USD', 'TradingView', 215.0],
      ['XRP/USD', 'TradingView', 2.85],
      ['DOGE/USD', 'TradingView', 0.28],
      ['PETR4', 'TradingView (B3)', 38.85],
      ['VALE3', 'TradingView (B3)', 61.2],
      ['ITUB4', 'TradingView (B3)', 35.4],
      ['AAPL', 'TradingView', 232.5],
      ['NVDA', 'TradingView', 138.2],
      ['TSLA', 'TradingView', 248.5],
      ['SPY', 'TradingView', 592.3],
      ['QQQ', 'TradingView', 512.8],
      ['Gold', 'TradingView (COMEX)', 2915.0],
      ['Silver', 'TradingView (COMEX)', 32.8],
      ['Crude Oil', 'TradingView (NYMEX)', 71.5],
      ['EUR/USD', 'TradingView (FX)', 1.045]
    ];

    const now = Date.now();
    for (const [sym, ex, pr] of baselines) {
      this.latestQuotes.set(sym, {
        asset: sym,
        exchange: ex,
        currentPrice: pr,
        change24hAmount: 0.0,
        change24hPercent: 0.0,
        high24h: pr * 1.02,
        low24h: pr * 0.98,
        volume24h: 'Active',
        lastUpdated: now
      });
    }
  }

  public start(): void {
    if (this.isRunning) return;
    this.isRunning = true;
    console.log('[MarketDataService] Starting market data collectors...');

    this.connectCryptoWebSockets();
    this.pollAllMarkets();
    this.pollingTimer = setInterval(() => {
      this.pollAllMarkets();
    }, 5000);
  }

  public stop(): void {
    this.isRunning = false;
    if (this.pollingTimer) {
      clearInterval(this.pollingTimer);
      this.pollingTimer = null;
    }
    for (const ws of this.wsClients.values()) {
      try {
        ws.close();
      } catch (e) {}
    }
    this.wsClients.clear();
    console.log('[MarketDataService] Stopped market data collectors.');
  }

  public getLatestQuote(symbol: string): PriceQuote | undefined {
    return this.latestQuotes.get(symbol);
  }

  public getAllQuotes(): Record<string, PriceQuote> {
    const res: Record<string, PriceQuote> = {};
    for (const [k, v] of this.latestQuotes.entries()) {
      res[k] = v;
    }
    return res;
  }

  public injectPrice(symbol: string, price: number, exchange: string = 'TradingView'): PriceQuote {
    const existing = this.latestQuotes.get(symbol);
    const now = Date.now();
    const prevPrice = existing ? existing.currentPrice : price;
    const changeAmt = price - prevPrice;
    const changePct = prevPrice > 0 ? (changeAmt / prevPrice) * 100 : 0;

    const quote: PriceQuote = {
      asset: symbol,
      exchange: exchange,
      currentPrice: price,
      change24hAmount: existing ? existing.change24hAmount + changeAmt : changeAmt,
      change24hPercent: existing ? existing.change24hPercent + changePct : changePct,
      high24h: existing ? Math.max(existing.high24h, price) : price * 1.02,
      low24h: existing ? Math.min(existing.low24h, price) : price * 0.98,
      volume24h: existing?.volume24h || 'Active',
      lastUpdated: now
    };

    this.latestQuotes.set(symbol, quote);
    this.emit('price', { symbol, price, quote } as MarketPriceUpdate);
    return quote;
  }

  private connectCryptoWebSockets(): void {
    const cryptoPairs = [
      { sym: 'BTC/USD', stream: 'btcusdt@ticker' },
      { sym: 'ETH/USD', stream: 'ethusdt@ticker' },
      { sym: 'SOL/USD', stream: 'solusdt@ticker' },
      { sym: 'XRP/USD', stream: 'xrpusdt@ticker' },
      { sym: 'DOGE/USD', stream: 'dogeusdt@ticker' }
    ];

    for (const { sym, stream } of cryptoPairs) {
      try {
        const wsUrl = `wss://stream.binance.com:9443/ws/${stream}`;
        const ws = new WebSocket(wsUrl);

        ws.on('message', (data: WebSocket.RawData) => {
          try {
            const raw = JSON.parse(data.toString());
            // Binance 24hr ticker stream format: c = current price, p = price change, P = percent change, h = high, l = low, v = volume
            if (raw.c) {
              const currentPrice = parseFloat(raw.c);
              const changeAmount = parseFloat(raw.p || '0');
              const changePercent = parseFloat(raw.P || '0');
              const high24h = parseFloat(raw.h || (currentPrice * 1.02).toString());
              const low24h = parseFloat(raw.l || (currentPrice * 0.98).toString());
              const volume = parseFloat(raw.v || '0');

              const quote: PriceQuote = {
                asset: sym,
                exchange: 'TradingView',
                currentPrice,
                change24hAmount: changeAmount,
                change24hPercent: changePercent,
                high24h,
                low24h,
                volume24h: `${volume.toLocaleString('en-US', { maximumFractionDigits: 0 })} ${sym.split('/')[0]}`,
                lastUpdated: Date.now()
              };

              this.latestQuotes.set(sym, quote);
              this.emit('price', { symbol: sym, price: currentPrice, quote } as MarketPriceUpdate);
            }
          } catch (err) {
            // Ignore parse errors on ping/pong
          }
        });

        ws.on('error', () => {
          // Reconnect handled on close
        });

        ws.on('close', () => {
          if (this.isRunning) {
            setTimeout(() => this.connectCryptoWebSockets(), 5000);
          }
        });

        this.wsClients.set(sym, ws);
      } catch (e) {
        console.warn(`[MarketDataService] Failed to establish WS for ${sym}`, e);
      }
    }
  }

  private async pollAllMarkets(): Promise<void> {
    const yahooTickers: Array<{ sym: string; query: string }> = [];
    for (const [sym, query] of this.trackedTickers.entries()) {
      yahooTickers.push({ sym, query });
    }

    await Promise.allSettled([
      this.pollBinanceRest(),
      this.pollYahooFinance(yahooTickers),
      this.pollBrapi()
    ]);
  }

  public async fetchYahooQuote(sym: string, query: string): Promise<PriceQuote | null> {
    try {
      const url = `https://query1.finance.yahoo.com/v8/finance/chart/${encodeURIComponent(query)}?interval=1m&range=1d`;
      const res = await fetch(url, {
        headers: { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)' }
      });
      if (!res.ok) return null;
      const json: any = await res.json();
      const meta = json?.chart?.result?.[0]?.meta;
      if (!meta) return null;

      const currentPrice = meta.regularMarketPrice ?? meta.previousClose;
      const prevClose = meta.chartPreviousClose ?? meta.previousClose ?? currentPrice;
      const changeAmount = currentPrice - prevClose;
      const changePercent = prevClose > 0 ? (changeAmount / prevClose) * 100 : 0;
      const high = meta.regularMarketDayHigh ?? (currentPrice * 1.01);
      const low = meta.regularMarketDayLow ?? (currentPrice * 0.99);

      const exchangeLabel = sym.includes('.SA') || query.includes('.SA') || ['PETR4', 'VALE3', 'ITUB4', 'B3SA3', 'BBAS3', 'ABEV3', 'WEGE3', 'RENT3', 'MGLU3', 'BOVA11'].includes(sym)
        ? 'TradingView (B3)'
        : ['Gold', 'Silver'].includes(sym)
        ? 'TradingView (COMEX)'
        : sym === 'Crude Oil'
        ? 'TradingView (NYMEX)'
        : sym === 'EUR/USD'
        ? 'TradingView (FX)'
        : 'TradingView';

      const quote: PriceQuote = {
        asset: sym,
        exchange: exchangeLabel,
        currentPrice,
        change24hAmount: changeAmount,
        change24hPercent: changePercent,
        high24h: high,
        low24h: low,
        volume24h: 'Active',
        lastUpdated: Date.now()
      };

      this.latestQuotes.set(sym, quote);
      this.emit('price', { symbol: sym, price: currentPrice, quote } as MarketPriceUpdate);
      return quote;
    } catch (e) {
      return null;
    }
  }

  private async pollBinanceRest(): Promise<void> {
    // REST fallback for the same crypto pairs the WebSocket streams cover,
    // so prices keep moving if a socket drops.
    const cryptoPairs = [
      { sym: 'BTC/USD', binance: 'BTCUSDT' },
      { sym: 'ETH/USD', binance: 'ETHUSDT' },
      { sym: 'SOL/USD', binance: 'SOLUSDT' },
      { sym: 'XRP/USD', binance: 'XRPUSDT' },
      { sym: 'DOGE/USD', binance: 'DOGEUSDT' }
    ];
    for (const { sym, binance } of cryptoPairs) {
      try {
        const url = `https://api.binance.com/api/v3/ticker/24hr?symbol=${binance}`;
        const res = await fetch(url, {
          headers: { 'User-Agent': 'LK-Stocks-Backend/1.0' }
        });
        if (!res.ok) continue;
        const json: any = await res.json();
        const currentPrice = parseFloat(json?.lastPrice || '0');
        if (!currentPrice) continue;
        const volume = parseFloat(json?.volume || '0');
        const quote: PriceQuote = {
          asset: sym,
          exchange: 'TradingView',
          currentPrice,
          change24hAmount: parseFloat(json?.priceChange || '0'),
          change24hPercent: parseFloat(json?.priceChangePercent || '0'),
          high24h: parseFloat(json?.highPrice || (currentPrice * 1.02).toString()),
          low24h: parseFloat(json?.lowPrice || (currentPrice * 0.98).toString()),
          volume24h: `${volume.toLocaleString('en-US', { maximumFractionDigits: 0 })} ${sym.split('/')[0]}`,
          lastUpdated: Date.now()
        };

        this.latestQuotes.set(sym, quote);
        this.emit('price', { symbol: sym, price: currentPrice, quote } as MarketPriceUpdate);
      } catch (e) {
        // Ignore: the WebSocket stream is the primary source.
      }
    }
  }

  private async pollYahooFinance(tickers: Array<{ sym: string; query: string }>): Promise<void> {
    for (const { sym, query } of tickers) {
      await this.fetchYahooQuote(sym, query);
    }
  }

  private async pollBrapi(): Promise<void> {
    const brapiTickers = ['PETR4', 'VALE3', 'ITUB4'];
    for (const ticker of brapiTickers) {
      try {
        const url = `https://brapi.dev/api/quote/${ticker}`;
        const res = await fetch(url, {
          headers: { 'User-Agent': 'LK-Stocks-Backend/1.0' }
        });
        if (!res.ok) continue;
        const json: any = await res.json();
        const item = json?.results?.[0];
        if (item && item.regularMarketPrice) {
          const currentPrice = item.regularMarketPrice;
          const quote: PriceQuote = {
            asset: ticker,
            exchange: 'TradingView (B3)',
            currentPrice,
            change24hAmount: item.regularMarketChange || 0,
            change24hPercent: item.regularMarketChangePercent || 0,
            high24h: item.regularMarketDayHigh || currentPrice * 1.02,
            low24h: item.regularMarketDayLow || currentPrice * 0.98,
            volume24h: `${(item.regularMarketVolume || 0).toLocaleString('en-US')} vol`,
            lastUpdated: Date.now()
          };

          this.latestQuotes.set(ticker, quote);
          this.emit('price', { symbol: ticker, price: currentPrice, quote } as MarketPriceUpdate);
        }
      } catch (e) {
        // Ignore
      }
    }
  }
}
