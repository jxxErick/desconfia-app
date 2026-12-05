import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';

import { AuthStore } from '../../core/auth/auth.store';
import { LearnApi } from './learn.api';
import { QuizProgress } from './learn.models';
import { LearnPage } from './learn.page';

const NEW_PLAYER: QuizProgress = { answered: 0, correct: 0, streak: 0, bestStreak: 0 };

async function render(
  progress: Observable<QuizProgress>,
  { guardian = false, drafts = of(0) }: { guardian?: boolean; drafts?: Observable<number> } = {},
) {
  const draftCount = vi.fn(() => drafts);
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      { provide: LearnApi, useValue: { progress: () => progress, draftCount } },
      { provide: AuthStore, useValue: { isGuardian: signal(guardian) } },
    ],
  });
  const fixture = TestBed.createComponent(LearnPage);
  await fixture.whenStable();
  return { page: fixture.nativeElement as HTMLElement, draftCount };
}

function links(page: HTMLElement): string[] {
  return [...page.querySelectorAll('a.option')].map((link) => link.getAttribute('href') ?? '');
}

describe('LearnPage', () => {
  it('leads to the quiz and to the scam library', async () => {
    const { page, draftCount } = await render(of(NEW_PLAYER));

    expect(links(page)).toEqual(['/aprender/quiz', '/aprender/golpes']);
    expect(page.querySelector('a.option')?.textContent).toContain(
      'Veja mensagens e diga se é golpe ou não',
    );
    expect(draftCount).not.toHaveBeenCalled();
  });

  it('shows the streak of whoever already played', async () => {
    const { page } = await render(of({ answered: 9, correct: 7, streak: 3, bestStreak: 5 }));

    expect(page.querySelector('a.option')?.textContent).toContain('3 acertos seguidos · recorde 5');
  });

  it('still leads to the quiz when the streak does not load', async () => {
    const { page } = await render(throwError(() => new HttpErrorResponse({ status: 500 })));

    expect(page.querySelector('a.option')?.textContent).toContain('Veja mensagens');
  });

  it('a guardian also finds the real cases, with how many wait for review', async () => {
    const { page } = await render(of(NEW_PLAYER), { guardian: true, drafts: of(2) });

    expect(links(page)).toEqual(['/aprender/quiz', '/aprender/golpes', '/aprender/casos']);
    const cases = page.querySelector('a[href="/aprender/casos"]')!;
    expect(cases.textContent).toContain('Casos reais da família');
    expect(cases.querySelector('.waiting')?.textContent).toContain('2 casos para revisar');
  });

  it('a guardian with nothing to review is told so quietly', async () => {
    const { page } = await render(of(NEW_PLAYER), { guardian: true, drafts: of(0) });

    const cases = page.querySelector('a[href="/aprender/casos"]')!;
    expect(cases.textContent).toContain('Nenhum caso novo para revisar');
    expect(cases.querySelector('.waiting')).toBeNull();
  });

  it('the real cases still open when the count does not load', async () => {
    const { page } = await render(of(NEW_PLAYER), {
      guardian: true,
      drafts: throwError(() => new HttpErrorResponse({ status: 500 })),
    });

    expect(page.querySelector('a[href="/aprender/casos"]')?.textContent).toContain(
      'Mensagens suspeitas da família viram cartas',
    );
  });
});
