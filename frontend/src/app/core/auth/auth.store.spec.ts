import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { AuthStatus } from './auth.models';
import { AuthStore } from './auth.store';

const GUARDIAN: AuthStatus = {
  setupRequired: false,
  user: {
    id: 1,
    username: 'erick',
    name: 'Erick',
    email: null,
    role: 'GUARDIAN',
    autoHelp: true,
    largeText: false,
    highContrast: false,
    notifyByEmail: false,
    guardianName: null,
  },
};

describe('AuthStore', () => {
  let store: AuthStore;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    store = TestBed.inject(AuthStore);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads the status from the API', async () => {
    const loading = store.load();
    http.expectOne('/api/auth/status').flush({ setupRequired: true, user: null });

    await loading;

    expect(store.setupRequired()).toBe(true);
    expect(store.signedIn()).toBe(false);
  });

  it('signs in and exposes the role', async () => {
    const login = store.login({ username: 'erick', password: 'segredo-123' });
    const request = http.expectOne('/api/auth/login');
    expect(request.request.method).toBe('POST');
    request.flush(GUARDIAN);

    await login;

    expect(store.user()?.name).toBe('Erick');
    expect(store.isGuardian()).toBe(true);
  });

  it('sends a blank e-mail as null on setup', async () => {
    const setup = store.setup({
      name: 'Erick',
      username: 'erick',
      email: '  ',
      password: 'segredo-123',
      confirmation: 'segredo-123',
    });
    const request = http.expectOne('/api/auth/setup');
    expect(request.request.body.email).toBeNull();
    request.flush(GUARDIAN);

    await setup;
    expect(store.signedIn()).toBe(true);
  });

  it('forgets the user when the session ends', async () => {
    const login = store.login({ username: 'erick', password: 'segredo-123' });
    http.expectOne('/api/auth/login').flush(GUARDIAN);
    await login;

    store.signedOut();

    expect(store.signedIn()).toBe(false);
  });

  it('accepts an invite and comes back signed in as the new member', async () => {
    const accepting = store.acceptInvite('tok-1', {
      username: 'mae',
      email: ' ',
      password: 'segredo-123',
      confirmation: 'segredo-123',
    });
    const request = http.expectOne('/api/auth/invites/tok-1');
    expect(request.request.method).toBe('POST');
    expect(request.request.body.email).toBeNull();
    request.flush({
      setupRequired: false,
      user: { ...GUARDIAN.user!, id: 2, name: 'Mãe', role: 'PROTECTED', guardianName: 'Erick' },
    });

    await accepting;

    expect(store.isGuardian()).toBe(false);
    expect(store.guardianName()).toBe('Erick');
  });

  it('keeps the saved preferences on the signed-in member', async () => {
    const login = store.login({ username: 'erick', password: 'segredo-123' });
    http.expectOne('/api/auth/login').flush(GUARDIAN);
    await login;

    const saving = store.savePreferences({
      largeText: true,
      highContrast: true,
      notifyByEmail: false,
      email: null,
    });
    const request = http.expectOne('/api/me/preferences');
    expect(request.request.method).toBe('PUT');
    request.flush({ ...GUARDIAN.user!, largeText: true, highContrast: true });
    await saving;

    expect(store.user()?.highContrast).toBe(true);
  });
});
