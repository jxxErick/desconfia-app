import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { AuthStore } from '../../core/auth/auth.store';
import { AnalysisApi } from '../analyze/analysis.api';
import { AnalysisSummary } from '../analyze/analysis.models';

/** Everything analyzed, newest first; the guardian sees the whole family (RF14). */
@Component({
  selector: 'app-history-page',
  imports: [DatePipe, MatButtonModule, MatIconModule, RouterLink],
  templateUrl: './history.page.html',
  styleUrl: './history.page.scss',
})
export class HistoryPage {
  private readonly api = inject(AnalysisApi);
  protected readonly guardian = inject(AuthStore).isGuardian;

  protected readonly items = signal<AnalysisSummary[]>([]);
  protected readonly next = signal<string | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected load(before?: string): void {
    this.loading.set(true);
    this.api.history(before).subscribe({
      next: (page) => {
        this.items.update((current) => [...current, ...page.items]);
        this.next.set(page.nextBefore);
        this.loading.set(false);
      },
      error: (failure: unknown) => {
        this.error.set(messageOf(failure));
        this.loading.set(false);
      },
    });
  }

  protected tone(item: AnalysisSummary): string {
    switch (item.verdict) {
      case 'LIKELY_SCAM':
        return 'scam';
      case 'SUSPICIOUS':
        return 'suspicious';
      case 'NO_SIGNS':
        return 'clear';
      default:
        return 'unknown';
    }
  }
}
