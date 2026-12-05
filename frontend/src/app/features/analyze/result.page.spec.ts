import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { AuthStore } from '../../core/auth/auth.store';
import { AnalysisApi } from './analysis.api';
import { AnalysisView, FileView, SignalView } from './analysis.models';
import { ResultPage } from './result.page';

function analysis(files: FileView[], text = 'Pague o boleto hoje'): AnalysisView {
  return {
    id: 'a-1',
    status: 'RUNNING',
    source: 'UPLOAD',
    ownerName: 'Mãe',
    text,
    files,
    score: null,
    verdict: null,
    verdictLabel: null,
    scamType: null,
    scamTitle: null,
    summary: null,
    whatToDo: [],
    aiUsed: false,
    signals: [],
    findings: [],
    notChecked: 0,
    createdAt: '2026-12-03T15:00:00Z',
    completedAt: null,
  };
}

function render(view: AnalysisView): HTMLElement {
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      provideRouter([]),
      { provide: AnalysisApi, useValue: { follow: () => of(view) } },
      { provide: AuthStore, useValue: { user: signal(null), isGuardian: signal(false) } },
    ],
  });
  const fixture = TestBed.createComponent(ResultPage);
  fixture.componentRef.setInput('id', view.id);
  fixture.detectChanges();
  return fixture.nativeElement as HTMLElement;
}

describe('ResultPage and the AI', () => {
  const secrecy: SignalView = {
    code: 'AI_SECRECY',
    severity: 'MEDIUM',
    confidence: 0.8,
    title: 'Pede segredo',
    why: 'Pedir segredo é para ninguém te avisar.',
    start: null,
    end: null,
    scamType: 'FAKE_RELATIVE',
  };
  const urgency: SignalView = { ...secrecy, code: 'MSG_URGENCY', title: 'Pressa ou ameaça' };

  it('says the AI is still reading after the first verdict', () => {
    const page = render({ ...analysis([]), aiUsed: true, verdict: 'SUSPICIOUS', score: 35 });

    expect(page.querySelector('.running')?.textContent).toContain(
      'A IA também está lendo a mensagem',
    );
  });

  it('marks only the signals the AI pointed out', () => {
    const page = render({
      ...analysis([]),
      status: 'DONE',
      aiUsed: true,
      signals: [secrecy, urgency],
    });

    const cards = [...page.querySelectorAll('.signal')];
    expect(cards.map((card) => card.querySelector('.chip.ai') !== null)).toEqual([true, false]);
    expect(page.querySelector('.running')).toBeNull();
    expect(page.textContent).toContain('analisado também pela IA');
  });

  it('keeps the usual wait message when the AI is not reading', () => {
    const page = render(analysis([]));

    expect(page.querySelector('.running')?.textContent).toContain('Ainda verificando');
    expect(page.querySelector('.chip.ai')).toBeNull();
  });
});

describe('ResultPage files', () => {
  it('lists the prints and PDFs that were sent, each opening the file', () => {
    const page = render(
      analysis([
        { id: 7, name: 'print.png', mediaType: 'image/png', size: 250_000 },
        { id: 8, name: 'boleto.pdf', mediaType: 'application/pdf', size: 3_000_000 },
      ]),
    );

    const links = Array.from(page.querySelectorAll<HTMLAnchorElement>('.files a'));
    expect(page.querySelector('#files-title')?.textContent).toContain('Os arquivos');
    expect(links.map((link) => link.getAttribute('href'))).toEqual([
      '/api/analyses/a-1/files/7',
      '/api/analyses/a-1/files/8',
    ]);
    expect(links[0].querySelector('img')?.getAttribute('src')).toBe('/api/analyses/a-1/files/7');
    expect(links[1].querySelector('img')).toBeNull();
    expect(links[1].textContent).toContain('2,9 MB');
  });

  it('warns that the text of pictures may have a wrong letter', () => {
    const page = render(analysis([{ id: 7, name: 'print.png', mediaType: 'image/png', size: 1 }]));

    expect(page.querySelector('#message-title')?.textContent).toContain('O texto');
    expect(page.textContent).toContain('pode ter uma letra ou um número trocado');
  });

  it('keeps the message as it was when there are no files', () => {
    const page = render(analysis([]));

    expect(page.querySelector('.files')).toBeNull();
    expect(page.querySelector('#message-title')?.textContent).toContain('A mensagem');
    expect(page.textContent).not.toContain('lido pela máquina');
  });
});
