import { DatePipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { AuthStore } from '../../core/auth/auth.store';
import { FamilyApi } from './family.api';
import { HelpRequestView } from './family.models';
import { HelpAnswerViewComponent } from './help-answer-view';

/** What the guardian answered to the member's questions, newest first (RF33). */
@Component({
  selector: 'app-my-answers-page',
  imports: [DatePipe, MatButtonModule, MatIconModule, RouterLink, HelpAnswerViewComponent],
  templateUrl: './my-answers.page.html',
  styleUrl: './family-pages.scss',
})
export class MyAnswersPage {
  private readonly api = inject(FamilyApi);

  protected readonly guardianName = inject(AuthStore).guardianName;
  protected readonly items = signal<HelpRequestView[]>([]);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api.list().subscribe({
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
