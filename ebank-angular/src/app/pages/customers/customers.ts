import { DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { BankAccount, Customer, OperationType } from '../../models';
import { BankService } from '../../services/bank.service';
import { errorMessage } from '../../services/error-message';

@Component({
  selector: 'app-customers',
  imports: [FormsModule, DecimalPipe],
  templateUrl: './customers.html',
})
export class Customers {
  private readonly bank = inject(BankService);
  protected readonly customers = signal<Customer[]>([]);
  protected readonly accounts = signal<BankAccount[]>([]);
  protected readonly selected = signal<Customer | null>(null);
  protected readonly account = signal<BankAccount | null>(null);
  protected readonly message = signal('');
  protected readonly error = signal('');
  protected readonly sending = signal(false);
  protected type: OperationType = 'CREDIT';
  protected amount: number | null = null;
  protected description = '';

  protected readonly customerAccounts = computed(() =>
    this.accounts().filter((account) => account.customerId === this.selected()?.id),
  );

  constructor() {
    this.bank.customers().subscribe({
      next: (customers) => this.customers.set(customers),
      error: (e) => this.error.set(errorMessage(e)),
    });
    this.bank.accounts().subscribe({
      next: (accounts) => this.accounts.set(accounts),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  protected select(customer: Customer) {
    this.selected.set(customer);
    this.account.set(null);
    this.message.set('');
  }

  protected save() {
    const account = this.account()!;
    this.error.set('');
    this.message.set('');
    this.sending.set(true);
    this.bank.addOperation(account.id, this.type, this.amount!, this.description).subscribe({
      next: (operation) => {
        this.accounts.update((list) =>
          list.map((a) => (a.id === account.id ? { ...a, balance: operation.balanceAfter } : a)),
        );
        this.message.set('Opération enregistrée. Elle apparaît dans le tableau de bord.');
        this.amount = null;
        this.description = '';
        this.sending.set(false);
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.sending.set(false);
      },
    });
  }
}
