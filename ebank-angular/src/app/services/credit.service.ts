import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../environments/environment';
import { CreditRequest, CreditStats, CreditStatus, Period, TelegramCode, TelegramStatus } from '../models';

function params(values: Record<string, string>): HttpParams {
  let result = new HttpParams();
  for (const [name, value] of Object.entries(values)) {
    if (value) {
      result = result.set(name, value);
    }
  }
  return result;
}

@Injectable({ providedIn: 'root' })
export class CreditService {
  private readonly http = inject(HttpClient);
  private readonly url = environment.gatewayUrl;

  submit(amount: number, durationMonths: number) {
    return this.http.post<CreditRequest>(`${this.url}/credit-requests`, { amount, durationMonths });
  }

  mine() {
    return this.http.get<CreditRequest[]>(`${this.url}/credit-requests/mine`);
  }

  search(period: Period, status: CreditStatus | '') {
    return this.http.get<CreditRequest[]>(`${this.url}/credit-requests`, {
      params: params({ ...period, status }),
    });
  }

  decide(reference: string, decision: CreditStatus, reason: string) {
    return this.http.put<CreditRequest>(`${this.url}/credit-requests/${reference}/decision`, {
      decision,
      reason,
    });
  }

  // Indicateurs fournis par analytics-service, qui les demande à credit-service
  stats(period: Period) {
    return this.http.get<CreditStats>(`${this.url}/analytics/credits`, {
      params: params({ ...period }),
    });
  }

  telegramStatus() {
    return this.http.get<TelegramStatus>(`${this.url}/telegram-links/me`);
  }

  telegramCode() {
    return this.http.post<TelegramCode>(`${this.url}/telegram-links/code`, {});
  }

  telegramUnlink() {
    return this.http.delete<void>(`${this.url}/telegram-links/me`);
  }
}
