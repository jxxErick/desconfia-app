import { Component, ElementRef, inject, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

import { messageOf } from '../../core/api/problem';
import { SettingsApi } from './settings.api';
import { Retention, RetentionOption } from './settings.models';

/** The period the app starts with (RF44). */
export const DEFAULT_DAYS = 90;

const PERIODS: Record<number, string> = {
  30: '30 dias',
  90: '90 dias',
  180: '6 meses',
  365: '1 ano',
};

export function periodLabel(days: number): string {
  return PERIODS[days] ?? `${days} dias`;
}

/** What a period erases at the next cleanup, said before it is saved. */
export function eraseWarning(option: RetentionOption): string {
  const period = periodLabel(option.days);
  const what =
    option.erasesNow === 1
      ? `1 análise com mais de ${period} perde`
      : `${option.erasesNow} análises com mais de ${period} perdem`;
  return `Com ${period}, ${what} o texto, os prints e o raio-X na próxima limpeza, em até uma hora.`;
}

export function savedText(before: number, days: number): string {
  const saved = `Guardando por ${periodLabel(days)}.`;
  return days > before ? `${saved} O que já foi apagado não volta.` : saved;
}

/**
 * How long the family's messages keep their text, prints and x-rays (RF44). A period that would erase something now
 * asks first, saying how many analyses lose what; any other choice is saved at once.
 */
@Component({
  selector: 'app-retention-card',
  imports: [MatButtonModule, MatIconModule],
  templateUrl: './retention-card.html',
  styleUrl: './retention-card.scss',
})
export class RetentionCard {
  private readonly api = inject(SettingsApi);
  private readonly periods = viewChild<ElementRef<HTMLFieldSetElement>>('periods');

  protected readonly defaultDays = DEFAULT_DAYS;
  protected readonly periodLabel = periodLabel;
  protected readonly eraseWarning = eraseWarning;

  protected readonly retention = signal<Retention | null>(null);
  /** The radio picked: the period in force, or one waiting for "Apagar". */
  protected readonly chosen = signal<number | null>(null);
  protected readonly pending = signal<RetentionOption | null>(null);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly status = signal('');

  constructor() {
    this.api
      .retention()
      .pipe(takeUntilDestroyed())
      .subscribe({
        next: (retention) => {
          this.retention.set(retention);
          this.chosen.set(retention.days);
        },
        error: (failure: unknown) => this.error.set(messageOf(failure)),
      });
  }

  protected choose(option: RetentionOption): void {
    const current = this.retention();
    if (!current) {
      return;
    }
    this.chosen.set(option.days);
    this.error.set(null);
    this.status.set('');
    if (option.days === current.days) {
      this.pending.set(null);
    } else if (option.erasesNow > 0) {
      this.pending.set(option);
    } else {
      this.pending.set(null);
      this.save(option.days);
    }
  }

  protected confirm(): void {
    const option = this.pending();
    if (option) {
      this.save(option.days);
    }
  }

  protected cancel(): void {
    this.pending.set(null);
    this.back(this.retention()?.days ?? null);
  }

  /**
   * The radios show `days` again. The browser already moved the checked one, and when the answer comes back before
   * the screen is redrawn, `chosen` ends where it began and Angular sees nothing to change.
   */
  private back(days: number | null): void {
    this.chosen.set(days);
    this.periods()
      ?.nativeElement.querySelectorAll<HTMLInputElement>('input[type="radio"]')
      .forEach((input) => (input.checked = Number(input.value) === days));
  }

  private save(days: number): void {
    const before = this.retention()?.days ?? days;
    this.saving.set(true);
    this.api.setRetention(days).subscribe({
      next: (saved) => {
        this.retention.set(saved);
        this.chosen.set(saved.days);
        this.pending.set(null);
        this.saving.set(false);
        this.status.set(savedText(before, saved.days));
      },
      error: (failure: unknown) => {
        // the radio goes back to what the server still has
        this.back(before);
        this.pending.set(null);
        this.saving.set(false);
        this.error.set(messageOf(failure));
      },
    });
  }
}
