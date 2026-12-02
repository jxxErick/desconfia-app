import { Component, inject, input, output, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

import { messageOf } from '../../core/api/problem';
import { FamilyApi } from './family.api';
import { HELP_ANSWERS, HelpAnswer, HelpRequestView } from './family.models';

let nextId = 0;

/** The guardian's one-tap answers with an optional note (RF33). */
@Component({
  selector: 'app-help-answer',
  imports: [MatButtonModule, MatIconModule],
  template: `
    <div class="answer-box">
      <label class="note-label" [for]="noteId">Recado (opcional)</label>
      <textarea
        [id]="noteId"
        rows="2"
        maxlength="500"
        placeholder="Ex.: Não pague nada, eu te ligo."
        [value]="note()"
        (input)="onNote($event)"
      ></textarea>
      <div class="answers" role="group" aria-label="Responder">
        @for (option of options; track option.answer) {
          <button
            mat-flat-button
            type="button"
            class="answer answer-{{ option.answer }}"
            [disabled]="sending() !== null"
            (click)="send(option.answer)"
          >
            <mat-icon aria-hidden="true">{{ option.icon }}</mat-icon>
            {{ sending() === option.answer ? 'Enviando…' : option.label }}
          </button>
        }
      </div>
      @if (error(); as message) {
        <p class="form-error" role="alert">{{ message }}</p>
      }
    </div>
  `,
  styleUrl: './help.scss',
})
export class HelpAnswerComponent {
  readonly request = input.required<HelpRequestView>();
  readonly answered = output<HelpRequestView>();

  private readonly api = inject(FamilyApi);

  protected readonly noteId = `help-note-${nextId++}`;
  protected readonly options = HELP_ANSWERS;
  protected readonly note = signal('');
  protected readonly sending = signal<HelpAnswer | null>(null);
  protected readonly error = signal<string | null>(null);

  protected onNote(event: Event): void {
    this.note.set((event.target as HTMLTextAreaElement).value);
  }

  protected send(answer: HelpAnswer): void {
    this.sending.set(answer);
    this.error.set(null);
    this.api.answer(this.request().id, answer, this.note()).subscribe({
      next: (updated) => {
        this.sending.set(null);
        this.note.set('');
        this.answered.emit(updated);
      },
      error: (failure: unknown) => {
        this.sending.set(null);
        this.error.set(messageOf(failure));
      },
    });
  }
}
