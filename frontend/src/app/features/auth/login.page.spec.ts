import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { AuthStore } from '../../core/auth/auth.store';
import { LoginPage } from './login.page';

describe('LoginPage', () => {
  const login = vi.fn();

  beforeEach(() => {
    login.mockReset();
    TestBed.configureTestingModule({
      imports: [LoginPage],
      providers: [provideRouter([]), { provide: AuthStore, useValue: { login } }],
    });
  });

  async function render() {
    const fixture = TestBed.createComponent(LoginPage);
    await fixture.whenStable();
    return fixture;
  }

  function type(element: HTMLElement, selector: string, value: string): void {
    const input = element.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  it('asks for the missing fields instead of calling the API', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;

    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(login).not.toHaveBeenCalled();
    expect(element.textContent).toContain('Informe o usuário');
    expect(element.textContent).toContain('Informe a senha');
  });

  it('signs in and goes home', async () => {
    login.mockResolvedValue(undefined);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;

    type(element, 'input[autocomplete="username"]', 'mae');
    type(element, 'input[autocomplete="current-password"]', 'segredo-123');
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(login).toHaveBeenCalledWith({ username: 'mae', password: 'segredo-123' });
    expect(navigate).toHaveBeenCalledWith('/');
  });

  it('shows the message from the API when the password is wrong', async () => {
    login.mockRejectedValue(
      new HttpErrorResponse({ status: 401, error: { detail: 'Usuário ou senha inválidos.' } }),
    );
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;

    type(element, 'input[autocomplete="username"]', 'mae');
    type(element, 'input[autocomplete="current-password"]', 'errada');
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Usuário ou senha inválidos.',
    );
  });
});
