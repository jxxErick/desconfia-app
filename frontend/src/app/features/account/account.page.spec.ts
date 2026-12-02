import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { Member } from '../../core/auth/auth.models';
import { AuthStore } from '../../core/auth/auth.store';
import { AccountPage } from './account.page';

const MOM: Member = {
  id: 2,
  username: 'mae',
  name: 'Mãe',
  email: 'mae@example.com',
  role: 'PROTECTED',
  autoHelp: true,
  largeText: false,
  highContrast: false,
  notifyByEmail: true,
  guardianName: 'Erick',
};

describe('AccountPage', () => {
  it('saves large letters without touching the other preferences', async () => {
    const savePreferences = vi.fn().mockResolvedValue({ ...MOM, largeText: true });
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AuthStore, useValue: { user: signal(MOM), savePreferences } },
      ],
    });
    const fixture = TestBed.createComponent(AccountPage);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;

    const toggles = element.querySelectorAll<HTMLButtonElement>('button[role="switch"]');
    toggles[0].click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(savePreferences).toHaveBeenCalledWith({
      largeText: true,
      highContrast: false,
      notifyByEmail: true,
      email: 'mae@example.com',
    });
    expect(document.documentElement.classList.contains('large-text')).toBe(true);
    expect(element.textContent).toContain('Salvo.');
  });
});
