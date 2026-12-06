import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { EMPTY, Subject, catchError, startWith, switchMap, tap } from 'rxjs';

import { messageOf } from '../../core/api/problem';
import { DEFAULT_PERIOD, PERIODS, flaggedOf, monthName, totalOf } from './dashboard';
import { FamilyApi } from './family.api';
import { Dashboard } from './family.models';
import { RankedBars } from './ranked-bars';
import { VerdictColumns } from './verdict-columns';

/**
 * The guardian's dashboard (RF41): the scams avoided this month up front, then the period's analyses by verdict
 * and month, the scam types and the brands imitated the most. Counts only, never a message.
 */
@Component({
  selector: 'app-dashboard-page',
  imports: [MatButtonModule, MatIconModule, RankedBars, VerdictColumns],
  templateUrl: './dashboard.page.html',
  styleUrl: './dashboard.page.scss',
})
export class DashboardPage {
  private readonly api = inject(FamilyApi);
  private readonly picks = new Subject<number>();

  protected readonly periods = PERIODS;
  protected readonly monthName = monthName;
  protected readonly totalOf = totalOf;
  protected readonly flaggedOf = flaggedOf;

  protected readonly period = signal<number>(DEFAULT_PERIOD);
  protected readonly data = signal<Dashboard | null>(null);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly current = computed(() => this.data()?.months.at(-1) ?? null);
  protected readonly flagged = computed(() =>
    (this.data()?.months ?? []).reduce((sum, month) => sum + flaggedOf(month), 0),
  );
  protected readonly scamTypes = computed(() =>
    (this.data()?.scamTypes ?? []).map((type) => ({ label: type.title, count: type.count })),
  );
  protected readonly brands = computed(() =>
    (this.data()?.brands ?? []).map((brand) => ({ label: brand.name, count: brand.count })),
  );

  constructor() {
    // a new pick cancels the request still on its way, so the last period chosen is the one shown
    this.picks
      .pipe(
        startWith(DEFAULT_PERIOD),
        tap(() => {
          this.loading.set(true);
          this.error.set(null);
        }),
        switchMap((months) =>
          this.api.dashboard(months).pipe(
            catchError((failure: unknown) => {
              this.error.set(messageOf(failure));
              this.loading.set(false);
              return EMPTY;
            }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((data) => {
        this.data.set(data);
        this.loading.set(false);
      });
  }

  protected pick(months: number): void {
    if (months !== this.period()) {
      this.period.set(months);
      this.picks.next(months);
    }
  }
}
