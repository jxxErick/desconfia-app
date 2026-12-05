import { DOCUMENT } from '@angular/common';
import { Component, afterRenderEffect, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { SpeakButtonComponent } from '../../shared/ui/speak-button';
import { LearnApi } from './learn.api';
import { ScamTypeEntry } from './learn.models';

/** The scam library: how each scam works, its signs and what to do (RF37). A code in the URL opens that one. */
@Component({
  selector: 'app-library-page',
  imports: [MatIconModule, RouterLink, SpeakButtonComponent],
  templateUrl: './library.page.html',
  styleUrl: './library.page.scss',
})
export class LibraryPage {
  private readonly api = inject(LearnApi);
  private readonly document = inject(DOCUMENT);

  /** From the route: /aprender/golpes/FAKE_RELATIVE opens and shows that scam. */
  readonly code = input<string>();

  protected readonly entries = signal<ScamTypeEntry[] | null>(null);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.api
      .scamTypes()
      .pipe(takeUntilDestroyed())
      .subscribe({
        next: (entries) => this.entries.set(entries),
        error: (error) => this.error.set(messageOf(error)),
      });
    afterRenderEffect(() => {
      const code = this.code();
      if (code && this.entries()) {
        this.document.getElementById(`golpe-${code}`)?.scrollIntoView?.({ block: 'start' });
      }
    });
  }

  protected speech(entry: ScamTypeEntry): string {
    return [
      entry.title,
      entry.howItWorks,
      'Sinais',
      ...entry.signs,
      'O que fazer',
      ...entry.whatToDo,
    ].join('. ');
  }
}
