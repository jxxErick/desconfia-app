import {
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { Subscription, switchMap, timer } from 'rxjs';

import { messageOf } from '../../core/api/problem';
import { AuthStore } from '../../core/auth/auth.store';
import { Verdict } from '../analyze/analysis.models';
import { FamilyApi } from './family.api';
import { HelpRequestView } from './family.models';
import { HelpAnswerComponent } from './help-answer';
import { HelpAnswerViewComponent } from './help-answer-view';

const WAIT_FOR_ANSWER_MS = 20_000;
/** The automatic request is made right after the verdict, on the server: give it a few seconds to show up. */
const AUTO_HELP_RETRY_MS = 1_500;
const AUTO_HELP_TRIES = 5;

/**
 * The family part of a result (RF32, RF33): a protected member asks the guardian and waits for the answer here; the
 * guardian sees the question and answers on the spot.
 */
@Component({
  selector: 'app-help-panel',
  imports: [MatButtonModule, MatIconModule, HelpAnswerComponent, HelpAnswerViewComponent],
  templateUrl: './help-panel.html',
  styleUrl: './help.scss',
})
export class HelpPanelComponent {
  readonly analysisId = input.required<string>();
  readonly verdict = input<Verdict | null>(null);

  private readonly api = inject(FamilyApi);
  private readonly auth = inject(AuthStore);
  private readonly destroyRef = inject(DestroyRef);
  private waiting?: Subscription;

  protected readonly guardian = this.auth.isGuardian;
  protected readonly askLabel = computed(
    () => `Perguntar pro ${this.auth.guardianName() ?? 'guardião'}`,
  );
  protected readonly whoAnswers = computed(() => this.auth.guardianName() ?? 'O guardião');
  protected readonly request = signal<HelpRequestView | null>(null);
  protected readonly loaded = signal(false);
  protected readonly asking = signal(false);
  protected readonly changing = signal(false);
  protected readonly note = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly open = computed(() => this.request()?.status === 'OPEN');
  protected readonly notifying = signal(false);
  /** Suspicious or worse for a member with automatic help on: the server asks the guardian on its own. */
  private readonly expectsAutomatic = computed(
    () =>
      !this.auth.isGuardian() &&
      (this.auth.user()?.autoHelp ?? false) &&
      (this.verdict() === 'SUSPICIOUS' || this.verdict() === 'LIKELY_SCAM'),
  );

  constructor() {
    effect(() => {
      const id = this.analysisId();
      // only the id is a dependency: what loading sets must not re-run the effect
      untracked(() => this.load(id));
    });
  }

  protected onNote(event: Event): void {
    this.note.set((event.target as HTMLTextAreaElement).value);
  }

  protected ask(): void {
    this.asking.set(true);
    this.error.set(null);
    this.api.ask(this.analysisId(), this.note()).subscribe({
      next: (request) => {
        this.asking.set(false);
        this.request.set(request);
        this.waitForAnswer();
      },
      error: (failure: unknown) => {
        this.asking.set(false);
        this.error.set(messageOf(failure));
      },
    });
  }

  protected answered(request: HelpRequestView): void {
    this.request.set(request);
    this.changing.set(false);
  }

  private load(analysisId: string, attempt = 0): void {
    this.api
      .forAnalysis(analysisId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (request) => {
          if (!request && this.expectsAutomatic() && attempt < AUTO_HELP_TRIES) {
            this.notifying.set(true);
            timer(AUTO_HELP_RETRY_MS)
              .pipe(takeUntilDestroyed(this.destroyRef))
              .subscribe(() => this.load(analysisId, attempt + 1));
            return;
          }
          this.notifying.set(false);
          this.request.set(request);
          this.loaded.set(true);
          this.waitForAnswer();
        },
        error: () => {
          this.notifying.set(false);
          this.loaded.set(true);
        },
      });
  }

  /** A protected member waiting on this page sees the answer arrive. */
  private waitForAnswer(): void {
    this.waiting?.unsubscribe();
    if (this.guardian() || !this.open()) {
      return;
    }
    this.waiting = timer(WAIT_FOR_ANSWER_MS, WAIT_FOR_ANSWER_MS)
      .pipe(
        switchMap(() => this.api.forAnalysis(this.analysisId())),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((request) => {
        this.request.set(request);
        if (request?.status !== 'OPEN') {
          this.waiting?.unsubscribe();
        }
      });
  }
}
