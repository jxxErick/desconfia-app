import { Component, computed, input, signal } from '@angular/core';

export interface RankedItem {
  label: string;
  count: number;
}

/** "das 5 mensagens com alerta": what a share is of. */
export function shareOf(count: number, of: number): string {
  if (of <= 0) {
    return '';
  }
  const percent = Math.round((count / of) * 100);
  return of === 1
    ? `${percent}% da única mensagem com alerta`
    : `${percent}% das ${of} mensagens com alerta`;
}

/**
 * Horizontal bars ranked by count, one colour (the parts of a whole, RF41): the name above, the value at the
 * tip; hover, focus or a tap adds the share of the flagged messages.
 */
@Component({
  selector: 'app-ranked-bars',
  template: `
    <ol class="ranked">
      @for (row of rows(); track row.label; let i = $index) {
        <li
          tabindex="0"
          [class.active]="active() === i"
          [attr.aria-label]="row.label + ': ' + row.count + ', ' + row.share"
          (pointerenter)="active.set(i)"
          (pointerleave)="leave(i, $event)"
          (focus)="active.set(i)"
          (blur)="hide(i)"
        >
          <span class="name">{{ row.label }}</span>
          <span class="track">
            <span class="bar" [style.width.%]="row.width"></span>
            <span class="value">{{ row.count }}</span>
          </span>
          @if (active() === i && row.share) {
            <span class="tooltip" aria-hidden="true">{{ row.share }}</span>
          }
        </li>
      }
    </ol>
  `,
  styleUrl: './ranked-bars.scss',
})
export class RankedBars {
  readonly items = input.required<RankedItem[]>();
  /** The flagged messages of the period, which the shares are of. */
  readonly of = input.required<number>();

  protected readonly active = signal<number | null>(null);

  protected readonly rows = computed(() => {
    const items = this.items();
    const max = Math.max(1, ...items.map((item) => item.count));
    return items.map((item) => ({
      ...item,
      width: (item.count / max) * 100,
      share: shareOf(item.count, this.of()),
    }));
  });

  protected hide(index: number): void {
    if (this.active() === index) {
      this.active.set(null);
    }
  }

  protected leave(index: number, event: PointerEvent): void {
    if (event.pointerType === 'mouse') {
      this.hide(index);
    }
  }
}
