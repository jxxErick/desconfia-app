import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';

import { AuthStore } from '../../core/auth/auth.store';
import { AnalysisApi } from './analysis.api';
import { AnalyzeDraft } from './analyze-draft';
import { AnalyzePage } from './analyze.page';

const CAMERA = 0;
const GALLERY = 1;

describe('AnalyzePage files', () => {
  let previews: string[];
  let released: string[];
  let fixture: ComponentFixture<AnalyzePage>;
  let page: HTMLElement;
  const upload = vi.fn().mockReturnValue(of({ id: 'a-1' }));
  const create = vi.fn().mockReturnValue(of({ id: 'a-2' }));
  let router: Router;

  beforeEach(() => {
    previews = [];
    released = [];
    // jsdom has no object URLs
    URL.createObjectURL = () => {
      previews.push(`blob:preview-${previews.length + 1}`);
      return previews[previews.length - 1];
    };
    URL.revokeObjectURL = (url: string) => void released.push(url);
    upload.mockClear();
    create.mockClear();

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AnalysisApi, useValue: { upload, create } },
        { provide: AuthStore, useValue: { user: signal({ name: 'Maria Silva' }) } },
      ],
    });
    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(AnalyzePage);
    page = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => {
    Reflect.deleteProperty(URL, 'createObjectURL');
    Reflect.deleteProperty(URL, 'revokeObjectURL');
  });

  function pick(files: File[], input = GALLERY): void {
    const field = page.querySelectorAll<HTMLInputElement>('input[type=file]')[input];
    Object.defineProperty(field, 'files', { value: files, configurable: true });
    field.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function type(text: string): void {
    const box = page.querySelector('textarea')!;
    box.value = text;
    box.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function button(label: string): HTMLButtonElement | undefined {
    return Array.from(page.querySelectorAll('button')).find(
      (candidate) =>
        candidate.textContent?.includes(label) || candidate.getAttribute('aria-label') === label,
    );
  }

  function print(name = 'print.png', type = 'image/png'): File {
    return new File(['bytes'], name, { type, lastModified: name.length });
  }

  it('shows the picked print and sends it with the message', () => {
    const picked = print();

    pick([picked]);
    type('Olha o que chegou');
    button('Analisar')!.click();

    expect(page.querySelector('img.thumb')?.getAttribute('src')).toBe('blob:preview-1');
    expect(page.querySelector('.attachments')?.textContent).toContain('print.png');
    expect(upload).toHaveBeenCalledWith('Olha o que chegou', [picked]);
    expect(router.navigate).toHaveBeenCalledWith(['/resultado', 'a-1']);
  });

  it('analyzes a photo from the camera without any text', () => {
    const photo = print('foto.jpg', 'image/jpeg');

    pick([photo], CAMERA);
    button('Analisar')!.click();

    expect(upload).toHaveBeenCalledWith('', [photo]);
  });

  it('keeps sending text alone as before', () => {
    type('Seu CPF foi sorteado');
    button('Analisar')!.click();

    expect(create).toHaveBeenCalledWith('Seu CPF foi sorteado');
    expect(upload).not.toHaveBeenCalled();
  });

  it('shows a PDF with an icon and no preview', () => {
    pick([print('boleto.pdf', 'application/pdf')]);

    expect(page.querySelector('img.thumb')).toBeNull();
    expect(page.querySelector('.thumb.pdf')).not.toBeNull();
    expect(previews).toEqual([]);
  });

  it('tells what is wrong and keeps the good files', () => {
    pick([print(), print('notas.txt', 'text/plain')]);

    expect(page.querySelector('[role=alert]')?.textContent).toContain('"notas.txt"');
    expect(page.querySelectorAll('.attachment')).toHaveLength(1);
  });

  it('takes a file out and lets go of its preview', () => {
    pick([print()]);

    button('Tirar print.png')!.click();
    fixture.detectChanges();

    expect(released).toEqual(['blob:preview-1']);
    expect(page.querySelector('.attachments')).toBeNull();
    expect(button('Analisar')).toBeUndefined();
  });

  it('stops taking files at three', () => {
    pick([print('1.png'), print('2.png'), print('3.png')]);

    expect(button('Escolher print ou PDF')!.disabled).toBe(true);
    expect(button('Tirar foto')!.disabled).toBe(true);
  });

  it('takes a print pasted on the computer', () => {
    const pasted = new Event('paste', { cancelable: true });
    Object.defineProperty(pasted, 'clipboardData', { value: { files: [print()] } });

    page.querySelector('textarea')!.dispatchEvent(pasted);
    fixture.detectChanges();

    expect(pasted.defaultPrevented).toBe(true);
    expect(page.querySelectorAll('.attachment')).toHaveLength(1);
  });

  it('lets go of every preview when leaving the page', () => {
    pick([print('1.png'), print('2.png')]);

    fixture.destroy();

    expect(released).toEqual(['blob:preview-1', 'blob:preview-2']);
  });
});

describe('AnalyzePage with a share that could not go', () => {
  it('opens with the message and the good files, saying what is wrong', () => {
    URL.createObjectURL = () => 'blob:preview';
    URL.revokeObjectURL = () => undefined;
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: AnalysisApi, useValue: {} },
        { provide: AuthStore, useValue: { user: signal({ name: 'Maria Silva' }) } },
      ],
    });
    TestBed.inject(AnalyzeDraft).keep({
      text: 'Olha isso',
      files: [
        new File(['png'], 'print.png', { type: 'image/png' }),
        new File(['mp4'], 'video.mp4', { type: 'video/mp4' }),
      ],
    });

    const fixture = TestBed.createComponent(AnalyzePage);
    fixture.detectChanges();
    const page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('textarea')?.value).toBe('Olha isso');
    expect(page.querySelectorAll('.attachment')).toHaveLength(1);
    expect(page.querySelector('[role=alert]')?.textContent).toContain('"video.mp4"');
    expect(TestBed.inject(AnalyzeDraft).take()).toBeNull();

    fixture.destroy();
    Reflect.deleteProperty(URL, 'createObjectURL');
    Reflect.deleteProperty(URL, 'revokeObjectURL');
  });
});
