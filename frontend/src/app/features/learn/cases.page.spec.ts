import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';

import { CasesPage } from './cases.page';
import { LearnApi } from './learn.api';
import { CaseCard, CaseCardEdit } from './learn.models';

// synthetic cases: the masks stand where the personal data was
const DRAFT: CaseCard = {
  id: 41,
  status: 'DRAFT',
  text: 'Oi mãe, troquei de número, aqui é a [nome]. Faz um Pix de [valor] para a chave [telefone]',
  scam: true,
  scamType: 'FAKE_RELATIVE',
  scamTitle: 'Golpe do falso parente',
  explanation: 'Número novo que pede dinheiro com pressa.',
  createdAt: '2026-12-05T14:30:00Z',
  approvedAt: null,
  leftovers: [],
};

const IN_QUIZ: CaseCard = {
  ...DRAFT,
  id: 40,
  status: 'APPROVED',
  text: 'Sua encomenda foi taxada. Pague em correios-taxa.top/…',
  scamType: 'DELIVERY_FEE',
  scamTitle: 'Golpe da taxa de entrega',
  explanation: 'Os Correios não cobram taxa por link de mensagem.',
  approvedAt: '2026-12-04T10:00:00Z',
};

const PHONE = /\d{4,5}-\d{4}/;

/** Keeps what the server has, like the real one: an edit is kept, approval moves the card into the quiz. */
function fakeApi(...cards: CaseCard[]) {
  const server = new Map(cards.map((card) => [card.id, card]));
  return {
    caseCards: () => of([...server.values()]),
    editCase: vi.fn((id: number, edit: CaseCardEdit): Observable<CaseCard> => {
      const card = {
        ...server.get(id)!,
        ...edit,
        leftovers: PHONE.test(edit.text) ? ['um telefone'] : [],
      };
      server.set(id, card);
      return of(card);
    }),
    approveCase: vi.fn((id: number): Observable<CaseCard> => {
      const card: CaseCard = {
        ...server.get(id)!,
        status: 'APPROVED',
        approvedAt: '2026-12-05T15:00:00Z',
      };
      server.set(id, card);
      return of(card);
    }),
    deleteCase: vi.fn((id: number): Observable<void> => {
      server.delete(id);
      return of(undefined);
    }),
  };
}

async function render(api: ReturnType<typeof fakeApi>) {
  TestBed.configureTestingModule({
    providers: [provideRouter([]), { provide: LearnApi, useValue: api }],
  });
  const fixture = TestBed.createComponent(CasesPage);
  await fixture.whenStable();
  return { fixture, page: fixture.nativeElement as HTMLElement };
}

async function type(fixture: ComponentFixture<CasesPage>, field: Element, value: string) {
  (field as HTMLTextAreaElement).value = value;
  field.dispatchEvent(new Event('input'));
  await fixture.whenStable();
}

async function click(fixture: ComponentFixture<CasesPage>, element: Element) {
  (element as HTMLElement).click();
  await fixture.whenStable();
}

const drafts = (page: HTMLElement) =>
  page.querySelector('section[aria-labelledby="drafts-title"]')!;
const inQuiz = (page: HTMLElement) =>
  page.querySelector('section[aria-labelledby="approved-title"]');

describe('CasesPage', () => {
  afterEach(() => vi.restoreAllMocks());

  it('lists the cases to review first, then the ones already in the quiz', async () => {
    const { page } = await render(fakeApi(DRAFT, IN_QUIZ));

    expect(drafts(page).querySelector('h2')?.textContent).toContain('Para revisar (1)');
    const draft = drafts(page).querySelector('app-case-editor')!;
    expect(draft.querySelector<HTMLTextAreaElement>('textarea.text')?.value).toBe(DRAFT.text);
    expect(draft.querySelector<HTMLInputElement>('input.is-scam')?.checked).toBe(true);
    expect(draft.textContent).toContain('Golpe do falso parente');
    expect(draft.querySelector('.names')?.textContent).toContain('troque qualquer nome');
    expect(draft.querySelector('button.approve')?.textContent).toContain('Pôr no quiz');

    expect(inQuiz(page)?.querySelector('h2')?.textContent).toContain('No quiz (1)');
    const approved = inQuiz(page)!.querySelector('app-case-editor')!;
    expect(approved.querySelector('button.approve')).toBeNull();
    expect(approved.querySelector('.names')).toBeNull();
    expect(approved.querySelector('button.remove')?.textContent).toContain('Tirar do quiz');
  });

  it('saves only a real change, and says what is still personal', async () => {
    const api = fakeApi(DRAFT);
    const { fixture, page } = await render(api);
    const save = page.querySelector<HTMLButtonElement>('button.save')!;
    expect(save.disabled).toBe(true);

    await type(fixture, page.querySelector('textarea.text')!, '  Mãe, me liga no 99876-5432  ');
    expect(save.disabled).toBe(false);
    await click(fixture, save);

    expect(api.editCase).toHaveBeenCalledWith(41, {
      text: 'Mãe, me liga no 99876-5432',
      scam: true,
      explanation: DRAFT.explanation,
    });
    expect(page.querySelector('.leftovers')?.textContent).toContain(
      'Ainda tem um telefone na carta',
    );
    expect(page.querySelector('.names')).toBeNull();
    expect(save.disabled).toBe(true);
  });

  it('puts a draft into the quiz, saving the change on the screen first', async () => {
    const api = fakeApi(DRAFT);
    const { fixture, page } = await render(api);

    await click(fixture, page.querySelector('input.not-scam')!);
    await type(fixture, page.querySelector('textarea.why')!, 'Era a [nome] mesmo, do número novo.');
    await click(fixture, page.querySelector('button.approve')!);

    expect(api.editCase).toHaveBeenCalledWith(41, {
      text: DRAFT.text,
      scam: false,
      explanation: 'Era a [nome] mesmo, do número novo.',
    });
    expect(api.approveCase).toHaveBeenCalledWith(41);
    expect(drafts(page).textContent).toContain('Nenhum caso esperando');
    const approved = inQuiz(page)!.querySelector('app-case-editor')!;
    expect(approved.querySelector<HTMLInputElement>('input.not-scam')?.checked).toBe(true);
  });

  it('a draft without changes goes straight into the quiz', async () => {
    const api = fakeApi(DRAFT);
    const { fixture, page } = await render(api);

    await click(fixture, page.querySelector('button.approve')!);

    expect(api.editCase).not.toHaveBeenCalled();
    expect(api.approveCase).toHaveBeenCalledWith(41);
  });

  it('says why a card cannot go into the quiz yet', async () => {
    const api = fakeApi(DRAFT);
    api.approveCase.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 422,
            error: {
              detail: 'Ainda tem um telefone na carta. Troque por [telefone] antes de pôr no quiz.',
            },
          }),
      ),
    );
    const { fixture, page } = await render(api);

    await type(fixture, page.querySelector('textarea.text')!, 'Mãe, me liga no 99876-5432');
    await click(fixture, page.querySelector('button.approve')!);

    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Troque por [telefone]');
    expect(page.querySelector('.leftovers')).toBeNull(); // the refusal already says it
    expect(drafts(page).querySelector('h2')?.textContent).toContain('Para revisar (1)');
    expect(page.querySelector<HTMLButtonElement>('button.approve')?.disabled).toBe(false);

    await type(fixture, page.querySelector('textarea.text')!, 'Mãe, me liga no 99876-5431');
    await click(fixture, page.querySelector('button.save')!);

    expect(page.querySelector('[role="alert"]')).toBeNull();
    expect(page.querySelector('.leftovers')?.textContent).toContain('Ainda tem um telefone');
  });

  it('nothing is saved with the text or the reason blank', async () => {
    const { fixture, page } = await render(fakeApi(DRAFT));

    await type(fixture, page.querySelector('textarea.why')!, '   ');

    expect(page.querySelector<HTMLButtonElement>('button.save')?.disabled).toBe(true);
    expect(page.querySelector<HTMLButtonElement>('button.approve')?.disabled).toBe(true);
  });

  it('discards a case only after the guardian confirms', async () => {
    const api = fakeApi(DRAFT);
    const confirm = vi.spyOn(window, 'confirm').mockReturnValue(false);
    const { fixture, page } = await render(api);

    await click(fixture, page.querySelector('button.remove')!);
    expect(confirm).toHaveBeenCalledWith('Descartar este caso? Ele não vai para o quiz.');
    expect(api.deleteCase).not.toHaveBeenCalled();

    confirm.mockReturnValue(true);
    await click(fixture, page.querySelector('button.remove')!);

    expect(api.deleteCase).toHaveBeenCalledWith(41);
    expect(page.querySelector('app-case-editor')).toBeNull();
    expect(page.textContent).toContain('Nenhum caso ainda');
  });

  it('says where the cases come from when there is none', async () => {
    const { page } = await render(fakeApi());

    expect(page.querySelector('.empty')?.textContent).toContain(
      'As mensagens suspeitas que a família analisar aparecem aqui',
    );
  });
});
