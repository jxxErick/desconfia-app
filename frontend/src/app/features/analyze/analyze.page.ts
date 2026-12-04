import { httpResource } from '@angular/common/http';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { Router } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { AuthStore } from '../../core/auth/auth.store';
import { AnalysisApi } from './analysis.api';
import { AnalyzeDraft } from './analyze-draft';
import {
  ACCEPTED_TYPES,
  Attachment,
  MAX_FILES,
  PICTURE_TYPES,
  addFiles,
  isPdfFile,
  sizeLabel,
} from './attachments';
import { ContentKind, KIND_ICONS, KIND_LABELS, detectKind } from './content-kind';
import { BoletoXrayComponent } from './findings/boleto-xray';
import { PixXrayComponent } from './findings/pix-xray';
import { BoletoXray, PixXray } from './payment.models';

const INSPECT_DELAY_MS = 350;

/**
 * "Analisar": paste, photograph or pick what looks suspicious (RF01, RF02). Boletos and Pix get an instant x-ray;
 * prints, photos and PDFs go with the message.
 */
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

  protected readonly pictureTypes = PICTURE_TYPES;
  protected readonly acceptedTypes = ACCEPTED_TYPES;
  protected readonly maxFiles = MAX_FILES;
  protected readonly sizeLabel = sizeLabel;

  protected readonly firstName = computed(() => this.auth.user()?.name.split(' ')[0] ?? '');
  protected readonly content = signal('');
  protected readonly kind = computed<ContentKind>(() => detectKind(this.content()));
  protected readonly kindLabel = computed(() => labelOf(this.kind()));
  protected readonly kindIcon = computed(() => iconOf(this.kind()));

  protected readonly attachments = signal<Attachment[]>([]);
  protected readonly fileError = signal<string | null>(null);
  protected readonly full = computed(() => this.attachments().length >= MAX_FILES);
  protected readonly ready = computed(
    () => this.kind() !== 'empty' || this.attachments().length > 0,
  );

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
    // a share with a file that could not go straight to the analysis
    const draft = inject(AnalyzeDraft).take();
    if (draft) {
      this.content.set(draft.text);
      this.settled.set(draft.text);
      this.add(draft.files);
    }
    inject(DestroyRef).onDestroy(() => {
      clearTimeout(this.inspectTimer);
      this.attachments().forEach(release);
    });
  }

  /** Sends the message and the files to the pipeline and opens the live result. */
  protected analyze(): void {
    const text = this.content().trim();
    const files = this.attachments().map((attachment) => attachment.file);
    if ((!text && files.length === 0) || this.sending()) {
      return;
    }
    this.sending.set(true);
    this.sendError.set(null);
    const sent = files.length ? this.api.upload(text, files) : this.api.create(text);
    sent.subscribe({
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

  /** A print pasted on the computer (Ctrl+V) goes to the files, the text stays in the box. */
  protected onPaste(event: ClipboardEvent): void {
    const files = Array.from(event.clipboardData?.files ?? []);
    if (files.length) {
      event.preventDefault();
      this.add(files);
    }
  }

  protected onPick(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.add(Array.from(input.files ?? []));
    // the same file can be picked again after being taken out
    input.value = '';
  }

  protected remove(attachment: Attachment): void {
    release(attachment);
    this.attachments.update((list) => list.filter((kept) => kept !== attachment));
    this.fileError.set(null);
  }

  protected errorOf(error: unknown): string {
    return messageOf(error, 'Não deu para ler este código.');
  }

  private add(picked: File[]): void {
    const current = this.attachments();
    const { files, problem } = addFiles(
      current.map((attachment) => attachment.file),
      picked,
    );
    const added = files.slice(current.length).map((file): Attachment => ({
      file,
      preview: isPdfFile(file) ? null : URL.createObjectURL(file),
    }));
    this.attachments.set([...current, ...added]);
    this.fileError.set(problem);
  }
}

function release(attachment: Attachment): void {
  if (attachment.preview) {
    URL.revokeObjectURL(attachment.preview);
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
