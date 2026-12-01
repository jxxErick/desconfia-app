import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthStatus } from './auth.models';
import { AuthStore } from './auth.store';

async function currentStatus(auth: AuthStore): Promise<AuthStatus | null> {
  try {
    return auth.status() ?? (await auth.load());
  } catch {
    return null; // API down: the login page explains it
  }
}

/** Pages of the app: needs a signed-in member. */
export const signedInGuard: CanActivateFn = async () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  const status = await currentStatus(auth);
  if (status?.user) {
    return true;
  }
  return router.createUrlTree([status?.setupRequired ? '/configurar' : '/entrar']);
};

/** Login page: only when signed out. */
export const guestGuard: CanActivateFn = async () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  const status = await currentStatus(auth);
  if (status?.user) {
    return router.createUrlTree(['/']);
  }
  return status?.setupRequired ? router.createUrlTree(['/configurar']) : true;
};

/** First-access page: only while nobody exists. */
export const setupGuard: CanActivateFn = async () => {
  const auth = inject(AuthStore);
  const router = inject(Router);
  const status = await currentStatus(auth);
  return status?.setupRequired ? true : router.createUrlTree(['/entrar']);
};

/** Guardian-only pages. */
export const guardianGuard: CanActivateFn = () => {
  const auth = inject(AuthStore);
  return auth.isGuardian() ? true : inject(Router).createUrlTree(['/']);
};
