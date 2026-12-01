import { DOCUMENT } from '@angular/common';
import { Injectable, effect, inject, signal } from '@angular/core';

export type ThemeChoice = 'system' | 'light' | 'dark';

const THEME_KEY = 'desconfia.theme';
const LARGE_TEXT_KEY = 'desconfia.largeText';

/** Theme and "letra grande", remembered on this device. */
@Injectable({ providedIn: 'root' })
export class ThemeStore {
  private readonly root = inject(DOCUMENT).documentElement;

  readonly theme = signal<ThemeChoice>(read(THEME_KEY, 'system') as ThemeChoice);
  readonly largeText = signal(read(LARGE_TEXT_KEY, 'false') === 'true');

  constructor() {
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
