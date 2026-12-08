export type AssetCategory = 'STOCKS' | 'CRYPTO' | 'COMMODITY' | 'INDEX' | 'FOREX';

export type AlertCondition = 'GREATER_OR_EQUAL' | 'LESS_OR_EQUAL';

export type AlertStatus = 'WAITING' | 'TRIGGERED' | 'DISABLED';

export interface AssetEntity {
  id: string;
  symbol: string;
  name: string;
  asset_type: AssetCategory;
  exchange: string;
  market_data_symbol: string;
  user_id: string;
  created_at: number;
}

export interface AlertEntity {
  id: string;
  asset_id: string; // References asset symbol or id
  target_price: number;
  condition: AlertCondition;
  status: AlertStatus;
  created_at: number;
  updated_at: number;
  triggered_at: number | null;
  triggered_price: number | null;
  note: string;
  user_id: string;
}

export interface PriceQuote {
  asset: string;
  exchange: string;
  currentPrice: number;
  change24hAmount: number;
  change24hPercent: number;
  high24h: number;
  low24h: number;
  volume24h: string;
  lastUpdated: number;
}

export interface CreateAlertDto {
  asset_id: string;
  target_price: number;
  condition: AlertCondition;
  note?: string;
  user_id?: string;
}

export interface UpdateAlertDto {
  target_price?: number;
  condition?: AlertCondition;
  status?: AlertStatus;
  note?: string;
}

export interface FcmTokenEntity {
  token: string;
  user_id: string;
  device_name?: string;
  created_at: number;
  updated_at: number;
}

export interface RegisterFcmTokenDto {
  token: string;
  user_id?: string;
  device_name?: string;
}

export interface TestTriggerAlertDto {
  alert_id?: string;
  asset_id?: string;
  simulated_price?: number;
  user_id?: string;
}

