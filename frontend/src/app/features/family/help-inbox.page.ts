import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { VerdictTone, verdictTone } from '../analyze/analysis.models';
import { FamilyApi } from './family.api';
import { HelpRequestView, HelpStatus } from './family.models';
import { HelpAnswerComponent } from './help-answer';
import { HelpAnswerViewComponent } from './help-answer-view';

/** The guardian's inbox: open requests first, answered with one tap (RF33). */
@Component({
  selector: 'app-help-inbox-page',
  imports: [
    DatePipe,
    MatButtonModule,
    MatIconModule,
    RouterLink,
    HelpAnswerComponent,
    HelpAnswerViewComponent,
  ],
  templateUrl: './help-inbox.page.html',
  styleUrl: './family-pages.scss',
})
export class HelpInboxPage {
  private readonly api = inject(FamilyApi);

  protected readonly status = signal<HelpStatus>('OPEN');
  protected readonly items = signal<HelpRequestView[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected show(status: HelpStatus): void {
    if (this.status() !== status) {
      this.status.set(status);
      this.load();
    }
  }

  protected answered(updated: HelpRequestView): void {
    this.items.update((items) =>
      this.status() === 'OPEN'
        ? items.filter((item) => item.id !== updated.id)
        : items.map((item) => (item.id === updated.id ? updated : item)),
    );
  }

  protected tone(item: HelpRequestView): VerdictTone {
    return verdictTone(item.verdict);
  }

  private load(): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.list(this.status()).subscribe({
      next: (items) => {
        this.items.set(items);
        this.loading.set(false);
      },
      error: (failure: unknown) => {
        this.error.set(messageOf(failure));
        this.loading.set(false);
      },
    });
  }
}
