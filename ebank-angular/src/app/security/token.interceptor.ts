import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from, switchMap } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthService } from './auth.service';

// Ajoute le jeton Keycloak aux appels vers la gateway, et à eux seulement
export const tokenInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith(environment.gatewayUrl)) {
    return next(request);
  }
  return from(inject(AuthService).token()).pipe(
    switchMap((token) =>
      next(token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request),
    ),
  );
};
