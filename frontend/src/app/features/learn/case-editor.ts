import { DatePipe } from '@angular/common';
import { Component, computed, inject, input, linkedSignal, output, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { Observable, of, switchMap, tap } from 'rxjs';

import { messageOf } from '../../core/api/problem';
import { LearnApi } from './learn.api';
import { CaseCard } from './learn.models';
import { leftoversText } from './quiz-words';

let nextId = 0;

type Busy = 'save' | 'approve' | 'delete';

/** One real case under review: the masked text, the right answer and why (RF39). */
@Component({
  selector: 'app-case-editor',
  imports: [DatePipe, MatButtonModule, MatIconModule],
  templateUrl: './case-editor.html',
  styleUrl: './case-editor.scss',
})
export class CaseEditorComponent {
  readonly card = input.required<CaseCard>();
  /** The card as the server has it now, after a save or an approval. */
  readonly changed = output<CaseCard>();
  readonly removed = output<number>();

  private readonly api = inject(LearnApi);

  protected readonly ids = `case-${nextId++}`;
  // what is on the screen; back to the server's version after every save
  protected readonly text = linkedSignal(() => this.card().text);
  protected readonly scam = linkedSignal(() => this.card().scam);
  protected readonly explanation = linkedSignal(() => this.card().explanation);
  protected readonly busy = signal<Busy | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly draft = computed(() => this.card().status === 'DRAFT');
  protected readonly leftovers = computed(() => leftoversText(this.card().leftovers));
  protected readonly blank = computed(() => !this.text().trim() || !this.explanation().trim());
  protected readonly dirty = computed(() => {
    const card = this.card();
    return (
      this.text().trim() !== card.text ||
      this.scam() !== card.scam ||
      this.explanation().trim() !== card.explanation
    );
  });

  protected typed(event: Event): string {
    return (event.target as HTMLTextAreaElement).value;
  }

  protected save(): void {
    this.run('save', this.saved());
  }

  /** What goes into the quiz is what is on the screen: a pending change is saved first. */
  protected approve(): void {
    this.run(
      'approve',
      this.saved().pipe(
        tap((card) => this.changed.emit(card)),
        switchMap((card) => this.api.approveCase(card.id)),
      ),
    );
  }

  protected remove(): void {
    const question = this.draft()
      ? 'Descartar este caso? Ele não vai para o quiz.'
      : 'Tirar este caso do quiz? Ele some do jogo de todos.';
    if (!confirm(question)) {
      return;
    }
    const id = this.card().id;
    this.busy.set('delete');
    this.error.set(null);
    this.api.deleteCase(id).subscribe({
      next: () => this.removed.emit(id),
      error: (failure: unknown) => this.failed(failure),
    });
  }

  private saved(): Observable<CaseCard> {
    if (!this.dirty()) {
      return of(this.card());
    }
    return this.api.editCase(this.card().id, {
      text: this.text().trim(),
      scam: this.scam(),
      explanation: this.explanation().trim(),
    });
  }

  private run(busy: Busy, request: Observable<CaseCard>): void {
    this.busy.set(busy);
    this.error.set(null);
    request.subscribe({
      next: (card) => {
        this.busy.set(null);
        this.changed.emit(card);
      },
      error: (failure: unknown) => this.failed(failure),
    });
  }

  private failed(failure: unknown): void {
    this.busy.set(null);
    this.error.set(messageOf(failure));
  }
}
