import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { CaseEditorComponent } from './case-editor';
import { LearnApi } from './learn.api';
import { CaseCard } from './learn.models';

/**
 * The real cases of the family, for guardians (RF39): suspicious messages already masked, to read, fix and put into
 * the quiz. Nobody else sees a case before that.
 */
@Component({
  selector: 'app-cases-page',
  imports: [MatIconModule, RouterLink, CaseEditorComponent],
  templateUrl: './cases.page.html',
  styleUrl: './cases.page.scss',
})
export class CasesPage {
  private readonly api = inject(LearnApi);

  protected readonly cards = signal<CaseCard[] | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly drafts = computed(() =>
    (this.cards() ?? []).filter((card) => card.status === 'DRAFT'),
  );
  protected readonly approved = computed(() =>
    (this.cards() ?? []).filter((card) => card.status === 'APPROVED'),
  );

  constructor() {
    this.api
      .caseCards()
      .pipe(takeUntilDestroyed())
      .subscribe({
        next: (cards) => this.cards.set(cards),
        error: (failure: unknown) => this.error.set(messageOf(failure)),
      });
  }

  protected changed(updated: CaseCard): void {
    this.cards.update((cards) =>
      (cards ?? []).map((card) => (card.id === updated.id ? updated : card)),
    );
  }

  protected removed(id: number): void {
    this.cards.update((cards) => (cards ?? []).filter((card) => card.id !== id));
  }
}
