import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { catchError, of } from 'rxjs';

import { AuthStore } from '../../core/auth/auth.store';
import { LearnApi } from './learn.api';
import { draftsText, streakText } from './quiz-words';

/** "Aprender": the way into the quiz (RF38), the scam library (RF37) and, for guardians, the real cases (RF39). */
@Component({
  selector: 'app-learn-page',
  imports: [MatIconModule, RouterLink],
  templateUrl: './learn.page.html',
  styleUrl: './learn.page.scss',
})
export class LearnPage {
  private readonly api = inject(LearnApi);
  protected readonly guardian = inject(AuthStore).isGuardian;

  /** Without the progress the quiz still opens: the line just invites to play. */
  private readonly progress = toSignal(this.api.progress().pipe(catchError(() => of(null))), {
    initialValue: null,
  });

  private readonly drafts = toSignal(
    this.guardian() ? this.api.draftCount().pipe(catchError(() => of(null))) : of(null),
    { initialValue: null },
  );

  protected readonly quizLine = computed(() => {
    const progress = this.progress();
    if (!progress || progress.answered === 0) {
      return 'Veja mensagens e diga se é golpe ou não';
    }
    return `${streakText(progress.streak)} · recorde ${progress.bestStreak}`;
  });

  protected readonly casesLine = computed(() => draftsText(this.drafts()));
  protected readonly casesWaiting = computed(() => (this.drafts() ?? 0) > 0);
}
