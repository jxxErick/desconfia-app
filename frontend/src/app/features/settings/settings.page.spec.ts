import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';

import { SettingsApi } from './settings.api';
import { AiStatus } from './settings.models';
import { SettingsPage } from './settings.page';

const READY: AiStatus = {
  configured: true,
  enabled: true,
  usedToday: 3,
  dailyLimit: 50,
  model: 'claude-opus-5-5',
};

function render(status: AiStatus, setAi: (enabled: boolean) => Observable<AiStatus>) {
  const spy = vi.fn(setAi);
  TestBed.configureTestingModule({
    providers: [
      {
        provide: SettingsApi,
        useValue: {
          ai: () => of(status),
          setAi: spy,
          detectors: () => of([]),
          retention: () => of({ days: 90, options: [] }),
        },
      },
    ],
  });
  const fixture = TestBed.createComponent(SettingsPage);
  fixture.detectChanges();
  const element = fixture.nativeElement as HTMLElement;
  const toggle = element.querySelector<HTMLButtonElement>('button[role="switch"]');
  if (!toggle) {
    throw new Error('no AI switch on the page');
  }
  return { fixture, element, toggle, setAi: spy };
}

describe('SettingsPage', () => {
  it('shows the AI switch, how much of today was used and what goes to the AI', () => {
    const { element, toggle } = render(READY, (enabled) => of({ ...READY, enabled }));

    expect(toggle.getAttribute('aria-checked')).toBe('true');
    expect(toggle.disabled).toBe(false);
    expect(element.textContent).toContain('Hoje: 3 de 50 consultas');
    expect(element.textContent).toContain('Só o texto da mensagem');
    expect(element.textContent).toContain('vão escondidos');
  });

  it('turns the AI off', async () => {
    const { fixture, toggle, setAi } = render(READY, (enabled) => of({ ...READY, enabled }));

    toggle.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(setAi).toHaveBeenCalledWith(false);
    expect(toggle.getAttribute('aria-checked')).toBe('false');
  });

  it('puts the switch back when the server says no', async () => {
    const refused = new HttpErrorResponse({
      status: 403,
      error: { detail: 'Só o guardião muda os ajustes.' },
    });
    const { fixture, element, toggle } = render(READY, () => throwError(() => refused));

    toggle.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(toggle.getAttribute('aria-checked')).toBe('true');
    expect(element.querySelector('.form-error')?.textContent).toContain('Só o guardião');
  });

  it('cannot turn on an AI the server has no token for', () => {
    const { element, toggle } = render({ ...READY, configured: false, enabled: true }, () =>
      of(READY),
    );

    expect(toggle.disabled).toBe(true);
    expect(element.textContent).toContain('não está configurada');
    expect(element.textContent).not.toContain('Hoje:');
  });
});
