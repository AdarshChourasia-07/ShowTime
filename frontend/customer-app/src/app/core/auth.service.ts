import { Injectable, computed, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { environment } from '../../environments/environment';

/**
 * Login with Keycloak (OpenID Connect, Authorization Code + PKCE).
 * The browser never sees a password: Keycloak's login page handles it and gives us tokens.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak(environment.keycloak);

  readonly authenticated = signal(false);
  readonly username = signal<string | null>(null);
  readonly roles = signal<string[]>([]);
  readonly isStaff = computed(() => this.roles().some((r) => r === 'PARTNER' || r === 'ADMIN'));
  readonly isAdmin = computed(() => this.roles().includes('ADMIN'));

  /** Runs once at startup; silently restores an existing login without leaving the page. */
  async init(): Promise<void> {
    try {
      const ok = await this.keycloak.init({
        onLoad: 'check-sso',
        silentCheckSsoRedirectUri: `${location.origin}/silent-check-sso.html`,
        pkceMethod: 'S256',
        checkLoginIframe: false,
      });
      this.update(ok);
      this.keycloak.onAuthLogout = () => this.update(false);
      this.keycloak.onTokenExpired = () => void this.keycloak.updateToken(30).catch(() => this.update(false));
    } catch {
      // Keycloak not reachable: the app still works for browsing, login just won't be available.
      this.update(false);
    }
  }

  login(returnTo: string = location.href): Promise<void> {
    return this.keycloak.login({ redirectUri: returnTo });
  }

  register(): Promise<void> {
    return this.keycloak.register({ redirectUri: location.href });
  }

  logout(): Promise<void> {
    return this.keycloak.logout({ redirectUri: location.origin });
  }

  /** A fresh access token (refreshed if it expires within 30 s), or undefined when logged out. */
  async token(): Promise<string | undefined> {
    if (!this.authenticated()) {
      return undefined;
    }
    try {
      await this.keycloak.updateToken(30);
      return this.keycloak.token;
    } catch {
      this.update(false);
      return undefined;
    }
  }

  private update(authenticated: boolean): void {
    this.authenticated.set(authenticated);
    const parsed = authenticated ? this.keycloak.tokenParsed : undefined;
    this.username.set((parsed?.['given_name'] as string) ?? (parsed?.['preferred_username'] as string) ?? null);
    this.roles.set(((parsed?.['realm_access'] as { roles?: string[] })?.roles ?? []).slice());
  }
}
