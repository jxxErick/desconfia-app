import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';

import { AuthStore } from '../../core/auth/auth.store';
import { InvitePage } from './invite.page';

describe('InvitePage', () => {
  const previewInvite = vi.fn();
  const acceptInvite = vi.fn();

  beforeEach(() => {
    previewInvite.mockReset();
    acceptInvite.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthStore,
          useValue: {
            user: signal(null),
            load: () => Promise.resolve({ setupRequired: false, user: null }),
            previewInvite,
            acceptInvite,
          },
        },
      ],
    });
  });

  async function render() {
    const fixture = TestBed.createComponent(InvitePage);
    fixture.componentRef.setInput('token', 'tok-123');
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, element: fixture.nativeElement as HTMLElement };
  }

  function type(element: HTMLElement, selector: string, value: string): void {
    const input = element.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  it('says who invited and creates the login', async () => {
    previewInvite.mockResolvedValue({ name: 'Mãe', role: 'PROTECTED', invitedBy: 'Erick' });
    acceptInvite.mockResolvedValue(undefined);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const { fixture, element } = await render();

    expect(element.textContent?.replace(/\s+/g, ' ')).toContain(
      'Olá, Mãe! Erick convidou você para o Desconfia',
    );

    type(element, 'input[autocomplete="username"]', 'mae');
    type(element, 'input[type="password"]', 'segredo-123');
    type(element, 'input[autocomplete="new-password"]:last-of-type', 'segredo-123');
    const passwords = element.querySelectorAll<HTMLInputElement>('input[type="password"]');
    passwords[1].value = 'segredo-123';
    passwords[1].dispatchEvent(new Event('input'));
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(previewInvite).toHaveBeenCalledWith('tok-123');
    expect(acceptInvite).toHaveBeenCalledWith('tok-123', {
      username: 'mae',
      email: '',
      password: 'segredo-123',
      confirmation: 'segredo-123',
    });
    expect(navigate).toHaveBeenCalledWith('/');
  });

  it('explains when the link no longer works', async () => {
    previewInvite.mockRejectedValue(
      new HttpErrorResponse({
        status: 404,
        error: { detail: 'Este convite não vale mais. Peça um novo para quem convidou você.' },
      }),
    );
    const { fixture, element } = await render();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(
      'Este convite não vale mais',
    );
    expect(element.querySelector('form')).toBeNull();
  });
});
