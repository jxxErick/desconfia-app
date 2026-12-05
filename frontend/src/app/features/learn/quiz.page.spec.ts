import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';

import { LearnApi } from './learn.api';
import { QuizResult, QuizTurn } from './learn.models';
import { QuizPage } from './quiz.page';

const FIRST: QuizTurn = {
  cardId: 7,
  text: 'Oi mãe, troquei de número, salva esse. Consegue fazer um Pix pra mim?',
  realCase: false,
  progress: { answered: 0, correct: 0, streak: 0, bestStreak: 0 },
};

const SECOND: QuizTurn = {
  cardId: 8,
  text: 'Mãe, cheguei em casa. Amanhã passo aí no almoço.',
  realCase: false,
  progress: { answered: 1, correct: 1, streak: 1, bestStreak: 1 },
};

const RIGHT: QuizResult = {
  correct: true,
  scam: true,
  scamType: 'FAKE_RELATIVE',
  scamTitle: 'Golpe do falso parente',
  explanation: 'Número novo que logo pede dinheiro é o golpe do falso parente.',
  progress: { answered: 1, correct: 1, streak: 1, bestStreak: 1 },
};

const WRONG: QuizResult = {
  correct: false,
  scam: false,
  scamType: null,
  scamTitle: null,
  explanation: 'Recado de família que não pede dinheiro, código nem segredo.',
  progress: { answered: 4, correct: 3, streak: 0, bestStreak: 3 },
};

interface FakeApi {
  turns: (QuizTurn | null)[];
  answers: { cardId: number; saidScam: boolean }[];
  result: Observable<QuizResult>;
}

async function render(api: FakeApi, firstCard?: Observable<QuizTurn | null>) {
  let calls = 0;
  TestBed.configureTestingModule({
    providers: [
      provideRouter([]),
      {
        provide: LearnApi,
        useValue: {
          nextCard: () => (calls++ === 0 && firstCard ? firstCard : of(api.turns.shift() ?? null)),
          answer: (cardId: number, saidScam: boolean) => {
            api.answers.push({ cardId, saidScam });
            return api.result;
          },
        },
      },
    ],
  });
  const fixture = TestBed.createComponent(QuizPage);
  await fixture.whenStable();
  const page = fixture.nativeElement as HTMLElement;
  const click = async (selector: string) => {
    page.querySelector<HTMLElement>(selector)!.click();
    await fixture.whenStable();
  };
  return { fixture, page, click };
}

function fakeApi(result: QuizResult, ...turns: (QuizTurn | null)[]): FakeApi {
  return { turns, answers: [], result: of(result) };
}

describe('QuizPage', () => {
  it('shows the message to judge, with the two answers and no result yet', async () => {
    const { page } = await render(fakeApi(RIGHT, FIRST));

    expect(page.querySelector('app-swipe-card')?.textContent).toContain('troquei de número');
    expect(
      [...page.querySelectorAll('.choice')].map((button) => button.textContent?.trim()),
    ).toEqual(['flag É golpe', 'check Não é golpe']);
    expect(page.querySelector('.result')).toBeNull();
    expect(page.querySelector('.progress')).toBeNull();
    expect(page.querySelector('.real-case')).toBeNull();
  });

  it('a message of the family itself says it is a real case', async () => {
    const { page } = await render(
      fakeApi(RIGHT, { ...FIRST, text: 'Oi mãe, é a [nome]. Pix de [valor]?', realCase: true }),
    );

    expect(page.querySelector('app-swipe-card .real-case')?.textContent).toContain(
      'Caso real da família',
    );
  });

  it('a right answer says so, names the scam, explains and links to the library', async () => {
    const api = fakeApi(RIGHT, FIRST);
    const { page, click } = await render(api);

    await click('.choice.scam');

    expect(api.answers).toEqual([{ cardId: 7, saidScam: true }]);
    const result = page.querySelector('.result')!;
    expect(result.querySelector('h2')?.textContent).toContain('Acertou!');
    expect(result.querySelector('.answer')?.textContent).toContain(
      'É golpe: Golpe do falso parente',
    );
    expect(result.textContent).toContain('Número novo que logo pede dinheiro');
    expect(result.querySelector('a.learn-more')?.getAttribute('href')).toBe(
      '/aprender/golpes/FAKE_RELATIVE',
    );
    expect(page.querySelector('.choices')).toBeNull();
    expect(page.querySelector('app-swipe-card')?.getAttribute('aria-disabled')).toBe('true');
    expect(page.querySelector('.progress')?.textContent).toContain('1 acerto seguido');
  });

  it('a wrong answer shows the right one kindly, with the streak back to zero', async () => {
    const api = fakeApi(WRONG, SECOND);
    const { page, click } = await render(api);

    await click('.choice.scam');

    const result = page.querySelector('.result')!;
    expect(result.querySelector('h2')?.textContent).toContain('Quase!');
    expect(result.querySelector('.answer')?.textContent?.trim()).toBe('Não é golpe');
    expect(result.querySelector('a.learn-more')).toBeNull();
    const progress = page.querySelector('.progress')?.textContent;
    expect(progress).toContain('0 acertos seguidos');
    expect(progress).toContain('Recorde: 3');
    expect(progress).toContain('Acertou 3 de 4');
  });

  it('the arrow keys on the card answer too', async () => {
    const api = fakeApi(WRONG, SECOND);
    const { page, fixture } = await render(api);

    page
      .querySelector('app-swipe-card')!
      .dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true }));
    await fixture.whenStable();

    expect(api.answers).toEqual([{ cardId: 8, saidScam: false }]);
  });

  it('"Próxima carta" brings the next message and clears the result', async () => {
    const { page, click } = await render(fakeApi(RIGHT, FIRST, SECOND));

    await click('.choice.scam');
    await click('.result button.next');

    expect(page.querySelector('app-swipe-card')?.textContent).toContain('cheguei em casa');
    expect(page.querySelector('.result')).toBeNull();
    expect(page.querySelector('.choices')).not.toBeNull();
    expect(page.querySelector('.progress')?.textContent).toContain('1 acerto seguido');
  });

  it('says so when there is no card to play', async () => {
    const { page } = await render(fakeApi(RIGHT, null));

    expect(page.textContent).toContain('Ainda não tem cartas para jogar');
    expect(page.querySelector('app-swipe-card')).toBeNull();
  });

  it('says what went wrong when the card does not load', async () => {
    const { page } = await render(
      fakeApi(RIGHT),
      throwError(
        () => new HttpErrorResponse({ status: 500, error: { detail: 'Deu errado aqui.' } }),
      ),
    );

    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Deu errado aqui.');
    expect(page.querySelector('[role="status"]')).toBeNull();
  });
});
