import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';

import { LearnApi } from './learn.api';
import { QuizProgress } from './learn.models';
import { LearnPage } from './learn.page';

async function render(progress: Observable<QuizProgress>) {
  TestBed.configureTestingModule({
    providers: [provideRouter([]), { provide: LearnApi, useValue: { progress: () => progress } }],
  });
  const fixture = TestBed.createComponent(LearnPage);
  await fixture.whenStable();
  return fixture.nativeElement as HTMLElement;
}

describe('LearnPage', () => {
  it('leads to the quiz and to the scam library', async () => {
    const page = await render(of({ answered: 0, correct: 0, streak: 0, bestStreak: 0 }));

    const links = [...page.querySelectorAll('a.option')];
    expect(links.map((link) => link.getAttribute('href'))).toEqual([
      '/aprender/quiz',
      '/aprender/golpes',
    ]);
    expect(links[0].textContent).toContain('Veja mensagens e diga se é golpe ou não');
  });

  it('shows the streak of whoever already played', async () => {
    const page = await render(of({ answered: 9, correct: 7, streak: 3, bestStreak: 5 }));

    expect(page.querySelector('a.option')?.textContent).toContain('3 acertos seguidos · recorde 5');
  });

  it('still leads to the quiz when the streak does not load', async () => {
    const page = await render(throwError(() => new HttpErrorResponse({ status: 500 })));

    expect(page.querySelector('a.option')?.textContent).toContain('Veja mensagens');
  });
});
