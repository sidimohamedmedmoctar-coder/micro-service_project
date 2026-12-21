import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, EMPTY, switchMap, timer } from 'rxjs';
import { StatusBadge } from '../../components/status-badge';
import { CreditRequest } from '../../models';
import { CreditService } from '../../services/credit.service';
import { errorMessage } from '../../services/error-message';

@Component({
  selector: 'app-my-credits',
  imports: [ReactiveFormsModule, DatePipe, DecimalPipe, StatusBadge],
  templateUrl: './my-credits.html',
})
export class MyCredits {
  private readonly credits = inject(CreditService);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    amount: [null as number | null, [Validators.required, Validators.min(1000), Validators.max(1000000)]],
    durationMonths: [
      null as number | null,
      [Validators.required, Validators.min(6), Validators.max(360), Validators.pattern(/^\d+$/)],
    ],
  });
  protected readonly requests = signal<CreditRequest[] | null>(null);
  protected readonly confirming = signal(false);
  protected readonly sending = signal(false);
  protected readonly created = signal<CreditRequest | null>(null);
  protected readonly error = signal('');

  constructor() {
    // Actualisation régulière : une demande Telegram ou une décision apparaît sans recharger la page
    timer(0, 10000)
      .pipe(
        switchMap(() =>
          this.credits.mine().pipe(
            catchError((e) => {
              this.error.set(errorMessage(e));
              return EMPTY;
            }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((requests) => this.requests.set(requests));
  }

  // Première étape : afficher le récapitulatif
  protected review() {
    this.form.markAllAsTouched();
    if (this.form.valid) {
      this.created.set(null);
      this.error.set('');
      this.confirming.set(true);
    }
  }

  // Seconde étape : le client confirme, la demande est enregistrée
  protected confirm() {
    const { amount, durationMonths } = this.form.getRawValue();
    this.sending.set(true);
    this.credits.submit(amount!, durationMonths!).subscribe({
      next: (request) => {
        this.created.set(request);
        this.requests.update((list) => [request, ...(list ?? [])]);
        this.form.reset();
        this.close();
      },
      error: (e) => {
        this.error.set(errorMessage(e));
        this.close();
      },
    });
  }

  private close() {
    this.sending.set(false);
    this.confirming.set(false);
  }
}
