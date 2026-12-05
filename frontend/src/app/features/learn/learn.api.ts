import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { ScamTypeEntry } from './learn.models';

@Injectable({ providedIn: 'root' })
export class LearnApi {
  private readonly http = inject(HttpClient);

  scamTypes(): Observable<ScamTypeEntry[]> {
    return this.http.get<ScamTypeEntry[]>('/api/library/scam-types');
  }
}
