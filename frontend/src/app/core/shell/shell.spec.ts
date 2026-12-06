import { computed, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { Member } from '../auth/auth.models';
import { AuthStore } from '../auth/auth.store';
import { HelpBadge } from './help-badge';
import { Shell } from './shell';

function render(role: Member['role'], open = 0) {
  const user = signal({ id: 1, name: 'Erick', role } as Member);
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      { provide: HelpBadge, useValue: { openCount: () => of(open) } },
      {
        provide: AuthStore,
        useValue: { user, isGuardian: computed(() => user().role === 'GUARDIAN') },
      },
    ],
  });
  const fixture = TestBed.createComponent(Shell);
  fixture.detectChanges();
  const element = fixture.nativeElement as HTMLElement;
  const labels = [...element.querySelectorAll('.bottombar .tab-link .label')].map((label) =>
    (label.textContent ?? '').trim(),
  );
  return { fixture, element, labels };
}

/** The links of the account menu, which only exist in the page while it is open. */
async function accountMenuLinks(role: Member['role']): Promise<(string | null)[]> {
  const { fixture, element } = render(role);
  element.querySelector<HTMLButtonElement>('button.account')?.click();
  fixture.detectChanges();
  await fixture.whenStable();
  const links = [...document.querySelectorAll('.mat-mdc-menu-panel a')].map((link) =>
    link.getAttribute('href'),
  );
  fixture.destroy();
  return links;
}

describe('Shell', () => {
  it('gives guardians the requests and the family', () => {
    const { labels } = render('GUARDIAN');

    expect(labels).toEqual(['Analisar', 'Histórico', 'Pedidos', 'Família', 'Aprender']);
  });

  it('gives protected members their answers', () => {
    const { labels } = render('PROTECTED');

    expect(labels).toEqual(['Analisar', 'Histórico', 'Respostas', 'Aprender']);
  });

  it('keeps the dashboard and family settings in the account menu, for guardians only', async () => {
    expect(await accountMenuLinks('GUARDIAN')).toEqual(['/conta', '/painel', '/ajustes']);
    TestBed.resetTestingModule();
    expect(await accountMenuLinks('PROTECTED')).toEqual(['/conta']);
  });

  it('shows how many requests wait for an answer', () => {
    const { element } = render('GUARDIAN', 2);

    expect(element.querySelector('.bottombar .badge')?.textContent).toBe('2');
  });
});
