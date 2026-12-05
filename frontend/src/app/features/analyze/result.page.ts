import { DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { RouterLink } from '@angular/router';

import { messageOf } from '../../core/api/problem';
import { GolpometerComponent } from '../../shared/ui/golpometer';
import { Highlight, HighlightedTextComponent } from '../../shared/ui/highlighted-text';
import { SpeakButtonComponent } from '../../shared/ui/speak-button';
import { HelpPanelComponent } from '../family/help-panel';
import { AnalysisApi } from './analysis.api';
import { AnalysisView, SEVERITY_LABELS, SEVERITY_ORDER, SignalView } from './analysis.models';
import { isPdf, sizeLabel } from './attachments';
import { FindingHostComponent } from './findings/finding-host';

/** The result: Golpômetro, highlighted message, signals, x-rays and what to do, live while it runs (RF10-RF13). */
@Component({
  selector: 'app-result-page',
  imports: [
    DatePipe,
    MatButtonModule,
    MatIconModule,
    RouterLink,
    GolpometerComponent,
    HighlightedTextComponent,
    SpeakButtonComponent,
    FindingHostComponent,
    HelpPanelComponent,
  ],
  templateUrl: './result.page.html',
  styleUrl: './result.page.scss',
})
export class ResultPage {
  readonly id = input.required<string>();

  private readonly api = inject(AnalysisApi);

  protected readonly analysis = signal<AnalysisView | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly severityLabels = SEVERITY_LABELS;
  protected readonly isPdf = isPdf;
  protected readonly sizeLabel = sizeLabel;

  protected readonly running = computed(() => this.analysis()?.status === 'RUNNING');
  /** The scam in the library, once the verdict is final and names a known scam (RF37). */
  protected readonly libraryCode = computed(() => {
    const analysis = this.analysis();
    const flagged = analysis?.verdict === 'SUSPICIOUS' || analysis?.verdict === 'LIKELY_SCAM';
    return analysis?.status === 'DONE' && flagged && analysis.scamType !== 'GENERIC'
      ? analysis.scamType
      : null;
  });
  protected readonly alerts = computed(() =>
    (this.analysis()?.signals ?? [])
      .filter((signal) => signal.severity !== 'INFO')
      .sort((a, b) => SEVERITY_ORDER[b.severity] - SEVERITY_ORDER[a.severity]),
  );
  protected readonly context = computed(() =>
    (this.analysis()?.signals ?? []).filter((signal) => signal.severity === 'INFO'),
  );
  protected readonly highlights = computed<Highlight[]>(() =>
    (this.analysis()?.signals ?? [])
      .filter((signal) => signal.start !== null && signal.end !== null)
      .map(toHighlight),
  );
  protected readonly speech = computed(() => {
    const analysis = this.analysis();
    if (!analysis?.summary) {
      return '';
    }
    return [analysis.verdictLabel, analysis.summary, 'O que fazer agora:', ...analysis.whatToDo]
      .filter(Boolean)
      .join('. ');
  });

  constructor() {
    effect((onCleanup) => {
      const id = this.id();
      const live = this.api.follow(id).subscribe({
        next: (state) => this.analysis.set(state),
        error: () => this.loadOnce(id),
      });
      onCleanup(() => live.unsubscribe());
    });
  }

  /** The AI's signals have codes of their own (AI_PRESSURE, AI_INJECTION…); the card says so. */
  protected isAi(signal: SignalView): boolean {
    return signal.code.startsWith('AI_');
  }

  protected fileUrl(analysisId: string, fileId: number): string {
    return `/api/analyses/${analysisId}/files/${fileId}`;
  }

  private loadOnce(id: string): void {
    this.api.get(id).subscribe({
      next: (state) => this.analysis.set(state),
      error: (failure: unknown) =>
        this.error.set(messageOf(failure, 'Não encontramos esta análise.')),
    });
  }
}

function toHighlight(signal: SignalView): Highlight {
  const rank = SEVERITY_ORDER[signal.severity];
  const tone =
    rank >= SEVERITY_ORDER.HIGH ? 'high' : rank === SEVERITY_ORDER.MEDIUM ? 'medium' : 'low';
  return {
    start: signal.start ?? 0,
    end: signal.end ?? 0,
    rank,
    tone,
    title: signal.title,
    why: signal.why,
  };
}
