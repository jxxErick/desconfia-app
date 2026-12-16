import { DOCUMENT } from '@angular/common';
import { Injectable, effect, inject, signal } from '@angular/core';

import { AuthStore } from '../auth/auth.store';

const LARGE_TEXT_KEY = 'desconfia.largeText';
const HIGH_CONTRAST_KEY = 'desconfia.highContrast';

/**
 * "Letra grande" and "alto contraste" (RNF03); the look itself is light only. Both follow the member's preferences,
 * so they come back on any phone after signing in; this device remembers them for the login page too.
 */
@Injectable({ providedIn: 'root' })
export class ThemeStore {
  private readonly root = inject(DOCUMENT).documentElement;
  private readonly auth = inject(AuthStore);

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
