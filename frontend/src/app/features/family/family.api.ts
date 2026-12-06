import { HttpClient, HttpParams, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';

import { Member, Role } from '../../core/auth/auth.models';
import {
  CreatedInvite,
  Dashboard,
  HelpAnswer,
  HelpRequestView,
  HelpStatus,
  PendingInvite,
} from './family.models';

/**
 * Help requests (/api/help-requests) and, for guardians, members and invites (/api/admin) and the dashboard
 * (/api/dashboard).
 */
@Injectable({ providedIn: 'root' })
export class FamilyApi {
  private readonly http = inject(HttpClient);

  ask(analysisId: string, note: string): Observable<HelpRequestView> {
    return this.http.post<HelpRequestView>(`/api/analyses/${analysisId}/help-requests`, {
      note: note.trim() || null,
    });
  }

  /** Null when nobody asked about this analysis yet (204). */
  forAnalysis(analysisId: string): Observable<HelpRequestView | null> {
    return this.http
      .get<HelpRequestView>(`/api/analyses/${analysisId}/help-request`, { observe: 'response' })
      .pipe(map((response: HttpResponse<HelpRequestView>) => response.body ?? null));
  }

  list(status?: HelpStatus): Observable<HelpRequestView[]> {
    const params = status ? new HttpParams().set('status', status) : undefined;
    return this.http.get<HelpRequestView[]>('/api/help-requests', { params });
  }

  openCount(): Observable<number> {
    return this.http
      .get<{ open: number }>('/api/help-requests/open-count')
      .pipe(map((count) => count.open));
  }

  answer(id: number, answer: HelpAnswer, note: string): Observable<HelpRequestView> {
    return this.http.post<HelpRequestView>(`/api/help-requests/${id}/answer`, {
      answer,
      note: note.trim() || null,
    });
  }

  members(): Observable<Member[]> {
    return this.http.get<Member[]>('/api/admin/members');
  }

  setAutoHelp(id: number, autoHelp: boolean): Observable<Member> {
    return this.http.patch<Member>(`/api/admin/members/${id}`, { autoHelp });
  }

  removeMember(id: number): Observable<void> {
    return this.http.delete<void>(`/api/admin/members/${id}`);
  }

  invite(name: string, role: Role): Observable<CreatedInvite> {
    return this.http.post<CreatedInvite>('/api/admin/invites', { name: name.trim(), role });
  }

  pendingInvites(): Observable<PendingInvite[]> {
    return this.http.get<PendingInvite[]>('/api/admin/invites');
  }

  revokeInvite(id: number): Observable<void> {
    return this.http.delete<void>(`/api/admin/invites/${id}`);
  }

  dashboard(months: number): Observable<Dashboard> {
    const params = new HttpParams().set('months', months);
    return this.http.get<Dashboard>('/api/dashboard', { params });
  }
}
