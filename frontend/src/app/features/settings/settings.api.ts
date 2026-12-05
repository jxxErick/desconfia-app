import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { AiStatus } from './settings.models';

/** The family settings only guardians change (/api/admin). */
@Injectable({ providedIn: 'root' })
export class SettingsApi {
  private readonly http = inject(HttpClient);

  ai(): Observable<AiStatus> {
    return this.http.get<AiStatus>('/api/admin/ai');
  }

  setAi(enabled: boolean): Observable<AiStatus> {
    return this.http.put<AiStatus>('/api/admin/ai', { enabled });
  }
}
