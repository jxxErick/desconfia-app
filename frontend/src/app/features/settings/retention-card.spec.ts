import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';

import { eraseWarning, periodLabel, RetentionCard, savedText } from './retention-card';
import { SettingsApi } from './settings.api';
import { Retention } from './settings.models';

const RETENTION: Retention = {
  days: 90,
  options: [
    { days: 30, erasesNow: 14 },
    { days: 90, erasesNow: 0 },
    { days: 180, erasesNow: 0 },
    { days: 365, erasesNow: 0 },
  ],
};

type Save = (days: number) => Observable<Retention>;

const echo: Save = (days) =>
  of({ days, options: RETENTION.options.map((option) => ({ ...option, erasesNow: 0 })) });

function render(save: Save = echo) {
  const setRetention = vi.fn(save);
  TestBed.configureTestingModule({
    providers: [
      { provide: SettingsApi, useValue: { retention: () => of(RETENTION), setRetention } },
    ],
  });
  const fixture = TestBed.createComponent(RetentionCard);
  fixture.detectChanges();
  const element = fixture.nativeElement as HTMLElement;
  const radio = (label: string) => {
    const found = [...element.querySelectorAll<HTMLLabelElement>('.period')].find((period) =>
      period.querySelector('.period-label')?.textContent?.includes(label),
    );
    if (!found) {
      throw new Error(`no period ${label}`);
    }
    return found.querySelector<HTMLInputElement>('input')!;
  };
  const pick = (label: string) => {
    radio(label).click();
    fixture.detectChanges();
  };
  const button = (text: string) =>
    [...element.querySelectorAll<HTMLButtonElement>('button')].find((item) =>
      item.textContent?.includes(text),
    );
  return { fixture, element, setRetention, radio, pick, button };
}

describe('retention words', () => {
  it('names the periods', () => {
    expect(periodLabel(30)).toBe('30 dias');
    expect(periodLabel(180)).toBe('6 meses');
    expect(periodLabel(365)).toBe('1 ano');
    expect(periodLabel(45)).toBe('45 dias');
  });

  it('says what a shorter period erases, one or many', () => {
    expect(eraseWarning({ days: 30, erasesNow: 1 })).toBe(
      'Com 30 dias, 1 análise com mais de 30 dias perde o texto, os prints e o raio-X na' +
        ' próxima limpeza, em até uma hora.',
    );
    expect(eraseWarning({ days: 180, erasesNow: 3 })).toContain(
      '3 análises com mais de 6 meses perdem',
    );
  });

  it('reminds that a longer period brings nothing back', () => {
    expect(savedText(90, 365)).toBe('Guardando por 1 ano. O que já foi apagado não volta.');
    expect(savedText(90, 30)).toBe('Guardando por 30 dias.');
  });
});

describe('RetentionCard', () => {
  it('shows the period in force and marks the default', () => {
    const { element, radio } = render();

    expect(radio('90 dias').checked).toBe(true);
    expect(radio('30 dias').checked).toBe(false);
    const labels = [...element.querySelectorAll('.period-label')].map((label) =>
      label.textContent?.trim(),
    );
    expect(labels).toEqual(['30 dias', '90 dias', '6 meses', '1 ano']);
    expect(element.querySelector('.period:has(input[value="90"]) .muted')?.textContent).toBe(
      'padrão',
    );
  });

  it('saves a longer period at once', () => {
    const { element, setRetention, pick, radio } = render();

    pick('1 ano');

    expect(setRetention).toHaveBeenCalledWith(365);
    expect(radio('1 ano').checked).toBe(true);
    expect(element.querySelector('.erase-warning')).toBeNull();
    expect(element.querySelector('p[role="status"]:last-child')?.textContent).toContain(
      'Guardando por 1 ano. O que já foi apagado não volta.',
    );
  });

  it('asks before a period that erases messages now, and saves only on "Apagar"', () => {
    const { element, setRetention, pick, button } = render();

    pick('30 dias');

    expect(setRetention).not.toHaveBeenCalled();
    expect(element.querySelector('.erase-warning [role="alert"]')?.textContent).toContain(
      'Com 30 dias, 14 análises com mais de 30 dias perdem o texto, os prints e o raio-X',
    );
    button('Apagar e guardar por 30 dias')!.click();

    expect(setRetention).toHaveBeenCalledWith(30);
  });

  it('goes back to the period in force on "Cancelar"', () => {
    const { fixture, element, setRetention, pick, radio, button } = render();

    pick('30 dias');
    button('Cancelar')!.click();
    fixture.detectChanges();

    expect(setRetention).not.toHaveBeenCalled();
    expect(element.querySelector('.erase-warning')).toBeNull();
    expect(radio('90 dias').checked).toBe(true);
  });

  it('puts the radio back and says why when saving fails', () => {
    const failure = new HttpErrorResponse({
      status: 422,
      error: { detail: 'Escolha 30, 90, 180 ou 365 dias.' },
    });
    const { fixture, element, pick, radio } = render(() => throwError(() => failure));

    pick('6 meses');
    fixture.detectChanges();

    expect(radio('90 dias').checked).toBe(true);
    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Escolha 30, 90, 180 ou 365 dias.',
    );
  });
});
