import { DatePipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

import { HELP_ANSWERS, HelpRequestView } from './family.models';

/** "Erick respondeu: É golpe", big enough to read at a glance, with the note. */
@Component({
  selector: 'app-help-answer-view',
  imports: [DatePipe, MatIconModule],
  template: `
    @if (option(); as option) {
      <div class="answer-view answer-{{ option.answer }}" role="status">
        <mat-icon aria-hidden="true">{{ option.icon }}</mat-icon>
        <div>
          <p class="who">{{ request().answeredByName ?? 'O guardião' }} respondeu:</p>
          <p class="what">{{ option.label }}</p>
          @if (request().answerNote; as note) {
            <p class="note">“{{ note }}”</p>
          }
          @if (request().answeredAt; as at) {
            <p class="when">{{ at | date: "dd/MM 'às' HH:mm" }}</p>
          }
        </div>
      </div>
    }
  `,
  styleUrl: './help.scss',
})
export class HelpAnswerViewComponent {
  readonly request = input.required<HelpRequestView>();

  protected readonly option = computed(() =>
    HELP_ANSWERS.find((option) => option.answer === this.request().answer),
  );
}
