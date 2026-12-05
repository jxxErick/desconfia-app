import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { QuizProgress, QuizResult, QuizTurn, ScamTypeEntry } from './learn.models';

@Injectable({ providedIn: 'root' })
export class LearnApi {
  private readonly http = inject(HttpClient);

  scamTypes(): Observable<ScamTypeEntry[]> {
    return this.http.get<ScamTypeEntry[]>('/api/library/scam-types');
  }

  /** null when there is no card to play (204). */
  nextCard(): Observable<QuizTurn | null> {
    return this.http.get<QuizTurn | null>('/api/quiz/next').pipe(map((turn) => turn ?? null));
  }

  answer(cardId: number, saidScam: boolean): Observable<QuizResult> {
    return this.http.post<QuizResult>(`/api/quiz/cards/${cardId}/answers`, { saidScam });
  }

  progress(): Observable<QuizProgress> {
    return this.http.get<QuizProgress>('/api/quiz/progress');
  }
}
