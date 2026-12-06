import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';

import { DetectorsCard, firedText, groupSummary, weightLabel } from './detectors-card';
import { SettingsApi } from './settings.api';
import { DetectorSetting } from './settings.models';

const DETECTORS: DetectorSetting[] = [
  {
    id: 'MSG_URGENCY',
    title: 'Pressa ou ameaça',
    group: 'MESSAGE',
    enabled: true,
    weight: 1,
    fired: 3,
  },
  {
    id: 'MSG_PRIZE',
    title: 'Prêmio, sorteio ou dinheiro a receber',
    group: 'MESSAGE',
    enabled: false,
    weight: 1,
    fired: 0,
  },
  {
    id: 'BOLETO_CHECK_DIGIT',
    title: 'Os números do boleto não batem',
    group: 'PAYMENT',
    enabled: true,
    weight: 0.5,
    fired: 1,
  },
];

type Save = (id: string, enabled: boolean, weight: number) => Observable<DetectorSetting>;

function render(save: Save) {
  const setDetector = vi.fn(save);
  TestBed.configureTestingModule({
    providers: [
      { provide: SettingsApi, useValue: { detectors: () => of(DETECTORS), setDetector } },
    ],
  });
  const fixture = TestBed.createComponent(DetectorsCard);
  fixture.detectChanges();
  return { fixture, element: fixture.nativeElement as HTMLElement, setDetector };
}

const echo: Save = (id, enabled, weight) =>
  of({ ...DETECTORS.find((detector) => detector.id === id)!, enabled, weight });

function rowOf(element: HTMLElement, title: string): HTMLElement {
  const row = [...element.querySelectorAll<HTMLElement>('.detector')].find((item) =>
    item.textContent?.includes(title),
  );
  if (!row) {
    throw new Error(`no row for ${title}`);
  }
  return row;
}

describe('detector words', () => {
  it('says how often a detector found something', () => {
    expect(firedText(0)).toBe('Não achou nada nos últimos 90 dias.');
    expect(firedText(1)).toBe('Achou algo em 1 análise nos últimos 90 dias.');
    expect(firedText(4)).toBe('Achou algo em 4 análises nos últimos 90 dias.');
  });

  it('names the weights', () => {
    expect(weightLabel(1)).toBe('1× (normal)');
    expect(weightLabel(0.25)).toBe('0,25×');
    expect(weightLabel(1.1)).toBe('1,1×');
  });

  it('tells what changed in a closed group', () => {
    expect(groupSummary(DETECTORS)).toBe('3 detectores · 1 desligado · 1 com outro peso');
    expect(groupSummary([DETECTORS[0]])).toBe('1 detector');
  });
});

describe('DetectorsCard', () => {
  it('groups the detectors by where they look', () => {
    const { element } = render(echo);

    const groups = [...element.querySelectorAll('summary')].map((summary) => [
      summary.querySelector('.group-title')?.textContent?.trim(),
      summary.querySelector('.muted')?.textContent?.trim(),
    ]);
    expect(groups).toEqual([
      ['Na mensagem', '2 detectores · 1 desligado'],
      ['No boleto e no Pix', '1 detector · 1 com outro peso'],
    ]);
    const boleto = rowOf(element, 'Os números do boleto não batem');
    expect(boleto.querySelector<HTMLSelectElement>('select')!.value).toBe('0.5');
    expect(boleto.querySelector('.fired')?.textContent).toContain('1 análise');
    // a detector switched off has no weight to choose
    const prize = rowOf(element, 'Prêmio, sorteio');
    expect(prize.querySelector<HTMLSelectElement>('select')!.disabled).toBe(true);
  });

  it('switches a detector off at once and says so', () => {
    const { fixture, element, setDetector } = render(echo);

    rowOf(element, 'Pressa ou ameaça')
      .querySelector<HTMLButtonElement>('button[role="switch"]')!
      .click();
    fixture.detectChanges();

    expect(setDetector).toHaveBeenCalledWith('MSG_URGENCY', false, 1);
    expect(element.querySelector('[role="status"]:last-child')?.textContent).toBe(
      'Pressa ou ameaça: desligado, peso 1× (normal).',
    );
    expect(
      rowOf(element, 'Pressa ou ameaça').querySelector<HTMLSelectElement>('select')!.disabled,
    ).toBe(true);
  });

  it('changes the weight', () => {
    const { fixture, element, setDetector } = render(echo);

    const select = rowOf(element, 'Pressa ou ameaça').querySelector<HTMLSelectElement>('select')!;
    select.value = '1.5';
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    expect(setDetector).toHaveBeenCalledWith('MSG_URGENCY', true, 1.5);
    expect(text(element)).toContain('Pressa ou ameaça: ligado, peso 1,5×.');
  });

  it('puts the weight back and explains when saving fails', () => {
    const failure = new HttpErrorResponse({
      status: 400,
      error: { detail: 'O peso vai de 0,25 a 2.' },
    });
    const { fixture, element } = render(() => throwError(() => failure));

    const select = rowOf(element, 'Os números do boleto').querySelector<HTMLSelectElement>(
      'select',
    )!;
    select.value = '2';
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();

    expect(select.value).toBe('0.5');
    expect(element.querySelector('[role="alert"]')?.textContent?.trim()).toBe(
      'O peso vai de 0,25 a 2.',
    );
  });
});

function text(element: HTMLElement): string {
  return element.textContent?.replace(/\s+/g, ' ') ?? '';
}
