import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { AccountOperation, BankAccount } from '../../models';
import { BankService } from '../../services/bank.service';
import { errorMessage } from '../../services/error-message';

@Component({
  selector: 'app-my-accounts',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './my-accounts.html',
})
export class MyAccounts {
  private readonly bank = inject(BankService);
  protected readonly accounts = signal<BankAccount[]>([]);
  protected readonly selected = signal<BankAccount | null>(null);
  protected readonly operations = signal<AccountOperation[]>([]);
  protected readonly error = signal('');

  constructor() {
    this.bank.myAccounts().subscribe({
      next: (accounts) => this.accounts.set(accounts),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  protected select(account: BankAccount) {
    this.bank.operations(account.id).subscribe({
      next: (operations) => {
        this.selected.set(account);
        this.operations.set(operations);
      },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }
}
