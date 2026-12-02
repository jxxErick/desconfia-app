import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import {
  AcceptInviteRequest,
  AuthStatus,
  Credentials,
  InvitePreview,
  Member,
  Preferences,
  SetupRequest,
} from './auth.models';

/** Who is signed in, as signals. The API is the source of truth (session cookie). */
@Injectable({ providedIn: 'root' })
export class AuthStore {
  private readonly http = inject(HttpClient);
  private readonly state = signal<AuthStatus | null>(null);

  readonly status = this.state.asReadonly();
  readonly user = computed(() => this.state()?.user ?? null);
  readonly signedIn = computed(() => this.user() !== null);
  readonly isGuardian = computed(() => this.user()?.role === 'GUARDIAN');
  readonly setupRequired = computed(() => this.state()?.setupRequired ?? false);
  /** "Erick" for a protected member; null for guardians. */
  readonly guardianName = computed(() => this.user()?.guardianName ?? null);

  async load(): Promise<AuthStatus> {
    const status = await firstValueFrom(this.http.get<AuthStatus>('/api/auth/status'));
    this.state.set(status);
    return status;
  }

  async login(credentials: Credentials): Promise<void> {
    this.state.set(
      await firstValueFrom(this.http.post<AuthStatus>('/api/auth/login', credentials)),
    );
  }

  async setup(request: SetupRequest): Promise<void> {
    const body = { ...request, email: request.email.trim() || null };
    this.state.set(await firstValueFrom(this.http.post<AuthStatus>('/api/auth/setup', body)));
  }

  previewInvite(token: string): Promise<InvitePreview> {
    return firstValueFrom(
      this.http.get<InvitePreview>(`/api/auth/invites/${encodeURIComponent(token)}`),
    );
  }

  /** Spends the invite: the new member comes back signed in. */
  async acceptInvite(token: string, request: AcceptInviteRequest): Promise<void> {
    const body = { ...request, email: request.email.trim() || null };
    this.state.set(
      await firstValueFrom(
        this.http.post<AuthStatus>(`/api/auth/invites/${encodeURIComponent(token)}`, body),
      ),
    );
  }

  async savePreferences(preferences: Preferences): Promise<Member> {
    const member = await firstValueFrom(this.http.put<Member>('/api/me/preferences', preferences));
    this.state.update((current) => ({
      setupRequired: current?.setupRequired ?? false,
      user: member,
    }));
    return member;
  }

  async logout(): Promise<void> {
    try {
      await firstValueFrom(this.http.post<void>('/api/auth/logout', {}));
    } finally {
      this.signedOut();
    }
  }

  /** The session ended on the server (401). */
  signedOut(): void {
    this.state.update((current) => ({
      setupRequired: current?.setupRequired ?? false,
      user: null,
    }));
  }
}
