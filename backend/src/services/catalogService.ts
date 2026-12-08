export interface CatalogInstrument {
  symbol: string;
  name: string;
  exchange: string;
  category: 'STOCK' | 'CRYPTO' | 'ETF' | 'INDEX' | 'COMMODITY' | 'FOREX';
  marketDataSymbol: string;
  currencySymbol: string;
  precision: number;
}

export class CatalogService {
  private static userAgent = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36';

  /**
   * Search instrument catalog across TradingView and Yahoo Finance
   */
  public async search(query: string, categoryFilter?: string): Promise<CatalogInstrument[]> {
    if (!query || query.trim().length < 1) {
      return this.getDefaultPopularInstruments();
    }

    const cleanQuery = query.trim();
    const results: CatalogInstrument[] = [];
    const seen = new Set<string>();

    // 1. Try TradingView Symbol Search
    try {
      const tvResults = await this.searchTradingView(cleanQuery);
      for (const item of tvResults) {
        if (!seen.has(item.symbol)) {
          seen.add(item.symbol);
          results.push(item);
        }
      }
    } catch (e: any) {
      console.warn('[CatalogService] TradingView search error:', e.message);
    }

    // 2. Try Yahoo Finance Search as complementary/fallback provider
    try {
      const yahooResults = await this.searchYahoo(cleanQuery);
      for (const item of yahooResults) {
        if (!seen.has(item.symbol)) {
          seen.add(item.symbol);
          results.push(item);
        }
      }
    } catch (e: any) {
      console.warn('[CatalogService] Yahoo search error:', e.message);
    }

    // 3. Fallback matching against default popular instruments if few results
    if (results.length === 0) {
      const defaults = this.getDefaultPopularInstruments().filter(item =>
        item.symbol.toLowerCase().includes(cleanQuery.toLowerCase()) ||
        item.name.toLowerCase().includes(cleanQuery.toLowerCase())
      );
      return defaults;
    }

    // Filter by category if specified
    if (categoryFilter) {
      const upperCategory = categoryFilter.toUpperCase();
      return results.filter(item => item.category === upperCategory);
    }

    return results.slice(0, 30);
  }

  private async searchTradingView(query: string): Promise<CatalogInstrument[]> {
    const url = `https://symbol-search.tradingview.com/symbol_search/v3/?text=${encodeURIComponent(query)}&hl=1`;
    const response = await fetch(url, {
      headers: {
        'User-Agent': CatalogService.userAgent,
        'Origin': 'https://www.tradingview.com'
      }
    });

    if (!response.ok) return [];

    const data: any = await response.json();
    const symbols = data.symbols || [];
    const items: CatalogInstrument[] = [];

    for (const s of symbols) {
      const cleanHtml = (text: string) => (text || '').replace(/<[^>]*>/g, '').replace(/&amp;/g, '&').replace(/&quot;/g, '"').replace(/&#39;/g, "'").trim();
      let rawSymbol = cleanHtml(s.symbol).toUpperCase();
      const desc = cleanHtml(s.description || s.symbol);
      const exch = cleanHtml(s.exchange).toUpperCase();
      const type = cleanHtml(s.type).toLowerCase();

      // Normalize exchange display
      let displayExchange = s.exchange || 'TradingView';
      let category: 'STOCK' | 'CRYPTO' | 'ETF' | 'INDEX' | 'COMMODITY' | 'FOREX' = 'STOCK';
      let currencySymbol = '$';
      let precision = 2;
      let marketDataSymbol = rawSymbol;

      if (exch === 'BMFBOVESPA' || exch === 'B3' || exch === 'SAO') {
        displayExchange = 'B3';
        currencySymbol = 'R$';
        category = 'STOCK';
        marketDataSymbol = `${rawSymbol}.SA`;
      } else if (exch === 'NASDAQ' || exch === 'NMS' || exch === 'NGS') {
        displayExchange = 'NASDAQ';
        currencySymbol = '$';
        category = 'STOCK';
      } else if (exch === 'NYSE' || exch === 'NYQ') {
        displayExchange = 'NYSE';
        currencySymbol = '$';
        category = 'STOCK';
      } else if (type === 'crypto' || type === 'spot' || type === 'bitcoin' || exch === 'BINANCE' || exch === 'COINBASE' || exch === 'KRAKEN' || exch === 'BITSTAMP') {
        category = 'CRYPTO';
        displayExchange = s.exchange || 'Crypto';
        // Normalize crypto symbol e.g. BTCUSD -> BTC/USD
        if (rawSymbol.endsWith('USD') && !rawSymbol.includes('/')) {
          rawSymbol = `${rawSymbol.replace('USD', '')}/USD`;
        } else if (rawSymbol.endsWith('USDT') && !rawSymbol.includes('/')) {
          rawSymbol = `${rawSymbol.replace('USDT', '')}/USD`;
        }
      } else if (type === 'etf' || type === 'dr') {
        category = 'ETF';
      } else if (type === 'index') {
        category = 'INDEX';
      } else if (type === 'forex' || exch === 'FX' || exch === 'FX_IDC') {
        category = 'FOREX';
        precision = 4;
      }

      items.push({
        symbol: rawSymbol,
        name: desc,
        exchange: displayExchange,
        category,
        marketDataSymbol,
        currencySymbol,
        precision
      });
    }

    return items;
  }

  private async searchYahoo(query: string): Promise<CatalogInstrument[]> {
    const url = `https://query1.finance.yahoo.com/v1/finance/search?q=${encodeURIComponent(query)}&quotesCount=15&newsCount=0`;
    const response = await fetch(url, {
      headers: {
        'User-Agent': CatalogService.userAgent
      }
    });

    if (!response.ok) return [];

    const data: any = await response.json();
    const quotes = data.quotes || [];
    const items: CatalogInstrument[] = [];

    for (const q of quotes) {
      if (!q.symbol) continue;
      const cleanHtml = (text: string) => (text || '').replace(/<[^>]*>/g, '').replace(/&amp;/g, '&').replace(/&quot;/g, '"').replace(/&#39;/g, "'").trim();
      const rawSymbol = cleanHtml(q.symbol).toUpperCase();
      const name = cleanHtml(q.longname || q.shortname || q.symbol);
      const exchDisp = cleanHtml(q.exchDisp || q.exchange || '').toUpperCase();
      const quoteType = cleanHtml(q.quoteType || '').toUpperCase();

      let displaySymbol = rawSymbol;
      let displayExchange = q.exchDisp || q.exchange || 'Stock';
      let category: 'STOCK' | 'CRYPTO' | 'ETF' | 'INDEX' | 'COMMODITY' | 'FOREX' = 'STOCK';
      let currencySymbol = '$';
      let precision = 2;
      let marketDataSymbol = rawSymbol;

      if (rawSymbol.endsWith('.SA') || exchDisp.includes('SÃO PAULO') || exchDisp.includes('SAO')) {
        displaySymbol = rawSymbol.replace('.SA', '');
        displayExchange = 'B3';
        currencySymbol = 'R$';
        category = 'STOCK';
        marketDataSymbol = rawSymbol;
      } else if (exchDisp.includes('NASDAQ')) {
        displayExchange = 'NASDAQ';
        category = 'STOCK';
      } else if (exchDisp.includes('NYSE')) {
        displayExchange = 'NYSE';
        category = 'STOCK';
      } else if (quoteType === 'CRYPTOCURRENCY' || rawSymbol.endsWith('-USD')) {
        category = 'CRYPTO';
        displaySymbol = rawSymbol.replace('-USD', '/USD');
        displayExchange = 'Crypto';
      } else if (quoteType === 'ETF') {
        category = 'ETF';
      } else if (quoteType === 'INDEX') {
        category = 'INDEX';
      }

      items.push({
        symbol: displaySymbol,
        name,
        exchange: displayExchange,
        category,
        marketDataSymbol,
        currencySymbol,
        precision
      });
    }

    return items;
  }

  public getDefaultPopularInstruments(): CatalogInstrument[] {
    return [
      // B3 Brazilian Stocks
      { symbol: 'PETR4', name: 'Petróleo Brasileiro S.A. - Petrobras', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'PETR4.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'VALE3', name: 'Vale S.A.', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'VALE3.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'ITUB4', name: 'Itaú Unibanco Holding S.A.', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'ITUB4.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'BBDC4', name: 'Banco Bradesco S.A.', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'BBDC4.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'B3SA3', name: 'B3 S.A. - Brasil, Bolsa, Balcão', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'B3SA3.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'BBAS3', name: 'Banco do Brasil S.A.', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'BBAS3.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'ABEV3', name: 'Ambev S.A.', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'ABEV3.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'WEGE3', name: 'WEG S.A.', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'WEGE3.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'RENT3', name: 'Localiza Rent a Car S.A.', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'RENT3.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'MGLU3', name: 'Magazine Luiza S.A.', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'MGLU3.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'PRIO3', name: 'PRIO S.A.', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'PRIO3.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'EMBR3', name: 'Embraer S.A.', exchange: 'B3', category: 'STOCK', marketDataSymbol: 'EMBR3.SA', currencySymbol: 'R$', precision: 2 },
      // Nasdaq & US Equities
      { symbol: 'AAPL', name: 'Apple Inc.', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'AAPL', currencySymbol: '$', precision: 2 },
      { symbol: 'MSFT', name: 'Microsoft Corporation', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'MSFT', currencySymbol: '$', precision: 2 },
      { symbol: 'NVDA', name: 'NVIDIA Corporation', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'NVDA', currencySymbol: '$', precision: 2 },
      { symbol: 'AMZN', name: 'Amazon.com Inc.', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'AMZN', currencySymbol: '$', precision: 2 },
      { symbol: 'GOOGL', name: 'Alphabet Inc.', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'GOOGL', currencySymbol: '$', precision: 2 },
      { symbol: 'META', name: 'Meta Platforms, Inc.', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'META', currencySymbol: '$', precision: 2 },
      { symbol: 'TSLA', name: 'Tesla, Inc.', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'TSLA', currencySymbol: '$', precision: 2 },
      { symbol: 'DELL', name: 'Dell Technologies Inc.', exchange: 'NYSE', category: 'STOCK', marketDataSymbol: 'DELL', currencySymbol: '$', precision: 2 },
      { symbol: 'PLTR', name: 'Palantir Technologies Inc.', exchange: 'NYSE', category: 'STOCK', marketDataSymbol: 'PLTR', currencySymbol: '$', precision: 2 },
      { symbol: 'MSTR', name: 'MicroStrategy Incorporated', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'MSTR', currencySymbol: '$', precision: 2 },
      { symbol: 'COIN', name: 'Coinbase Global, Inc.', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'COIN', currencySymbol: '$', precision: 2 },
      { symbol: 'NFLX', name: 'Netflix, Inc.', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'NFLX', currencySymbol: '$', precision: 2 },
      { symbol: 'AMD', name: 'Advanced Micro Devices', exchange: 'NASDAQ', category: 'STOCK', marketDataSymbol: 'AMD', currencySymbol: '$', precision: 2 },
      { symbol: 'DIS', name: 'The Walt Disney Company', exchange: 'NYSE', category: 'STOCK', marketDataSymbol: 'DIS', currencySymbol: '$', precision: 2 },
      // Cryptocurrencies
      { symbol: 'BTC/USD', name: 'Bitcoin', exchange: 'Coinbase', category: 'CRYPTO', marketDataSymbol: 'BTCUSDT', currencySymbol: '$', precision: 2 },
      { symbol: 'ETH/USD', name: 'Ethereum', exchange: 'Coinbase', category: 'CRYPTO', marketDataSymbol: 'ETHUSDT', currencySymbol: '$', precision: 2 },
      { symbol: 'SOL/USD', name: 'Solana', exchange: 'Coinbase', category: 'CRYPTO', marketDataSymbol: 'SOLUSDT', currencySymbol: '$', precision: 2 },
      { symbol: 'XRP/USD', name: 'XRP', exchange: 'Kraken', category: 'CRYPTO', marketDataSymbol: 'XRPUSDT', currencySymbol: '$', precision: 4 },
      { symbol: 'BNB/USD', name: 'BNB', exchange: 'Binance', category: 'CRYPTO', marketDataSymbol: 'BNBUSDT', currencySymbol: '$', precision: 2 },
      { symbol: 'DOGE/USD', name: 'Dogecoin', exchange: 'Coinbase', category: 'CRYPTO', marketDataSymbol: 'DOGEUSDT', currencySymbol: '$', precision: 4 },
      // ETFs & Commodities
      { symbol: 'SPY', name: 'SPDR S&P 500 ETF Trust', exchange: 'NYSE Arca', category: 'ETF', marketDataSymbol: 'SPY', currencySymbol: '$', precision: 2 },
      { symbol: 'QQQ', name: 'Invesco QQQ Trust', exchange: 'NASDAQ', category: 'ETF', marketDataSymbol: 'QQQ', currencySymbol: '$', precision: 2 },
      { symbol: 'ARKK', name: 'ARK Innovation ETF', exchange: 'NYSE Arca', category: 'ETF', marketDataSymbol: 'ARKK', currencySymbol: '$', precision: 2 },
      { symbol: 'BOVA11', name: 'iShares Ibovespa Fundo de Índice', exchange: 'B3', category: 'ETF', marketDataSymbol: 'BOVA11.SA', currencySymbol: 'R$', precision: 2 },
      { symbol: 'GOLD/USD', name: 'Gold Spot', exchange: 'OANDA', category: 'COMMODITY', marketDataSymbol: 'XAUUSD', currencySymbol: '$', precision: 2 }
    ];
  }
}
