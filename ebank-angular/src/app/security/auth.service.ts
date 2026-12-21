import { Injectable, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { environment } from '../../environments/environment';

export type Role = 'CLIENT' | 'CONSEILLER';

// Connexion OpenID Connect avec Keycloak (Authorization Code + PKCE)
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak(environment.keycloak);
  readonly unavailable = signal(false);

  async init(): Promise<void> {
    try {
      await this.keycloak.init({
        onLoad: 'check-sso',
        pkceMethod: 'S256',
        silentCheckSsoRedirectUri: location.origin + '/silent-check-sso.html',
        checkLoginIframe: false,
      });
    } catch (e) {
      console.error('Keycloak est inaccessible', e);
      this.unavailable.set(true);
    }
  }

  get authenticated(): boolean {
    return !!this.keycloak.authenticated;
  }

  get fullName(): string {
    return this.keycloak.tokenParsed?.['name'] ?? '';
  }

  hasRole(role: Role): boolean {
    return this.authenticated && this.keycloak.hasRealmRole(role);
  }

  login(path = '/'): void {
    this.keycloak.login({ redirectUri: location.origin + path });
  }

  logout(): void {
    this.keycloak.logout({ redirectUri: location.origin });
  }

  // Jeton d'accès, renouvelé s'il expire dans moins de 30 secondes
  async token(): Promise<string | undefined> {
    if (!this.authenticated) {
      return undefined;
    }
    try {
      await this.keycloak.updateToken(30);
    } catch {
      this.login(location.pathname);
    }
    return this.keycloak.token;
  }
}
