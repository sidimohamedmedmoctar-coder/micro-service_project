import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService, Role } from './auth.service';

export function roleGuard(role: Role): CanActivateFn {
  return (_route, state) => {
    const auth = inject(AuthService);
    if (auth.hasRole(role)) {
      return true;
    }
    if (!auth.authenticated && !auth.unavailable()) {
      auth.login(state.url);
      return false;
    }
    return inject(Router).parseUrl('/');
  };
}
