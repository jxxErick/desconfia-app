import { httpResource } from '@angular/common/http';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { Router } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { AuthStore } from '../../core/auth/auth.store';
import { AnalysisApi } from './analysis.api';
import { ContentKind, KIND_ICONS, KIND_LABELS, detectKind } from './content-kind';
import { BoletoXrayComponent } from './findings/boleto-xray';
import { PixXrayComponent } from './findings/pix-xray';
import { BoletoXray, PixXray } from './payment.models';

const INSPECT_DELAY_MS = 350;

/** "Analisar": paste or share what looks suspicious. Boletos and Pix get an instant x-ray. */
@Component({
  selector: 'app-analyze-page',
  imports: [MatButtonModule, MatIconModule, BoletoXrayComponent, PixXrayComponent],
  templateUrl: './analyze.page.html',
  styleUrl: './analyze.page.scss',
})
export class AnalyzePage {
  private readonly auth = inject(AuthStore);
  private readonly api = inject(AnalysisApi);
  private readonly router = inject(Router);
  private inspectTimer: ReturnType<typeof setTimeout> | undefined;

  protected readonly firstName = computed(() => this.auth.user()?.name.split(' ')[0] ?? '');
  protected readonly content = signal('');
  protected readonly kind = computed<ContentKind>(() => detectKind(this.content()));
  protected readonly kindLabel = computed(() => labelOf(this.kind()));
  protected readonly kindIcon = computed(() => iconOf(this.kind()));

  /** The text the x-ray endpoints see, updated shortly after the user stops typing. */
  private readonly settled = signal('');

  protected readonly boleto = httpResource<BoletoXray>(() =>
    inspection(this.settled(), 'boleto', '/api/payment/boleto/inspect'),
  );
  protected readonly pix = httpResource<PixXray>(() =>
    inspection(this.settled(), 'pix', '/api/payment/pix/inspect'),
  );

  protected readonly sending = signal(false);
  protected readonly sendError = signal<string | null>(null);

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.inspectTimer));
  }

  /** Sends the whole content to the pipeline and opens the live result. */
  protected analyze(): void {
    const text = this.content().trim();
    if (!text || this.sending()) {
      return;
    }
    this.sending.set(true);
    this.sendError.set(null);
    this.api.create(text).subscribe({
      next: ({ id }) => void this.router.navigate(['/resultado', id]),
      error: (failure: unknown) => {
        this.sendError.set(messageOf(failure));
        this.sending.set(false);
      },
    });
  }

  protected onInput(event: Event): void {
    const text = (event.target as HTMLTextAreaElement).value;
    this.content.set(text);
    clearTimeout(this.inspectTimer);
    this.inspectTimer = setTimeout(() => this.settled.set(text), INSPECT_DELAY_MS);
  }

  protected errorOf(error: unknown): string {
    return messageOf(error, 'Não deu para ler este código.');
  }
}

function inspection(text: string, kind: ContentKind, url: string) {
  return detectKind(text) === kind ? { url, method: 'POST', body: { text } } : undefined;
}

function labelOf(kind: ContentKind): string {
  return kind === 'empty' ? '' : KIND_LABELS[kind];
}

function iconOf(kind: ContentKind): string {
  return kind === 'empty' ? '' : KIND_ICONS[kind];
}
