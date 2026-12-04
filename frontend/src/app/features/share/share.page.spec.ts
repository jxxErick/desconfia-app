import { Location } from '@angular/common';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { AnalysisApi } from '../analyze/analysis.api';
import { AnalyzeDraft } from '../analyze/analyze-draft';
import { SharePage, sharedContent } from './share.page';
import { Shared, SharedInbox } from './shared-inbox';

describe('sharedContent', () => {
  it('takes the WhatsApp message as it is', () => {
    expect(sharedContent('WhatsApp', 'Oi mãe, troquei de número')).toBe(
      'Oi mãe, troquei de número',
    );
  });

  it('adds the link when the text does not have it', () => {
    expect(sharedContent(undefined, 'Olha isso', 'https://golpe.example/x')).toBe(
      'Olha isso\nhttps://golpe.example/x',
    );
    expect(
      sharedContent(undefined, 'Olha https://golpe.example/x', 'https://golpe.example/x'),
    ).toBe('Olha https://golpe.example/x');
  });

  it('falls back to the title or the bare link', () => {
    expect(sharedContent('Promoção imperdível', '', '')).toBe('Promoção imperdível');
    expect(sharedContent(undefined, undefined, 'https://golpe.example')).toBe(
      'https://golpe.example',
    );
  });
});

describe('SharePage', () => {
  it('analyzes what was shared and drops it from the address bar', async () => {
    const create = vi.fn().mockReturnValue(of({ id: 'a-9' }));
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AnalysisApi, useValue: { create } }],
    });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const replaceState = vi.spyOn(TestBed.inject(Location), 'replaceState');
    const fixture = TestBed.createComponent(SharePage);
    fixture.componentRef.setInput('text', 'Seu CPF foi sorteado');

    fixture.detectChanges();
    await fixture.whenStable();

    expect(replaceState).toHaveBeenCalledWith('/compartilhar');
    expect(create).toHaveBeenCalledWith('Seu CPF foi sorteado');
    expect(navigate).toHaveBeenCalledWith('/resultado/a-9', { replaceUrl: true });
  });
});

describe('SharePage with files', () => {
  const print = new File(['png'], 'print.png', { type: 'image/png' });
  const video = new File(['mp4'], 'video.mp4', { type: 'video/mp4' });

  function setUp(shared: Shared | null | Error) {
    const upload = vi.fn().mockReturnValue(of({ id: 'a-9' }));
    const take = vi.fn(() =>
      shared instanceof Error ? Promise.reject(shared) : Promise.resolve(shared),
    );
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AnalysisApi, useValue: { upload, create: vi.fn() } },
        { provide: SharedInbox, useValue: { take } },
      ],
    });
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(SharePage);
    return { fixture, upload, take, navigate };
  }

  async function open(fixture: ComponentFixture<SharePage>, query: string): Promise<HTMLElement> {
    fixture.componentRef.setInput(query, '1');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('sends the shared print with its message right away', async () => {
    const { fixture, upload, navigate } = setUp({
      title: '',
      text: 'Olha o boleto',
      url: '',
      files: [print],
    });

    await open(fixture, 'recebido');

    expect(upload).toHaveBeenCalledWith('Olha o boleto', [print]);
    expect(navigate).toHaveBeenCalledWith('/resultado/a-9', { replaceUrl: true });
  });

  it('opens the analyze page with the files when one cannot go', async () => {
    const { fixture, upload, navigate } = setUp({
      title: '',
      text: '',
      url: '',
      files: [print, video],
    });

    await open(fixture, 'recebido');

    expect(upload).not.toHaveBeenCalled();
    expect(TestBed.inject(AnalyzeDraft).take()).toEqual({ text: '', files: [print, video] });
    expect(navigate).toHaveBeenCalledWith('/analisar', { replaceUrl: true });
  });

  it('goes to the analyze page when nothing is waiting', async () => {
    const { fixture, navigate } = setUp(null);

    await open(fixture, 'recebido');

    expect(navigate).toHaveBeenCalledWith('/analisar', { replaceUrl: true });
  });

  it('explains when the files did not arrive', async () => {
    const { fixture, take } = setUp(null);

    const page = await open(fixture, 'falhou');

    expect(take).not.toHaveBeenCalled();
    expect(page.querySelector('[role=alert]')?.textContent).toContain(
      'Não deu para receber o que você compartilhou',
    );
  });

  it('explains when the inbox cannot be read', async () => {
    const { fixture } = setUp(new Error('quota'));

    const page = await open(fixture, 'recebido');

    expect(page.querySelector('[role=alert]')).not.toBeNull();
  });
});
