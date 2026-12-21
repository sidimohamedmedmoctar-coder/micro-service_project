import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, EMPTY, switchMap, timer } from 'rxjs';
import { TelegramCode, TelegramStatus } from '../../models';
import { CreditService } from '../../services/credit.service';
import { errorMessage } from '../../services/error-message';

@Component({
  selector: 'app-telegram-link',
  imports: [DatePipe],
  templateUrl: './telegram-link.html',
})
export class TelegramLink {
  private readonly credits = inject(CreditService);
  protected readonly status = signal<TelegramStatus | null>(null);
  protected readonly code = signal<TelegramCode | null>(null);
  protected readonly error = signal('');

  constructor() {
    // La page se met à jour dès que le code a été envoyé au bot
    timer(0, 4000)
      .pipe(
        switchMap(() => this.credits.telegramStatus().pipe(catchError((e) => this.fail(e)))),
        takeUntilDestroyed(),
      )
      .subscribe((status) => {
        if (status.linked && status.linkedAt !== this.status()?.linkedAt) {
          this.code.set(null);
        }
        this.status.set(status);
      });
  }

  protected generate() {
    this.credits.telegramCode().subscribe({
      next: (code) => this.code.set(code),
      error: (e) => this.fail(e),
    });
  }

  protected unlink() {
    this.credits.telegramUnlink().subscribe({
      next: () => this.status.set({ linked: false, linkedAt: null }),
      error: (e) => this.fail(e),
    });
  }

  private fail(e: unknown) {
    this.error.set(errorMessage(e));
    return EMPTY;
  }
}
