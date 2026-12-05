import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';
import { catchError, of } from 'rxjs';

import { LearnApi } from './learn.api';
import { streakText } from './quiz-words';

/** "Aprender": the way into the quiz (RF38) and the scam library (RF37). */
@Component({
  selector: 'app-learn-page',
  imports: [MatIconModule, RouterLink],
  templateUrl: './learn.page.html',
  styleUrl: './learn.page.scss',
})
export class LearnPage {
  /** Without the progress the quiz still opens: the line just invites to play. */
  private readonly progress = toSignal(
    inject(LearnApi)
      .progress()
      .pipe(catchError(() => of(null))),
    { initialValue: null },
  );

  protected readonly quizLine = computed(() => {
    const progress = this.progress();
    if (!progress || progress.answered === 0) {
      return 'Veja mensagens e diga se é golpe ou não';
    }
    return `${streakText(progress.streak)} · recorde ${progress.bestStreak}`;
  });
}
