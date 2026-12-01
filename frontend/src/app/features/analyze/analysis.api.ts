import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { AnalysisView, HistoryPage } from './analysis.models';

const LIVE_EVENTS = ['snapshot', 'signal', 'verdict', 'explanation', 'done'] as const;

/** Talks to /api/analyses: send, follow live (SSE), read, list and delete. */
@Injectable({ providedIn: 'root' })
export class AnalysisApi {
  private readonly http = inject(HttpClient);

  create(text: string): Observable<{ id: string }> {
    return this.http.post<{ id: string }>('/api/analyses', { text });
  }

  get(id: string): Observable<AnalysisView> {
    return this.http.get<AnalysisView>(`/api/analyses/${id}`);
  }

  history(before?: string): Observable<HistoryPage> {
    const params = before ? new HttpParams().set('before', before) : undefined;
    return this.http.get<HistoryPage>('/api/analyses', { params });
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`/api/analyses/${id}`);
  }

  /** Every event carries the whole analysis; the stream ends after "done". */
  follow(id: string): Observable<AnalysisView> {
    return new Observable<AnalysisView>((subscriber) => {
      const source = new EventSource(`/api/analyses/${id}/events`);
      for (const name of LIVE_EVENTS) {
        source.addEventListener(name, (event) => {
          subscriber.next(JSON.parse((event as MessageEvent<string>).data) as AnalysisView);
          if (name === 'done') {
            source.close();
            subscriber.complete();
          }
        });
      }
      source.onerror = () => {
        source.close();
        subscriber.error(new Error('live updates interrupted'));
      };
      return () => source.close();
    });
  }
}
