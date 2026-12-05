import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';

import { LearnApi } from './learn.api';
import { ScamTypeEntry } from './learn.models';
import { LibraryPage } from './library.page';

const ENTRIES: ScamTypeEntry[] = [
  {
    code: 'FAKE_RELATIVE',
    title: 'Golpe do falso parente',
    howItWorks: 'Alguém diz que trocou de número e pede um Pix.',
    signs: ['Número novo', 'Pedido de dinheiro urgente'],
    whatToDo: ['Não faça o Pix agora.', 'Ligue para o número antigo.'],
  },
  {
    code: 'FAKE_LOAN',
    title: 'Empréstimo falso',
    howItWorks: 'Oferece empréstimo já aprovado e pede uma taxa.',
    signs: ['Empréstimo aprovado sem você pedir'],
    whatToDo: ['Não pague taxa para liberar empréstimo.'],
  },
];

async function render(scamTypes: Observable<ScamTypeEntry[]>, code?: string) {
  TestBed.configureTestingModule({
    providers: [provideRouter([]), { provide: LearnApi, useValue: { scamTypes: () => scamTypes } }],
  });
  const fixture = TestBed.createComponent(LibraryPage);
  if (code) {
    fixture.componentRef.setInput('code', code);
  }
  await fixture.whenStable();
  return fixture.nativeElement as HTMLElement;
}

describe('LibraryPage', () => {
  it('lists every scam with how it works, its signs and what to do', async () => {
    const page = await render(of(ENTRIES));

    const entries = [...page.querySelectorAll<HTMLDetailsElement>('details.entry')];
    expect(entries.map((entry) => entry.querySelector('h2')?.textContent?.trim())).toEqual([
      'Golpe do falso parente',
      'Empréstimo falso',
    ]);
    expect(entries[0].textContent).toContain('trocou de número');
    expect([...entries[0].querySelectorAll('ul li')].map((item) => item.textContent)).toEqual([
      'Número novo',
      'Pedido de dinheiro urgente',
    ]);
    expect(entries[0].querySelectorAll('ol li')).toHaveLength(2);
    expect(entries.every((entry) => !entry.open)).toBe(true);
  });

  it('opens the scam named in the address, the one a result links to', async () => {
    const page = await render(of(ENTRIES), 'FAKE_LOAN');

    expect(page.querySelector<HTMLDetailsElement>('#golpe-FAKE_LOAN')?.open).toBe(true);
    expect(page.querySelector<HTMLDetailsElement>('#golpe-FAKE_RELATIVE')?.open).toBe(false);
  });

  it('says what went wrong when the library does not load', async () => {
    const page = await render(
      throwError(
        () => new HttpErrorResponse({ status: 500, error: { detail: 'Deu errado aqui.' } }),
      ),
    );

    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Deu errado aqui.');
    expect(page.querySelector('details')).toBeNull();
  });
});
