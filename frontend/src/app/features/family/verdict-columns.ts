import { Component, computed, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

import {
  VERDICT_SERIES,
  VerdictKey,
  axisTicks,
  monthAndYear,
  monthShort,
  readout,
  totalOf,
} from './dashboard';
import { DashboardMonth } from './family.models';

interface Segment {
  key: VerdictKey;
  count: number;
  /** The top one: rounded, the end of the data. */
  cap: boolean;
}

interface Column {
  month: DashboardMonth;
  name: string;
  short: string;
  /** Under the first month and every January, so a year-long chart says where the year turns. */
  year: string | null;
  total: number;
  /** Of the plot height. */
  height: number;
  segments: Segment[];
  readout: string;
}

/** The color of a verdict in the chart: --fill-likelyScam and so on, set in verdict-columns.scss. */
export function fillOf(key: VerdictKey): string {
  return `var(--fill-${key})`;
}

/**
 * Analyses per month, stacked by verdict (RF41). Columns of at most 24px, square on the baseline and rounded
 * at the top, 2px of surface between segments. Hover, focus or a tap shows the whole month; the table shows
 * every number without them.
 */
@Component({
  selector: 'app-verdict-columns',
  imports: [MatButtonModule, MatIconModule],
  templateUrl: './verdict-columns.html',
  styleUrl: './verdict-columns.scss',
})
export class VerdictColumns {
  readonly months = input.required<DashboardMonth[]>();

  protected readonly series = VERDICT_SERIES;
  protected readonly fillOf = fillOf;
  protected readonly asTable = signal(false);
  protected readonly active = signal<number | null>(null);

  protected readonly ticks = computed(() => axisTicks(Math.max(0, ...this.months().map(totalOf))));
  protected readonly top = computed(() => this.ticks()[this.ticks().length - 1]);
  protected readonly axisWidth = computed(() => String(this.top()).length + 1);
  protected readonly empty = computed(() => this.months().every((month) => totalOf(month) === 0));

  protected readonly columns = computed<Column[]>(() =>
    this.months().map((month, index) => {
      const present = VERDICT_SERIES.map((series) => ({
        key: series.key,
        count: month[series.key],
      })).filter((segment) => segment.count > 0);
      const total = totalOf(month);
      return {
        month,
        name: monthAndYear(month.month),
        short: monthShort(month.month),
        year: index === 0 || month.month.endsWith('-01') ? month.month.slice(0, 4) : null,
        total,
        height: (total / this.top()) * 100,
        segments: present.map((segment, at) => ({ ...segment, cap: at === present.length - 1 })),
        readout: readout(month),
      };
    }),
  );

  /** The tooltip sits beside the column, on the side with more room. */
  protected readonly tip = computed(() => {
    const index = this.active();
    const columns = this.columns();
    if (index === null || index >= columns.length) {
      return null;
    }
    const flip = index >= columns.length / 2;
    const edge = ((flip ? columns.length - index : index + 1) / columns.length) * 100;
    return { column: columns[index], flip, edge };
  });

  protected show(index: number): void {
    this.active.set(index);
  }

  protected hide(index: number): void {
    if (this.active() === index) {
      this.active.set(null);
    }
  }

  /** A finger lifts right after the tap: the focus keeps that tooltip, only a mouse leaving closes it. */
  protected leave(index: number, event: PointerEvent): void {
    if (event.pointerType === 'mouse') {
      this.hide(index);
    }
  }
}
