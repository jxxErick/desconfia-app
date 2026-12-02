import { Location } from '@angular/common';
import { Component, OnInit, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { Router, RouterLink } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { AnalysisApi } from '../analyze/analysis.api';

/**
 * What the Android share sheet sends: WhatsApp puts the message in "text"; some apps send only "title" or "url".
 * The link goes last unless the text already has it.
 */
export function sharedContent(title?: string, text?: string, url?: string): string {
  const body = (text ?? '').trim() || (title ?? '').trim();
  const link = (url ?? '').trim();
  return link && !body.includes(link) ? [body, link].filter(Boolean).join('\n') : body;
}

/** "Compartilhar > Desconfia" on the phone (RF04): the shared message becomes an analysis right away. */
@Component({
  selector: 'app-share-page',
  imports: [MatButtonModule, RouterLink],
  template: `
    <section class="page">
      @if (error(); as message) {
        <p class="form-error" role="alert">{{ message }}</p>
        <a mat-flat-button routerLink="/analisar">Colar a mensagem à mão</a>
      } @else {
        <p class="muted" role="status">Conferindo o que você compartilhou…</p>
      }
    </section>
  `,
})
export class SharePage implements OnInit {
  readonly title = input<string>();
  readonly text = input<string>();
  readonly url = input<string>();

  private readonly api = inject(AnalysisApi);
  private readonly router = inject(Router);
  private readonly location = inject(Location);

  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const content = sharedContent(this.title(), this.text(), this.url());
    // the message leaves the address bar and the browser history at once
    this.location.replaceState('/compartilhar');
    if (!content) {
      void this.router.navigateByUrl('/analisar', { replaceUrl: true });
      return;
    }
    this.api.create(content).subscribe({
      next: ({ id }) => void this.router.navigateByUrl(`/resultado/${id}`, { replaceUrl: true }),
      error: (failure: unknown) => this.error.set(messageOf(failure)),
    });
  }
}
