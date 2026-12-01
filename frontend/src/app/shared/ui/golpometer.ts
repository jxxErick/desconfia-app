import { Component, computed, input } from '@angular/core';

const CENTER = 100;
const RADIUS = 80;
const BANDS = [
  { from: 0, to: 24, kind: 'clear' },
  { from: 25, to: 59, kind: 'suspicious' },
  { from: 60, to: 100, kind: 'scam' },
] as const;

/** Point on the half circle for a score from 0 (left) to 100 (right). */
function point(score: number): { x: number; y: number } {
  const angle = Math.PI * (1 - score / 100);
  return { x: CENTER + RADIUS * Math.cos(angle), y: CENTER - RADIUS * Math.sin(angle) };
}

function arc(from: number, to: number): string {
  const start = point(from);
  const end = point(to);
  return `M ${start.x.toFixed(2)} ${start.y.toFixed(2)} A ${RADIUS} ${RADIUS} 0 0 1 ${end.x.toFixed(2)} ${end.y.toFixed(2)}`;
}

/** The Golpômetro: a half moon with three colored bands and a needle (docs/02-design.md §13). */
@Component({
  selector: 'app-golpometer',
  template: `
    <figure class="gauge" [class]="'verdict-' + tone()">
      <svg viewBox="0 0 200 120" role="img" [attr.aria-label]="ariaLabel()">
        @for (band of bands; track band.kind) {
          <path [attr.d]="band.path" class="band band-{{ band.kind }}" />
        }
        <g class="needle" [style.transform]="needleTransform()">
          <line x1="100" y1="100" x2="100" y2="32" />
          <circle cx="100" cy="100" r="7" />
        </g>
      </svg>
      <figcaption>
        @if (score() !== null) {
          <span class="score">{{ score() }}</span>
        } @else {
          <span class="score pending">…</span>
        }
        <span class="label">{{ label() }}</span>
      </figcaption>
    </figure>
  `,
  styleUrl: './golpometer.scss',
})
export class GolpometerComponent {
  readonly score = input<number | null>(null);
  readonly label = input('Analisando…');
  readonly verdict = input<string | null>(null);

  protected readonly bands = BANDS.map((band) => ({ ...band, path: arc(band.from, band.to) }));

  protected readonly needleTransform = computed(() => {
    const degrees = -90 + (this.score() ?? 0) * 1.8;
    return `rotate(${degrees}deg)`;
  });

  protected readonly tone = computed(() => {
    switch (this.verdict()) {
      case 'LIKELY_SCAM':
        return 'scam';
      case 'SUSPICIOUS':
        return 'suspicious';
      case 'NO_SIGNS':
        return 'clear';
      default:
        return 'unknown';
    }
  });

  protected readonly ariaLabel = computed(() =>
    this.score() === null
      ? 'Golpômetro: analisando'
      : `Golpômetro: ${this.score()} de 100, ${this.label()}`,
  );
}
