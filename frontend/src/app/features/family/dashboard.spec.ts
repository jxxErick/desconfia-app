import { TestBed } from '@angular/core/testing';

import { axisTicks, monthAndYear, monthName, monthShort, readout } from './dashboard';
import { DashboardMonth } from './family.models';
import { RankedBars, shareOf } from './ranked-bars';
import { VerdictColumns } from './verdict-columns';

const MONTHS: DashboardMonth[] = [
  { month: '2026-10', noSigns: 2, suspicious: 1, likelyScam: 0, inconclusive: 0, avoided: 0 },
  { month: '2026-11', noSigns: 0, suspicious: 0, likelyScam: 0, inconclusive: 0, avoided: 0 },
  { month: '2026-12', noSigns: 3, suspicious: 1, likelyScam: 2, inconclusive: 1, avoided: 1 },
];

describe('dashboard figures', () => {
  it('rounds the axis to steps of 1, 2 or 5 that hold the tallest column', () => {
    expect(axisTicks(0)).toEqual([0, 1]);
    expect(axisTicks(1)).toEqual([0, 1]);
    expect(axisTicks(3)).toEqual([0, 1, 2, 3]);
    expect(axisTicks(7)).toEqual([0, 2, 4, 6, 8]);
    expect(axisTicks(23)).toEqual([0, 10, 20, 30]);
    expect(axisTicks(100)).toEqual([0, 50, 100]);
  });

  it('names the months in Portuguese', () => {
    expect(monthName('2026-12')).toBe('dezembro');
    expect(monthShort('2026-03')).toBe('mar');
    expect(monthAndYear('2027-01')).toBe('janeiro de 2027');
  });

  it('says the whole month in words', () => {
    expect(readout(MONTHS[2])).toBe(
      'dezembro de 2026: 7 mensagens conferidas (Golpe provável: 2, Suspeito: 1,' +
        ' Não deu para analisar: 1, Nenhum sinal de golpe: 3); 1 golpe evitado',
    );
  });

  it('gives a share of the flagged messages', () => {
    expect(shareOf(2, 5)).toBe('40% das 5 mensagens com alerta');
    expect(shareOf(1, 1)).toBe('100% da única mensagem com alerta');
    expect(shareOf(1, 0)).toBe('');
  });
});

describe('VerdictColumns', () => {
  function render(months: DashboardMonth[]) {
    const fixture = TestBed.createComponent(VerdictColumns);
    fixture.componentRef.setInput('months', months);
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  it('stacks the verdicts from the scams up, against a round axis', () => {
    const { element } = render(MONTHS);

    const ticks = [...element.querySelectorAll('.tick')].map((tick) => tick.textContent?.trim());
    expect(ticks).toEqual(['0', '2', '4', '6', '8']);
    const stacks = [...element.querySelectorAll<HTMLElement>('.stack')];
    expect(stacks.map((stack) => stack.style.height)).toEqual(['37.5%', '0%', '87.5%']);

    const december = [...stacks[2].querySelectorAll<HTMLElement>('.segment')];
    expect(december.map((segment) => segment.style.flexGrow)).toEqual(['2', '1', '1', '3']);
    expect(december.map((segment) => segment.classList.contains('cap'))).toEqual([
      false,
      false,
      false,
      true,
    ]);
    // only the current month carries its total on the cap
    expect([...element.querySelectorAll('.cap-label')].map((label) => label.textContent)).toEqual([
      '7',
    ]);
    const months = [...element.querySelectorAll('.month')].map((month) =>
      month.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(months).toEqual(['out 2026', 'nov', 'dez']);
  });

  it('has a legend with an icon and a label for every verdict', () => {
    const { element } = render(MONTHS);

    const legend = [...element.querySelectorAll('.legend li')].map((item) =>
      item.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(legend).toEqual([
      'dangerous Golpe provável',
      'warning Suspeito',
      'help Não deu para analisar',
      'search_check Nenhum sinal de golpe',
    ]);
  });

  it('shows the whole month on focus, and reads it to a screen reader', () => {
    const { fixture, element } = render(MONTHS);
    const slots = element.querySelectorAll<HTMLElement>('.slot');

    expect(slots[2].getAttribute('aria-label')).toBe(readout(MONTHS[2]));
    slots[2].dispatchEvent(new Event('focus'));
    fixture.detectChanges();

    const tooltip = element.querySelector<HTMLElement>('.tooltip')!;
    expect(tooltip.textContent).toContain('dezembro de 2026');
    expect(tooltip.textContent?.replace(/\s+/g, ' ')).toContain('7 no total · 1 golpe evitado');
    expect(slots[2].classList).toContain('active');
    // the last column has its room on the left: the tooltip ends a third of the plot from the right
    expect(tooltip.classList).toContain('flip');
    expect(tooltip.style.getPropertyValue('--edge')).toMatch(/^33\.3+\d*%$/);

    slots[2].dispatchEvent(new Event('blur'));
    fixture.detectChanges();
    expect(element.querySelector('.tooltip')).toBeNull();

    slots[0].dispatchEvent(new Event('focus'));
    fixture.detectChanges();
    expect(element.querySelector('.tooltip')?.classList).not.toContain('flip');
  });

  it('shows every number in a table', () => {
    const { fixture, element } = render(MONTHS);

    element.querySelector<HTMLButtonElement>('.view-toggle')!.click();
    fixture.detectChanges();

    expect(element.querySelector('.chart')).toBeNull();
    const rows = [...element.querySelectorAll('tbody tr')];
    expect(rows.map((row) => row.querySelector('th')?.textContent)).toEqual([
      'outubro de 2026',
      'novembro de 2026',
      'dezembro de 2026',
    ]);
    expect([...rows[2].querySelectorAll('td')].map((cell) => cell.textContent)).toEqual([
      '2',
      '1',
      '1',
      '3',
      '7',
      '1',
    ]);
  });

  it('says so when nothing was checked in the period', () => {
    const { element } = render([MONTHS[1]]);

    expect(element.textContent).toContain('Nenhuma mensagem conferida nesse período.');
    expect(element.querySelector('.chart')).toBeNull();
  });
});

describe('RankedBars', () => {
  it('draws the bars to scale with the value at the tip, and the share on focus', () => {
    const fixture = TestBed.createComponent(RankedBars);
    fixture.componentRef.setInput('items', [
      { label: 'Itaú', count: 4 },
      { label: 'Correios', count: 1 },
    ]);
    fixture.componentRef.setInput('of', 5);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    const bars = [...element.querySelectorAll<HTMLElement>('.bar')];
    expect(bars.map((bar) => bar.style.width)).toEqual(['100%', '25%']);
    expect([...element.querySelectorAll('.value')].map((value) => value.textContent)).toEqual([
      '4',
      '1',
    ]);

    const rows = element.querySelectorAll<HTMLElement>('li');
    expect(rows[1].getAttribute('aria-label')).toBe('Correios: 1, 20% das 5 mensagens com alerta');
    rows[1].dispatchEvent(new Event('focus'));
    fixture.detectChanges();
    expect(element.querySelector('.tooltip')?.textContent).toBe('20% das 5 mensagens com alerta');
  });
});
