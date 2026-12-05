import { Component, computed, input, signal } from '@angular/core';

export interface Highlight {
  start: number;
  end: number;
  rank: number;
  tone: 'low' | 'medium' | 'high';
  title: string;
  why: string;
}

interface Segment {
  text: string;
  highlight: Highlight | null;
  /** Touches another marked part on that side: drawn without a gap, which would read as a space. */
  joinsBefore: boolean;
  joinsAfter: boolean;
}

/**
 * Splits the text at every highlight edge; where highlights overlap, the strongest one wins.
 * Neighbours under the same highlight stay one part.
 */
export function segmentsOf(text: string, highlights: Highlight[]): Segment[] {
  const valid = highlights.filter((h) => h.start >= 0 && h.end <= text.length && h.end > h.start);
  const edges = new Set<number>([0, text.length]);
  valid.forEach((h) => {
    edges.add(h.start);
    edges.add(h.end);
  });
  const sorted = [...edges].sort((a, b) => a - b);
  const parts: { text: string; highlight: Highlight | null }[] = [];
  for (let i = 0; i < sorted.length - 1; i++) {
    const [from, to] = [sorted[i], sorted[i + 1]];
    const covering = valid.filter((h) => h.start <= from && h.end >= to);
    const strongest = covering.reduce<Highlight | null>(
      (best, h) => (best === null || h.rank > best.rank ? h : best),
      null,
    );
    const last = parts.at(-1);
    if (last?.highlight === strongest) {
      last.text += text.slice(from, to);
    } else {
      parts.push({ text: text.slice(from, to), highlight: strongest });
    }
  }
  return parts.map((part, i) => ({
    ...part,
    joinsBefore: part.highlight !== null && (parts[i - 1]?.highlight ?? null) !== null,
    joinsAfter: part.highlight !== null && (parts[i + 1]?.highlight ?? null) !== null,
  }));
}

/** The message with the suspicious parts marked; a tap shows why (RF11). */
@Component({
  selector: 'app-highlighted-text',
  template: `
    <p class="text">
      @for (segment of segments(); track $index) {
        @if (segment.highlight; as highlight) {
          <mark
            [class]="'tone-' + highlight.tone"
            [class.joins-before]="segment.joinsBefore"
            [class.joins-after]="segment.joinsAfter"
            [class.selected]="selected() === highlight"
            tabindex="0"
            role="button"
            [attr.aria-label]="highlight.title + ': ' + segment.text"
            (click)="select(highlight)"
            (keydown.enter)="select(highlight)"
            >{{ segment.text }}</mark
          >
        } @else {
          <span>{{ segment.text }}</span>
        }
      }
    </p>
    @if (selected(); as highlight) {
      <div class="why" role="note">
        <strong>{{ highlight.title }}</strong>
        <span>{{ highlight.why }}</span>
      </div>
    }
  `,
  styleUrl: './highlighted-text.scss',
})
export class HighlightedTextComponent {
  readonly text = input.required<string>();
  readonly highlights = input<Highlight[]>([]);

  protected readonly selected = signal<Highlight | null>(null);
  protected readonly segments = computed(() => segmentsOf(this.text(), this.highlights()));

  protected select(highlight: Highlight): void {
    this.selected.update((current) => (current === highlight ? null : highlight));
  }
}
