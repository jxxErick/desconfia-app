import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatIconModule } from '@angular/material/icon';
import { MatSlideToggleChange, MatSlideToggleModule } from '@angular/material/slide-toggle';

import { messageOf } from '../../core/api/problem';
import { DetectorsCard } from './detectors-card';
import { RetentionCard } from './retention-card';
import { SettingsApi } from './settings.api';
import { AiStatus } from './settings.models';

/**
 * The family settings, for guardians: the AI switch and what goes to it (RF28, RNF01), the detectors (RF43) and how
 * long messages keep their text (RF44).
 */
@Component({
  selector: 'app-settings-page',
  imports: [DetectorsCard, MatIconModule, MatSlideToggleModule, RetentionCard],
  templateUrl: './settings.page.html',
  styleUrl: './settings.page.scss',
})
export class SettingsPage {
  private readonly api = inject(SettingsApi);

  protected readonly ai = signal<AiStatus | null>(null);
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api
      .ai()
      .pipe(takeUntilDestroyed())
      .subscribe({
        next: (status) => this.ai.set(status),
        error: (failure: unknown) => this.error.set(messageOf(failure)),
      });
  }

  protected toggle(change: MatSlideToggleChange): void {
    this.saving.set(true);
    this.error.set(null);
    this.api.setAi(change.checked).subscribe({
      next: (status) => {
        this.ai.set(status);
        this.saving.set(false);
      },
      error: (failure: unknown) => {
        // the switch goes back to what the server still has
        change.source.checked = !change.checked;
        this.saving.set(false);
        this.error.set(messageOf(failure));
      },
    });
  }
}
