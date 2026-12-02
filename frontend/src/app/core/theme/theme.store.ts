import { DOCUMENT } from '@angular/common';
import { Injectable, effect, inject, signal } from '@angular/core';

import { AuthStore } from '../auth/auth.store';

export type ThemeChoice = 'system' | 'light' | 'dark';

const THEME_KEY = 'desconfia.theme';
const LARGE_TEXT_KEY = 'desconfia.largeText';
const HIGH_CONTRAST_KEY = 'desconfia.highContrast';

/**
 * Theme, "letra grande" and "alto contraste" (RNF03). Letters and contrast follow the member's preferences, so they
 * come back on any phone after signing in; this device remembers them for the login page too.
 */
@Injectable({ providedIn: 'root' })
export class ThemeStore {
  private readonly root = inject(DOCUMENT).documentElement;
  private readonly auth = inject(AuthStore);

  readonly theme = signal<ThemeChoice>(read(THEME_KEY, 'system') as ThemeChoice);
  readonly largeText = signal(read(LARGE_TEXT_KEY, 'false') === 'true');
  readonly highContrast = signal(read(HIGH_CONTRAST_KEY, 'false') === 'true');

  constructor() {
    effect(() => {
      const user = this.auth.user();
      if (user) {
        this.largeText.set(user.largeText);
        this.highContrast.set(user.highContrast);
      }
    });
    effect(() => {
      const theme = this.theme();
      this.root.classList.toggle('theme-light', theme === 'light');
      this.root.classList.toggle('theme-dark', theme === 'dark');
      write(THEME_KEY, theme);
    });
    effect(() => {
      const large = this.largeText();
      this.root.classList.toggle('large-text', large);
      write(LARGE_TEXT_KEY, String(large));
    });
    effect(() => {
      const contrast = this.highContrast();
      this.root.classList.toggle('high-contrast', contrast);
      write(HIGH_CONTRAST_KEY, String(contrast));
    });
  }

  cycleTheme(): void {
    const order: ThemeChoice[] = ['system', 'light', 'dark'];
    this.theme.update((current) => order[(order.indexOf(current) + 1) % order.length]);
  }
}

function read(key: string, fallback: string): string {
  try {
    return localStorage.getItem(key) ?? fallback;
  } catch {
    return fallback;
  }
}

function write(key: string, value: string): void {
  try {
    localStorage.setItem(key, value);
  } catch {
    // private mode: the choice lasts for this visit only
  }
}
