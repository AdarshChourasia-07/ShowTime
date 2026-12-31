import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/** Pages that need a login send the user to Keycloak and bring them back to the same page. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  if (auth.authenticated()) {
    return true;
  }
  void auth.login(`${location.origin}${state.url}`);
  return false;
};

/** Partner hub: partners and admins only. Customers are sent back to the home page. */
export const staffGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.authenticated()) {
    void auth.login(`${location.origin}${state.url}`);
    return false;
  }
  return auth.isStaff() ? true : router.createUrlTree(['/']);
};
