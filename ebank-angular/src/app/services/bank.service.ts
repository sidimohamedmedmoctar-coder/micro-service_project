import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { environment } from '../../environments/environment';
import { AccountOperation, BankAccount, Customer, OperationType } from '../models';

@Injectable({ providedIn: 'root' })
export class BankService {
  private readonly http = inject(HttpClient);
  private readonly url = environment.gatewayUrl;

  customers() {
    return this.http.get<Customer[]>(`${this.url}/customers`);
  }

  accounts() {
    return this.http.get<BankAccount[]>(`${this.url}/accounts`);
  }

  myAccounts() {
    return this.http.get<BankAccount[]>(`${this.url}/accounts/mine`);
  }

  operations(accountId: string) {
    return this.http.get<AccountOperation[]>(`${this.url}/accounts/${accountId}/operations`);
  }

  addOperation(accountId: string, type: OperationType, amount: number, description: string) {
    return this.http.post<AccountOperation>(`${this.url}/accounts/${accountId}/operations`, {
      type,
      amount,
      description,
    });
  }

  ask(query: string) {
    return this.http.get(`${this.url}/chat`, { params: { query }, responseType: 'text' });
  }
}
