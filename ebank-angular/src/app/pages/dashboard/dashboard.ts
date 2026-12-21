import { DecimalPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { catchError, EMPTY, switchMap, timer } from 'rxjs';
import { DatePipe } from '@angular/common';
import { OperationsChart } from '../../components/operations-chart';
import { CreditStats, OperationsSnapshot, Period } from '../../models';
import { CreditService } from '../../services/credit.service';
import { errorMessage } from '../../services/error-message';
import { OperationsStreamService } from '../../services/operations-stream.service';

@Component({
  selector: 'app-dashboard',
  imports: [FormsModule, DecimalPipe, DatePipe, OperationsChart],
  templateUrl: './dashboard.html',
})
export class Dashboard {
  private readonly credits = inject(CreditService);
  private readonly stream = inject(OperationsStreamService);

  // Indicateurs de crédit, filtrés sur la période de dépôt
  protected from = '';
  protected to = '';
  protected readonly period = signal<Period>({ from: '', to: '' });
  protected readonly stats = signal<CreditStats | null>(null);
  protected readonly error = signal('');

  // Opérations bancaires en temps réel
  protected readonly minutes = signal(15);
  protected readonly snapshot = signal<OperationsSnapshot | null>(null);
  protected readonly connected = signal(true);

  protected readonly averageDelay = computed(() => {
    const seconds = this.stats()?.averageDecisionSeconds;
    return seconds == null ? 'Aucune décision' : formatDuration(seconds);
  });

  constructor() {
    toObservable(this.period)
      .pipe(
        switchMap((period) =>
          timer(0, 10000).pipe(
            switchMap(() =>
              this.credits.stats(period).pipe(
                catchError((e) => {
                  this.error.set(errorMessage(e));
                  return EMPTY;
                }),
              ),
            ),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((stats) => {
        this.error.set('');
        this.stats.set(stats);
      });

    toObservable(this.minutes)
      .pipe(
        switchMap((minutes) => this.stream.watch(minutes)),
        takeUntilDestroyed(),
      )
      .subscribe((snapshot) => {
        this.connected.set(snapshot !== null);
        if (snapshot) {
          this.snapshot.set(snapshot);
        }
      });
  }

  protected applyPeriod() {
    this.period.set({ from: this.from, to: this.to });
  }
}

function formatDuration(seconds: number): string {
  const s = Math.round(seconds);
  const days = Math.floor(s / 86400);
  const hours = Math.floor((s % 86400) / 3600);
  const minutes = Math.floor((s % 3600) / 60);
  if (days) {
    return `${days} j ${hours} h`;
  }
  if (hours) {
    return `${hours} h ${minutes} min`;
  }
  return minutes ? `${minutes} min ${s % 60} s` : `${s} s`;
}
