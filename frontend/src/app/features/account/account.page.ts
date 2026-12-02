import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { Router } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { Preferences } from '../../core/auth/auth.models';
import { AuthStore } from '../../core/auth/auth.store';
import { ThemeStore } from '../../core/theme/theme.store';

const THEME_LABELS = { system: 'igual ao celular', light: 'claro', dark: 'escuro' } as const;

/** Each member's own settings: bigger letters, more contrast, theme and e-mail notices (RNF03, RF34). */
@Component({
  selector: 'app-account-page',
  imports: [
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSlideToggleModule,
  ],
  templateUrl: './account.page.html',
  styleUrl: './account.page.scss',
})
export class AccountPage {
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);
  protected readonly theme = inject(ThemeStore);

  protected readonly user = this.auth.user;
  protected readonly themeLabel = computed(() => THEME_LABELS[this.theme.theme()]);
  protected readonly email = signal(this.auth.user()?.email ?? '');
  protected readonly saving = signal(false);
  protected readonly saved = signal(false);
  protected readonly error = signal<string | null>(null);

  protected toggleLargeText(on: boolean): void {
    this.theme.largeText.set(on);
    this.save({ largeText: on });
  }

  protected toggleContrast(on: boolean): void {
    this.theme.highContrast.set(on);
    this.save({ highContrast: on });
  }

  protected toggleEmail(on: boolean): void {
    this.save({ notifyByEmail: on, email: this.email().trim() || null });
  }

  protected onEmail(event: Event): void {
    this.email.set((event.target as HTMLInputElement).value);
    this.saved.set(false);
  }

  protected saveEmail(event: Event): void {
    event.preventDefault();
    const email = this.email().trim() || null;
    this.save({ email, notifyByEmail: email !== null });
  }

  protected async logout(): Promise<void> {
    await this.auth.logout();
    await this.router.navigateByUrl('/entrar');
  }

  private save(change: Partial<Preferences>): void {
    const user = this.user();
    if (!user) {
      return;
    }
    const preferences: Preferences = {
      largeText: user.largeText,
      highContrast: user.highContrast,
      notifyByEmail: user.notifyByEmail,
      email: user.email,
      ...change,
    };
    this.saving.set(true);
    this.saved.set(false);
    this.error.set(null);
    this.auth.savePreferences(preferences).then(
      () => {
        this.saving.set(false);
        this.saved.set(true);
      },
      (failure: unknown) => {
        this.saving.set(false);
        this.error.set(messageOf(failure));
      },
    );
  }
}
