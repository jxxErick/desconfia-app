import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import {
  CaseCard,
  CaseCardEdit,
  QuizProgress,
  QuizResult,
  QuizTurn,
  ScamTypeEntry,
} from './learn.models';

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

  /** Guardians only: drafts first, then the cards already in the quiz. */
  caseCards(): Observable<CaseCard[]> {
    return this.http.get<CaseCard[]>('/api/admin/quiz-cases');
  }

  /** How many real cases wait for a guardian. */
  draftCount(): Observable<number> {
    return this.http
      .get<{ drafts: number }>('/api/admin/quiz-cases/draft-count')
      .pipe(map((count) => count.drafts));
  }

  editCase(id: number, edit: CaseCardEdit): Observable<CaseCard> {
    return this.http.put<CaseCard>(`/api/admin/quiz-cases/${id}`, edit);
  }

  /** Into the quiz; refused (422) while a phone, document, e-mail or Pix code is left. */
  approveCase(id: number): Observable<CaseCard> {
    return this.http.post<CaseCard>(`/api/admin/quiz-cases/${id}/approve`, null);
  }

  deleteCase(id: number): Observable<void> {
    return this.http.delete<void>(`/api/admin/quiz-cases/${id}`);
  }
}
