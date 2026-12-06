import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { AiStatus, DetectorSetting, Retention } from './settings.models';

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

  detectors(): Observable<DetectorSetting[]> {
    return this.http.get<DetectorSetting[]>('/api/admin/detectors');
  }

  setDetector(id: string, enabled: boolean, weight: number): Observable<DetectorSetting> {
    return this.http.put<DetectorSetting>(`/api/admin/detectors/${encodeURIComponent(id)}`, {
      enabled,
      weight,
    });
  }

  retention(): Observable<Retention> {
    return this.http.get<Retention>('/api/admin/retention');
  }

  setRetention(days: number): Observable<Retention> {
    return this.http.put<Retention>('/api/admin/retention', { days });
  }
}
