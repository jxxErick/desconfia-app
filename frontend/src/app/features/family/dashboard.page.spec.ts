import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';

import { DashboardPage } from './dashboard.page';
import { FamilyApi } from './family.api';
import { Dashboard } from './family.models';

const DASHBOARD: Dashboard = {
  months: [
    { month: '2026-11', noSigns: 4, suspicious: 1, likelyScam: 1, inconclusive: 0, avoided: 0 },
    { month: '2026-12', noSigns: 3, suspicious: 1, likelyScam: 2, inconclusive: 1, avoided: 2 },
  ],
  scamTypes: [
    { code: 'PHISHING', title: 'Link falso (phishing)', count: 3 },
    { code: 'FAKE_RELATIVE', title: 'Falso parente', count: 1 },
  ],
  brands: [{ name: 'Itaú', count: 2 }],
};

function render(api: Partial<Record<keyof FamilyApi, unknown>>) {
  TestBed.configureTestingModule({ providers: [{ provide: FamilyApi, useValue: api }] });
  const fixture = TestBed.createComponent(DashboardPage);
  fixture.detectChanges();
  return { fixture, element: fixture.nativeElement as HTMLElement };
}

function text(element: Element | null): string {
  return element?.textContent?.replace(/\s+/g, ' ').trim() ?? '';
}

describe('DashboardPage', () => {
  it('leads with the scams avoided this month, then the month in numbers', () => {
    const api = { dashboard: vi.fn().mockReturnValue(of(DASHBOARD)) };
    const { element } = render(api);

    expect(api.dashboard).toHaveBeenCalledWith(6);
    expect(text(element.querySelector('.hero .label'))).toBe('Golpes evitados em dezembro');
    expect(text(element.querySelector('.hero-value'))).toBe('2');
    const tiles = [...element.querySelectorAll('.tile')].map((tile) => [
      text(tile.querySelector('.label')),
      text(tile.querySelector('.tile-value')),
    ]);
    expect(tiles).toEqual([
      ['Mensagens conferidas', '7'],
      ['Com alerta', '3'],
    ]);
  });

  it('ranks the scam types and brands against the flagged messages of the period', () => {
    const api = { dashboard: vi.fn().mockReturnValue(of(DASHBOARD)) };
    const { element } = render(api);

    const ranked = element.querySelectorAll('app-ranked-bars');
    expect(ranked).toHaveLength(2);
    expect([...ranked[0].querySelectorAll('.name')].map((name) => text(name))).toEqual([
      'Link falso (phishing)',
      'Falso parente',
    ]);
    expect([...ranked[0].querySelectorAll('.value')].map((value) => text(value))).toEqual([
      '3',
      '1',
    ]);
    // 2 flagged in November and 3 in December
    expect(ranked[1].querySelector('li')?.getAttribute('aria-label')).toBe(
      'Itaú: 2, 40% das 5 mensagens com alerta',
    );
  });

  it('asks for another period and marks it as picked', () => {
    const api = { dashboard: vi.fn().mockReturnValue(of(DASHBOARD)) };
    const { fixture, element } = render(api);

    const twelve = [...element.querySelectorAll<HTMLButtonElement>('.period button')].find(
      (button) => text(button) === '12 meses',
    )!;
    twelve.click();
    fixture.detectChanges();

    expect(api.dashboard).toHaveBeenLastCalledWith(12);
    expect(twelve.getAttribute('aria-pressed')).toBe('true');
    expect(text(element.querySelector('#scam-types + p'))).toContain('últimos 12 meses');
  });

  it('says when there is nothing to rank', () => {
    const empty: Dashboard = { ...DASHBOARD, scamTypes: [], brands: [] };
    const { element } = render({ dashboard: vi.fn().mockReturnValue(of(empty)) });

    expect(element.textContent).toContain('Nenhum alerta nesse período.');
    expect(element.textContent).toContain('Nenhuma marca nesse período.');
  });

  it('shows the reason when the dashboard is not for this user', () => {
    const failure = new HttpErrorResponse({
      status: 403,
      error: { detail: 'Só o guardião vê o painel da família.' },
    });
    const { element } = render({ dashboard: vi.fn().mockReturnValue(throwError(() => failure)) });

    expect(text(element.querySelector('[role="alert"]'))).toBe(
      'Só o guardião vê o painel da família.',
    );
    expect(element.querySelector('.hero')).toBeNull();
  });
});
