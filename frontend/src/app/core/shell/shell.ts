import { NgTemplateOutlet } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, interval, merge, of, switchMap } from 'rxjs';

import { Role } from '../auth/auth.models';
import { AuthStore } from '../auth/auth.store';
import { HelpBadge } from './help-badge';

interface NavItem {
  path: string;
  label: string;
  icon: string;
  only?: Role;
  badge?: boolean;
}

/**
 * At most five on the phone's bottom bar: guardians get five, protected members four. The account (and large
 * text) stays in the menu at the top, so the last tab is for learning.
 */
const NAV_ITEMS: NavItem[] = [
  { path: '/analisar', label: 'Analisar', icon: 'policy' },
  { path: '/historico', label: 'Histórico', icon: 'history' },
  { path: '/ajuda', label: 'Pedidos', icon: 'support_agent', only: 'GUARDIAN', badge: true },
  { path: '/respostas', label: 'Respostas', icon: 'mark_chat_read', only: 'PROTECTED' },
  { path: '/familia', label: 'Família', icon: 'family_restroom', only: 'GUARDIAN' },
  { path: '/aprender', label: 'Aprender', icon: 'school' },
];

const BADGE_REFRESH_MS = 60_000;

/** Sidebar on the PC, bottom bar on the phone. */
@Component({
  selector: 'app-shell',
  imports: [
    NgTemplateOutlet,
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    MatButtonModule,
    MatIconModule,
    MatMenuModule,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  protected readonly user = this.auth.user;
  protected readonly isGuardian = this.auth.isGuardian;
  protected readonly openRequests = signal(0);
  protected readonly items = computed(() => {
    const role = this.user()?.role;
    return NAV_ITEMS.filter((item) => !item.only || item.only === role);
  });

  constructor() {
    if (this.auth.isGuardian()) {
      const badge = inject(HelpBadge);
      merge(
        of(null),
        interval(BADGE_REFRESH_MS),
        this.router.events.pipe(filter((event) => event instanceof NavigationEnd)),
      )
        .pipe(
          switchMap(() => badge.openCount()),
          takeUntilDestroyed(inject(DestroyRef)),
        )
        .subscribe((count) => this.openRequests.set(count));
    }
  }

  protected async logout(): Promise<void> {
    await this.auth.logout();
    await this.router.navigateByUrl('/entrar');
  }
}
