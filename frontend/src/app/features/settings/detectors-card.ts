import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatSlideToggleChange, MatSlideToggleModule } from '@angular/material/slide-toggle';

import { messageOf } from '../../core/api/problem';
import { SettingsApi } from './settings.api';
import { DetectorSetting } from './settings.models';

export const WEIGHTS = [
  { value: 0.25, label: '0,25×' },
  { value: 0.5, label: '0,5×' },
  { value: 0.75, label: '0,75×' },
  { value: 1, label: '1× (normal)' },
  { value: 1.25, label: '1,25×' },
  { value: 1.5, label: '1,5×' },
  { value: 2, label: '2×' },
] as const;

const GROUPS = [
  { key: 'MESSAGE', label: 'Na mensagem' },
  { key: 'LINK', label: 'Nos links' },
  { key: 'PAYMENT', label: 'No boleto e no Pix' },
];

export function weightLabel(weight: number): string {
  return (
    WEIGHTS.find((option) => option.value === weight)?.label ??
    `${String(weight).replace('.', ',')}×`
  );
}

export function firedText(fired: number): string {
  if (fired === 0) {
    return 'Não achou nada nos últimos 90 dias.';
  }
  return `Achou algo em ${fired} ${fired === 1 ? 'análise' : 'análises'} nos últimos 90 dias.`;
}

/** "17 detectores · 1 desligado · 2 com outro peso": what changed in a group, seen while it is closed. */
export function groupSummary(detectors: DetectorSetting[]): string {
  const off = detectors.filter((detector) => !detector.enabled).length;
  const weighed = detectors.filter((detector) => detector.enabled && detector.weight !== 1).length;
  const parts = [`${detectors.length} ${detectors.length === 1 ? 'detector' : 'detectores'}`];
  if (off > 0) {
    parts.push(`${off} ${off === 1 ? 'desligado' : 'desligados'}`);
  }
  if (weighed > 0) {
    parts.push(`${weighed} com outro peso`);
  }
  return parts.join(' · ');
}

/**
 * Detectors on and off, and their weights (RF43): a group per place they look, closed until opened. Each change
 * goes to the server at once and comes back if it fails.
 */
@Component({
  selector: 'app-detectors-card',
  imports: [MatSlideToggleModule],
  templateUrl: './detectors-card.html',
  styleUrl: './detectors-card.scss',
})
export class DetectorsCard {
  private readonly api = inject(SettingsApi);

  protected readonly weights = WEIGHTS;
  protected readonly firedText = firedText;
  protected readonly groupSummary = groupSummary;

  protected readonly detectors = signal<DetectorSetting[] | null>(null);
  protected readonly busy = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly status = signal('');

  protected readonly groups = computed(() => {
    const all = this.detectors() ?? [];
    const others = all.filter((detector) => !GROUPS.some((group) => group.key === detector.group));
    return [
      ...GROUPS.map((group) => ({
        ...group,
        items: all.filter((detector) => detector.group === group.key),
      })),
      { key: 'OTHER', label: 'Outros', items: others },
    ].filter((group) => group.items.length > 0);
  });

  constructor() {
    this.api
      .detectors()
      .pipe(takeUntilDestroyed())
      .subscribe({
        next: (detectors) => this.detectors.set(detectors),
        error: (failure: unknown) => this.error.set(messageOf(failure)),
      });
  }

  protected toggle(detector: DetectorSetting, change: MatSlideToggleChange): void {
    this.save(detector, change.checked, detector.weight, () => {
      change.source.checked = !change.checked;
    });
  }

  protected weigh(detector: DetectorSetting, event: Event): void {
    const select = event.target as HTMLSelectElement;
    this.save(detector, detector.enabled, Number(select.value), () => {
      select.value = String(detector.weight);
    });
  }

  private save(
    detector: DetectorSetting,
    enabled: boolean,
    weight: number,
    undo: () => void,
  ): void {
    this.busy.set(detector.id);
    this.error.set(null);
    this.status.set('');
    this.api.setDetector(detector.id, enabled, weight).subscribe({
      next: (saved) => {
        this.detectors.update(
          (detectors) =>
            detectors?.map((current) => (current.id === saved.id ? saved : current)) ?? null,
        );
        this.busy.set(null);
        this.status.set(
          `${saved.title}: ${saved.enabled ? 'ligado' : 'desligado'}, peso ${weightLabel(saved.weight)}.`,
        );
      },
      error: (failure: unknown) => {
        // the switch or the weight goes back to what the server still has
        undo();
        this.busy.set(null);
        this.error.set(messageOf(failure));
      },
    });
  }
}
