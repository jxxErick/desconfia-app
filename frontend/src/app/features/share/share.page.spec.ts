import { Location } from '@angular/common';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { AnalysisApi } from '../analyze/analysis.api';
import { SharePage, sharedContent } from './share.page';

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
