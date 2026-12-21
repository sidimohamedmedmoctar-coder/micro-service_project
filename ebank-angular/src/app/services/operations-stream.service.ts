import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { OperationsSnapshot } from '../models';
import { AuthService } from '../security/auth.service';

// Flux temps réel (Server-Sent Events) de analytics-service. EventSource ne permet pas d'envoyer
// le jeton dans un en-tête : le flux est donc lu avec fetch.
@Injectable({ providedIn: 'root' })
export class OperationsStreamService {
  private readonly auth = inject(AuthService);

  // Émet un instantané toutes les 2 secondes, ou null quand la connexion est perdue (reconnexion automatique)
  watch(minutes: number): Observable<OperationsSnapshot | null> {
    return new Observable((subscriber) => {
      const abort = new AbortController();
      const run = async () => {
        while (!abort.signal.aborted) {
          try {
            await this.read(minutes, abort.signal, (snapshot) => subscriber.next(snapshot));
          } catch {
            if (!abort.signal.aborted) {
              subscriber.next(null);
            }
          }
          await new Promise((resolve) => setTimeout(resolve, 2000));
        }
      };
      run();
      return () => abort.abort();
    });
  }

  private async read(minutes: number, signal: AbortSignal, emit: (s: OperationsSnapshot) => void) {
    const response = await fetch(
      `${environment.gatewayUrl}/analytics/operations/stream?minutes=${minutes}`,
      { signal, headers: { Authorization: `Bearer ${await this.auth.token()}` } },
    );
    if (!response.ok || !response.body) {
      throw new Error(`HTTP ${response.status}`);
    }
    const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
    let buffer = '';
    for (;;) {
      const { done, value } = await reader.read();
      if (done) {
        return;
      }
      buffer += value;
      const events = buffer.split('\n\n');
      buffer = events.pop() ?? '';
      for (const event of events) {
        const data = event
          .split('\n')
          .filter((line) => line.startsWith('data:'))
          .map((line) => line.slice(5))
          .join('\n');
        if (data) {
          emit(JSON.parse(data));
        }
      }
    }
  }
}
