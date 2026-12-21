import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, computed, input, signal } from '@angular/core';
import { TimelinePoint } from '../models';

const WIDTH = 900;
const HEIGHT = 240;
const LEFT = 64;
const TOP = 12;
const BOTTOM = 26;

// Barres groupées : crédits et débits cumulés par minute (ou par heure)
@Component({
  selector: 'app-operations-chart',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './operations-chart.html',
  styleUrl: './operations-chart.css',
})
export class OperationsChart {
  readonly points = input.required<TimelinePoint[]>();
  protected readonly hovered = signal<number | null>(null);
  protected readonly viewBox = `0 0 ${WIDTH} ${HEIGHT}`;
  protected readonly left = LEFT;
  protected readonly right = WIDTH;
  protected readonly baseline = HEIGHT - BOTTOM;
  protected readonly top = TOP;

  // Graduations rondes : 1, 2 ou 5 fois une puissance de 10
  protected readonly ticks = computed(() => {
    const max = Math.max(1, ...this.points().flatMap((p) => [p.debitTotal, p.creditTotal]));
    const raw = max / 4;
    const power = 10 ** Math.floor(Math.log10(raw));
    const step = [1, 2, 5, 10].map((n) => n * power).find((n) => n >= raw)!;
    const count = Math.ceil(max / step);
    return Array.from({ length: count + 1 }, (_, i) => ({
      value: i * step,
      y: this.baseline - (i / count) * (this.baseline - TOP),
    }));
  });

  protected readonly bars = computed(() => {
    const points = this.points();
    const max = this.ticks().at(-1)!.value;
    const band = (WIDTH - LEFT) / Math.max(1, points.length);
    const width = Math.min(24, Math.max(2, (band * 0.7 - 2) / 2));
    const every = Math.ceil(points.length / 10);
    const height = (value: number) => (value / max) * (this.baseline - TOP);
    return points.map((point, i) => {
      const center = LEFT + band * (i + 0.5);
      return {
        point,
        center,
        slotX: LEFT + band * i,
        band,
        label: i % every === 0,
        credit: this.bar(center - 1 - width, width, height(point.creditTotal)),
        debit: this.bar(center + 1, width, height(point.debitTotal)),
      };
    });
  });

  protected readonly tooltip = computed(() => {
    const index = this.hovered();
    const bar = index === null ? undefined : this.bars()[index];
    return bar && { point: bar.point, left: (bar.center / WIDTH) * 100, flip: bar.center > WIDTH / 2 };
  });

  // Barre arrondie en haut, droite sur l'axe
  private bar(x: number, width: number, height: number): string {
    if (height <= 0) {
      return '';
    }
    const r = Math.min(4, width / 2, height);
    const y = this.baseline - height;
    return `M${x},${this.baseline}V${y + r}Q${x},${y} ${x + r},${y}H${x + width - r}Q${x + width},${y} ${x + width},${y + r}V${this.baseline}Z`;
  }
}
