import { registerLocaleData } from '@angular/common';
import localePt from '@angular/common/locales/pt';
import { LOCALE_ID, signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { AuthStore } from '../../core/auth/auth.store';
import { FamilyApi } from './family.api';
import { CreatedInvite } from './family.models';
import { MembersPage, inviteLink, inviteMessage } from './members.page';

registerLocaleData(localePt);

const INVITE: CreatedInvite = {
  id: 3,
  name: 'Mãe',
  role: 'PROTECTED',
  token: 'tok-123',
  expiresAt: '2026-12-09T15:00:00Z',
};

describe('invite link', () => {
  it('points to the invite page of this site', () => {
    expect(inviteLink('https://desconfia.example', INVITE)).toBe(
      'https://desconfia.example/convite/tok-123',
    );
  });

  it('says who invites, what the app does and that the link works once', () => {
    const message = inviteMessage('https://x/convite/tok-123', INVITE, 'Erick');

    expect(message).toContain('Oi, Mãe! Erick te convidou para o Desconfia');
    expect(message).toContain('uma vez só');
    expect(message).toContain('https://x/convite/tok-123');
  });
});

describe('MembersPage', () => {
  it('creates an invite and offers the link and WhatsApp', () => {
    const api = {
      members: vi.fn().mockReturnValue(of([])),
      pendingInvites: vi.fn().mockReturnValue(of([])),
      invite: vi.fn().mockReturnValue(of(INVITE)),
    };
    TestBed.configureTestingModule({
      providers: [
        { provide: LOCALE_ID, useValue: 'pt-BR' },
        { provide: FamilyApi, useValue: api },
        { provide: AuthStore, useValue: { user: signal({ id: 1, name: 'Erick' }) } },
      ],
    });
    const fixture = TestBed.createComponent(MembersPage);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    const name = element.querySelector<HTMLInputElement>('input[maxlength="80"]')!;
    name.value = 'Mãe';
    name.dispatchEvent(new Event('input'));
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(api.invite).toHaveBeenCalledWith('Mãe', 'PROTECTED');
    expect(element.querySelector('code')?.textContent).toMatch(/\/convite\/tok-123$/);
    const whatsApp = element.querySelector<HTMLAnchorElement>('a[href^="https://wa.me/"]');
    expect(decodeURIComponent(whatsApp!.href)).toContain('Erick te convidou');
  });

  it('asks for a name before inviting', () => {
    const api = {
      members: vi.fn().mockReturnValue(of([])),
      pendingInvites: vi.fn().mockReturnValue(of([])),
      invite: vi.fn(),
    };
    TestBed.configureTestingModule({
      providers: [
        { provide: FamilyApi, useValue: api },
        { provide: AuthStore, useValue: { user: signal({ id: 1, name: 'Erick' }) } },
      ],
    });
    const fixture = TestBed.createComponent(MembersPage);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(api.invite).not.toHaveBeenCalled();
    expect(element.textContent).toContain('Escreva o nome de quem você vai convidar.');
  });
});
