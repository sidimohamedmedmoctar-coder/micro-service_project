import { Component, input } from '@angular/core';
import { CreditRequest } from '../models';

@Component({
  selector: 'app-status-badge',
  template: `<span
    class="badge"
    [class.text-bg-warning]="request().status === 'PENDING'"
    [class.text-bg-success]="request().status === 'ACCEPTED'"
    [class.text-bg-danger]="request().status === 'REJECTED'"
    >{{ request().statusLabel }}</span
  >`,
})
export class StatusBadge {
  readonly request = input.required<CreditRequest>();
}
