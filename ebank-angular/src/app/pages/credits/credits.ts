import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { StatusBadge } from '../../components/status-badge';
import { CreditRequest, CreditStatus, Period } from '../../models';
import { CreditService } from '../../services/credit.service';
import { errorMessage } from '../../services/error-message';

@Component({
  selector: 'app-credits',
  imports: [FormsModule, DatePipe, DecimalPipe, StatusBadge],
  templateUrl: './credits.html',
})
export class Credits {
  private readonly credits = inject(CreditService);
  protected period: Period = { from: '', to: '' };
  protected status: CreditStatus | '' = '';
  protected reason = '';
  protected readonly requests = signal<CreditRequest[] | null>(null);
  protected readonly selected = signal<CreditRequest | null>(null);
  protected readonly sending = signal(false);
  protected readonly error = signal('');

  constructor() {
    this.load();
  }

  protected load() {
    this.error.set('');
    this.credits.search(this.period, this.status).subscribe({
      next: (requests) => this.requests.set(requests),
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  protected open(request: CreditRequest) {
    this.selected.set(request);
    this.reason = '';
  }

  protected decide(decision: CreditStatus) {
    this.sending.set(true);
    this.credits.decide(this.selected()!.reference, decision, this.reason).subscribe({
      next: () => {
        this.sending.set(false);
        this.selected.set(null);
        this.load();
      },
      error: (e) => {
        this.sending.set(false);
        this.error.set(errorMessage(e));
      },
    });
  }
}
