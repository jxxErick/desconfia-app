import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

import { AuthStore } from '../../core/auth/auth.store';

/** "Analisar": paste or share what looks suspicious. */
@Component({
  selector: 'app-analyze-page',
  imports: [MatButtonModule, MatIconModule],
  templateUrl: './analyze.page.html',
  styleUrl: './analyze.page.scss',
})
export class AnalyzePage {
  private readonly auth = inject(AuthStore);

  protected readonly firstName = computed(() => this.auth.user()?.name.split(' ')[0] ?? '');
  protected readonly content = signal('');

  protected onInput(event: Event): void {
    this.content.set((event.target as HTMLTextAreaElement).value);
  }
}
