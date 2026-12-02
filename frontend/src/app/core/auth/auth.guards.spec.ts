import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';

import { guestGuard, signedInGuard } from './auth.guards';
import { AuthStatus } from './auth.models';
import { AuthStore } from './auth.store';

function storeWith(status: AuthStatus | Error): Partial<AuthStore> {
  return {
    status: (() => null) as AuthStore['status'],
    load: () => (status instanceof Error ? Promise.reject(status) : Promise.resolve(status)),
  };
}

async function run(
  guard: typeof signedInGuard,
  status: AuthStatus | Error,
): Promise<boolean | UrlTree> {
  TestBed.configureTestingModule({
    providers: [provideRouter([]), { provide: AuthStore, useValue: storeWith(status) }],
  });
  const result = await TestBed.runInInjectionContext(() =>
    guard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
  );
  return result as boolean | UrlTree;
}

function path(result: boolean | UrlTree): string {
  return result instanceof UrlTree ? TestBed.inject(Router).serializeUrl(result) : String(result);
}

const MEMBER = {
  id: 2,
  username: 'mae',
  name: 'Mãe',
  email: null,
  role: 'PROTECTED' as const,
  autoHelp: true,
  largeText: true,
  highContrast: false,
  notifyByEmail: false,
  guardianName: 'Erick',
};

describe('signedInGuard', () => {
  it('lets members in', async () => {
    expect(await run(signedInGuard, { setupRequired: false, user: MEMBER })).toBe(true);
  });

  it('sends the first visitor to the setup page', async () => {
    expect(path(await run(signedInGuard, { setupRequired: true, user: null }))).toBe('/configurar');
  });

  it('sends everyone else to the login page', async () => {
    expect(path(await run(signedInGuard, { setupRequired: false, user: null }))).toBe('/entrar');
  });

  it('falls back to the login page when the API is down', async () => {
    expect(path(await run(signedInGuard, new Error('offline')))).toBe('/entrar');
  });
});

describe('guestGuard', () => {
  it('sends signed-in members home', async () => {
    expect(path(await run(guestGuard, { setupRequired: false, user: MEMBER }))).toBe('/');
  });

  it('shows the login page to visitors', async () => {
    expect(await run(guestGuard, { setupRequired: false, user: null })).toBe(true);
  });
});
