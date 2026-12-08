import { EventEmitter } from 'events';
import { AlertRepository } from '../database/alertRepository.js';
import { MarketDataService, MarketPriceUpdate } from './marketDataService.js';
import { FcmService } from './fcmService.js';
import { AlertEntity } from '../types/index.js';

export interface AlertTriggerEvent {
  alert: AlertEntity;
  triggeredPrice: number;
  timestamp: number;
}

export class AlertEngine extends EventEmitter {
  private isRunning: boolean = false;
  private onPriceListener: (update: MarketPriceUpdate) => void;

  constructor(
    private alertRepo: AlertRepository,
    private marketDataService: MarketDataService,
    private fcmService?: FcmService
  ) {
    super();
    this.onPriceListener = (update: MarketPriceUpdate) => {
      this.evaluatePrice(update.symbol, update.price);
    };
  }

  public start(): void {
    if (this.isRunning) return;
    this.isRunning = true;
    this.marketDataService.on('price', this.onPriceListener);
    console.log('[AlertEngine] Alert evaluation engine active and listening to market ticks.');
  }

  public stop(): void {
    this.isRunning = false;
    this.marketDataService.off('price', this.onPriceListener);
    console.log('[AlertEngine] Alert evaluation engine stopped.');
  }

  public evaluatePrice(symbol: string, currentPrice: number): AlertEntity[] {
    const triggeredList: AlertEntity[] = [];
    const waitingAlerts = this.alertRepo.getWaitingAlertsForAsset(symbol);

    for (const alert of waitingAlerts) {
      let isConditionMet = false;
      if (alert.condition === 'GREATER_OR_EQUAL') {
        isConditionMet = currentPrice >= alert.target_price;
      } else if (alert.condition === 'LESS_OR_EQUAL') {
        isConditionMet = currentPrice <= alert.target_price;
      }

      if (isConditionMet) {
        // Atomic DB transition WAITING -> TRIGGERED. If already triggered, returns null.
        const triggered = this.alertRepo.atomicTriggerAlert(alert.id, currentPrice);
        if (triggered) {
          triggeredList.push(triggered);
          console.log(
            `[AlertEngine] 🚨 TRIGGERED: ${triggered.asset_id} ${triggered.condition} $${triggered.target_price} @ current $${currentPrice}`
          );

          if (this.fcmService) {
            this.fcmService.sendAlertNotification(triggered, currentPrice).catch(err => {
              console.error(`[AlertEngine] Failed dispatching FCM notification:`, err);
            });
          }

          this.emit('alertTriggered', {
            alert: triggered,
            triggeredPrice: currentPrice,
            timestamp: Date.now()
          } as AlertTriggerEvent);
        }
      }
    }

    return triggeredList;
  }

  /**
   * Safe development test trigger: simulates target price reached for a given alert
   * and runs the exact same atomic DB transition and FCM dispatch flow.
   */
  public async triggerTestAlert(alertId: string, customPrice?: number): Promise<AlertEntity | null> {
    const alert = this.alertRepo.getAlertById(alertId);
    if (!alert) {
      console.warn(`[AlertEngine] Test trigger failed: Alert ${alertId} not found.`);
      return null;
    }

    const triggerPrice = customPrice ?? (
      alert.condition === 'GREATER_OR_EQUAL'
        ? alert.target_price + 0.05
        : alert.target_price - 0.05
    );

    const triggered = this.alertRepo.atomicTriggerAlert(alert.id, triggerPrice);
    if (triggered) {
      console.log(`[AlertEngine] 🧪 TEST TRIGGERED: ${triggered.asset_id} at $${triggerPrice}`);
      if (this.fcmService) {
        await this.fcmService.sendAlertNotification(triggered, triggerPrice);
      }
      this.emit('alertTriggered', {
        alert: triggered,
        triggeredPrice: triggerPrice,
        timestamp: Date.now()
      } as AlertTriggerEvent);
      return triggered;
    }

    return null;
  }
}

