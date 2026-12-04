import { Location } from '@angular/common';
import { Component, OnInit, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { Router, RouterLink } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { AnalysisApi } from '../analyze/analysis.api';
import { AnalyzeDraft } from '../analyze/analyze-draft';
import { addFiles } from '../analyze/attachments';
import { Shared, SharedInbox } from './shared-inbox';

const NOT_RECEIVED =
  'Não deu para receber o que você compartilhou. Abra o Desconfia e escolha o print ou o PDF por lá.';

/**
 * What the Android share sheet sends: WhatsApp puts the message in "text"; some apps send only "title" or "url".
 * The link goes last unless the text already has it.
 */
export function sharedContent(title?: string, text?: string, url?: string): string {
  const body = (text ?? '').trim() || (title ?? '').trim();
  const link = (url ?? '').trim();
  return link && !body.includes(link) ? [body, link].filter(Boolean).join('\n') : body;
}

/**
 * "Compartilhar > Desconfia" on the phone (RF04): what was shared becomes an analysis right away. A message comes
 * in the address (GET); prints and PDFs come by POST to the service worker (public/sw.js), which keeps them and
 * opens this page with "recebido", or "falhou" when it could not.
 */
@Component({
  selector: 'app-share-page',
  imports: [MatButtonModule, RouterLink],
  template: `
    <section class="page">
      @if (error(); as message) {
        <p class="form-error" role="alert">{{ message }}</p>
        <a mat-flat-button routerLink="/analisar">Ir para a tela de análise</a>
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
  /** the shared files are waiting for this page in the service worker's inbox */
  readonly recebido = input<string>();
  /** the shared files could not be received (no service worker, broken upload) */
  readonly falhou = input<string>();

  private readonly api = inject(AnalysisApi);
  private readonly inbox = inject(SharedInbox);
  private readonly draft = inject(AnalyzeDraft);
  private readonly router = inject(Router);
  private readonly location = inject(Location);

  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    const typed: Shared = {
      title: this.title() ?? '',
      text: this.text() ?? '',
      url: this.url() ?? '',
      files: [],
    };
    // the message leaves the address bar and the browser history at once
    this.location.replaceState('/compartilhar');
    if (this.falhou()) {
      this.error.set(NOT_RECEIVED);
    } else if (this.recebido()) {
      this.inbox.take().then(
        (shared) => this.send(shared),
        () => this.error.set(NOT_RECEIVED),
      );
    } else {
      this.send(typed);
    }
  }

  private send(shared: Shared | null): void {
    const content = shared ? sharedContent(shared.title, shared.text, shared.url) : '';
    const picked = shared?.files ?? [];
    if (!content && picked.length === 0) {
      void this.router.navigateByUrl('/analisar', { replaceUrl: true });
      return;
    }
    const { files, problem } = addFiles([], picked);
    if (problem) {
      // the analyze page shows which file cannot go, with the others ready to send
      this.draft.keep({ text: content, files: picked });
      void this.router.navigateByUrl('/analisar', { replaceUrl: true });
      return;
    }
    const sent = files.length ? this.api.upload(content, files) : this.api.create(content);
    sent.subscribe({
      next: ({ id }) => void this.router.navigateByUrl(`/resultado/${id}`, { replaceUrl: true }),
      error: (failure: unknown) => this.error.set(messageOf(failure)),
    });
  }
}
