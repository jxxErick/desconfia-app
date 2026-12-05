import {
  Component,
  DestroyRef,
  ElementRef,
  Injector,
  afterNextRender,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { SpeakButtonComponent } from '../../shared/ui/speak-button';
import { LearnApi } from './learn.api';
import { QuizProgress, QuizResult, QuizTurn } from './learn.models';
import { streakText } from './quiz-words';
import { SwipeCardComponent } from './swipe-card';

/**
 * "Golpe ou não?" (RF38): one message at a time; the member answers with a button, a drag (left is a scam, right is
 * not) or the arrow keys, then sees whether it was right and why.
 */
@Component({
  selector: 'app-quiz-page',
  imports: [MatButtonModule, MatIconModule, RouterLink, SpeakButtonComponent, SwipeCardComponent],
  templateUrl: './quiz.page.html',
  styleUrl: './quiz.page.scss',
})
export class QuizPage {
  private readonly api = inject(LearnApi);
  private readonly injector = inject(Injector);
  private readonly destroyRef = inject(DestroyRef);

  /** undefined while loading; null when there is no card to play. */
  protected readonly turn = signal<QuizTurn | null | undefined>(undefined);
  protected readonly result = signal<QuizResult | null>(null);
  /** Kept between cards, so the line does not blink while the next one loads. */
  protected readonly progress = signal<QuizProgress | null>(null);
  protected readonly answering = signal(false);
  protected readonly error = signal<string | null>(null);

  private readonly card = viewChild(SwipeCardComponent);
  private readonly resultPanel = viewChild<ElementRef<HTMLElement>>('resultPanel');

  protected readonly streakText = streakText;

  constructor() {
    this.load(false);
  }

  protected answer(saidScam: boolean): void {
    const turn = this.turn();
    if (!turn || this.answering() || this.result()) {
      return;
    }
    this.answering.set(true);
    this.error.set(null);
    this.api
      .answer(turn.cardId, saidScam)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (result) => {
          this.answering.set(false);
          this.result.set(result);
          this.progress.set(result.progress);
          afterNextRender({ write: () => this.showResult() }, { injector: this.injector });
        },
        error: (error) => {
          this.answering.set(false);
          this.error.set(messageOf(error));
        },
      });
  }

  protected nextCard(): void {
    this.load(true);
  }

  /** Only real scams of the library have a page there. */
  protected libraryCode(result: QuizResult): string | null {
    return result.scam && result.scamType && result.scamType !== 'GENERIC' ? result.scamType : null;
  }

  /** "É golpe: Golpe do falso parente" or "Não é golpe". */
  protected answerLine(result: QuizResult): string {
    if (!result.scam) {
      return 'Não é golpe';
    }
    return result.scamTitle ? `É golpe: ${result.scamTitle}` : 'É golpe';
  }

  protected speech(result: QuizResult): string {
    return [
      result.correct ? 'Acertou!' : 'Quase!',
      this.answerLine(result),
      result.explanation,
    ].join('. ');
  }

  private load(revealCard: boolean): void {
    this.result.set(null);
    this.turn.set(undefined);
    this.error.set(null);
    this.api
      .nextCard()
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (turn) => {
          this.turn.set(turn);
          if (turn) {
            this.progress.set(turn.progress);
          }
          if (revealCard && turn) {
            afterNextRender({ write: () => this.card()?.reveal() }, { injector: this.injector });
          }
        },
        error: (error) => this.error.set(messageOf(error)),
      });
  }

  private showResult(): void {
    const panel = this.resultPanel()?.nativeElement;
    panel?.scrollIntoView?.({ block: 'nearest', behavior: 'smooth' });
    panel?.querySelector<HTMLElement>('h2')?.focus({ preventScroll: true });
  }
}
