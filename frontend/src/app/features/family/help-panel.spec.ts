import { registerLocaleData } from '@angular/common';
import localePt from '@angular/common/locales/pt';
import { LOCALE_ID, computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { Member } from '../../core/auth/auth.models';
import { AuthStore } from '../../core/auth/auth.store';
import { FamilyApi } from './family.api';
import { HelpRequestView } from './family.models';
import { HelpPanelComponent } from './help-panel';

registerLocaleData(localePt);

const OPEN: HelpRequestView = {
  id: 7,
  analysisId: 'a-1',
  requesterName: 'Mãe',
  automatic: false,
  note: 'chegou agora, é verdade?',
  status: 'OPEN',
  answer: null,
  answerLabel: null,
  answerNote: null,
  answeredByName: null,
  createdAt: '2026-12-02T10:00:00Z',
  answeredAt: null,
  verdict: 'LIKELY_SCAM',
  score: 96,
  scamTitle: 'Golpe do falso parente',
  excerpt: 'Oi mãe, troquei de número',
};

const ANSWERED: HelpRequestView = {
  ...OPEN,
  status: 'ANSWERED',
  answer: 'SCAM',
  answerLabel: 'É golpe',
  answerNote: 'Não pague, eu te ligo.',
  answeredByName: 'Erick',
  answeredAt: '2026-12-02T10:05:00Z',
};

function member(role: Member['role']): Member {
  return {
    id: role === 'GUARDIAN' ? 1 : 2,
    username: role === 'GUARDIAN' ? 'erick' : 'mae',
    name: role === 'GUARDIAN' ? 'Erick' : 'Mãe',
    email: null,
    role,
    autoHelp: true,
    largeText: false,
    highContrast: false,
    notifyByEmail: false,
    guardianName: role === 'GUARDIAN' ? null : 'Erick',
  };
}

function render(
  role: Member['role'],
  existing: HelpRequestView | null,
  verdict: string | null = null,
  later: HelpRequestView | null = existing,
) {
  const user = signal(member(role));
  const api = {
    forAnalysis: vi.fn().mockReturnValueOnce(of(existing)).mockReturnValue(of(later)),
    ask: vi.fn().mockReturnValue(of(OPEN)),
    answer: vi.fn().mockReturnValue(of(ANSWERED)),
  };
  TestBed.configureTestingModule({
    providers: [
      { provide: LOCALE_ID, useValue: 'pt-BR' },
      { provide: FamilyApi, useValue: api },
      {
        provide: AuthStore,
        useValue: {
          user,
          isGuardian: computed(() => user().role === 'GUARDIAN'),
          guardianName: computed(() => user().guardianName),
        },
      },
    ],
  });
  const fixture = TestBed.createComponent(HelpPanelComponent);
  fixture.componentRef.setInput('analysisId', 'a-1');
  fixture.componentRef.setInput('verdict', verdict);
  fixture.detectChanges();
  return { fixture, api, element: fixture.nativeElement as HTMLElement };
}

function text(element: HTMLElement): string {
  return (element.textContent ?? '').replace(/\s+/g, ' ');
}

function button(element: HTMLElement, label: string): HTMLButtonElement {
  const found = [...element.querySelectorAll('button')].find((b) =>
    (b.textContent ?? '').includes(label),
  );
  if (!found) {
    throw new Error(`no button "${label}"`);
  }
  return found;
}

describe('HelpPanelComponent', () => {
  it('lets a protected member ask the guardian by name', () => {
    const { fixture, api, element } = render('PROTECTED', null);

    button(element, 'Perguntar pro Erick').click();
    fixture.detectChanges();

    expect(api.ask).toHaveBeenCalledWith('a-1', '');
    expect(text(element)).toContain('Pedido enviado');
    expect(text(element)).toContain('Erick vai responder aqui mesmo');
  });

  it('shows the answer in big letters when it arrives', () => {
    const { element } = render('PROTECTED', ANSWERED);

    expect(text(element)).toContain('Erick respondeu:');
    expect(element.querySelector('.what')?.textContent).toBe('É golpe');
    expect(text(element)).toContain('Não pague, eu te ligo.');
  });

  it('lets the guardian answer with one tap', () => {
    const { fixture, api, element } = render('GUARDIAN', OPEN);

    expect(text(element)).toContain('Mãe pediu sua ajuda');
    expect(text(element)).toContain('chegou agora, é verdade?');
    button(element, 'É golpe').click();
    fixture.detectChanges();

    expect(api.answer).toHaveBeenCalledWith(7, 'SCAM', '');
    expect(element.querySelector('.what')?.textContent).toBe('É golpe');
  });

  it('shows nothing to the guardian when nobody asked', () => {
    const { element } = render('GUARDIAN', null);

    expect(element.querySelector('section')).toBeNull();
  });
  it('waits a moment for the request the server makes on its own', () => {
    vi.useFakeTimers();
    try {
      const { fixture, api, element } = render('PROTECTED', null, 'LIKELY_SCAM', OPEN);

      expect(text(element)).toContain('Avisando Erick…');
      vi.advanceTimersByTime(1_500);
      fixture.detectChanges();

      expect(api.forAnalysis).toHaveBeenCalledTimes(2);
      expect(text(element)).toContain('Pedido enviado');
    } finally {
      vi.useRealTimers();
    }
  });
});
