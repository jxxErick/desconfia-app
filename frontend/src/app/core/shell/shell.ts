import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthStore } from '../auth/auth.store';
import { ThemeStore } from '../theme/theme.store';

interface NavItem {
  path: string;
  label: string;
  icon: string;
  guardianOnly?: boolean;
}

const NAV_ITEMS: NavItem[] = [
  { path: '/analisar', label: 'Analisar', icon: 'policy' },
  { path: '/historico', label: 'Histórico', icon: 'history' },
];

const THEME_LABELS = { system: 'igual ao celular', light: 'claro', dark: 'escuro' } as const;

/** Sidebar on the PC, bottom bar on the phone. */
@Component({
  selector: 'app-shell',
  imports: [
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
  protected readonly theme = inject(ThemeStore);

  protected readonly user = this.auth.user;
  protected readonly items = computed(() =>
    NAV_ITEMS.filter((item) => !item.guardianOnly || this.auth.isGuardian()),
  );
  protected readonly themeLabel = computed(() => THEME_LABELS[this.theme.theme()]);

  protected toggleLargeText(): void {
    this.theme.largeText.update((large) => !large);
  }

  protected async logout(): Promise<void> {
    await this.auth.logout();
    await this.router.navigateByUrl('/entrar');
  }
}
