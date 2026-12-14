import { Injectable, computed, inject, signal } from '@angular/core';
import { OAuthService } from 'angular-oauth2-oidc';
import { authConfig } from './auth.config';

export type Rol = 'MEDICO' | 'ADMIN_ESTABLECIMIENTO' | 'AUDITOR' | 'ADMIN_PLATAFORMA' | 'PACIENTE';

export interface Perfil {
  preferredUsername: string;
  nombreCompleto: string;
  email: string;
  roles: Rol[];
  dni?: string;
  cmp?: string;
  establecimiento?: string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private oauth = inject(OAuthService);

  perfil = signal<Perfil | null>(null);
  autenticado = computed(() => this.perfil() !== null);

  constructor() {
    this.oauth.configure(authConfig);
    this.oauth.setupAutomaticSilentRefresh();
  }

  async init(): Promise<void> {
    try {
      await this.oauth.loadDiscoveryDocumentAndTryLogin();
      this.perfil.set(this.oauth.hasValidAccessToken() ? this.extraerPerfil() : null);
    } catch (e) {
      this.perfil.set(null);
      console.warn('[auth] no se pudo inicializar OIDC', e);
    }
  }

  login(): void {
    this.oauth.initCodeFlow();
  }

  logout(): void {
    this.oauth.logOut();
    this.perfil.set(null);
  }

  token(): string | null {
    return this.oauth.getAccessToken();
  }

  tieneRol(...roles: Rol[]): boolean {
    const p = this.perfil();
    if (!p) return false;
    return roles.some(r => p.roles.includes(r));
  }

  private extraerPerfil(): Perfil | null {
    const claims = this.oauth.getIdentityClaims() as Record<string, unknown> | null;
    if (!claims || typeof claims['preferred_username'] !== 'string' || !claims['preferred_username']) {
      return null;
    }
    const realmAccess = claims['realm_access'] as { roles?: string[] } | undefined;
    const roles = (realmAccess?.roles ?? [])
      .filter((r: string) => ['MEDICO','ADMIN_ESTABLECIMIENTO','AUDITOR','ADMIN_PLATAFORMA','PACIENTE'].includes(r)) as Rol[];

    const dniClaim = claims['dni'];
    const cmpClaim = claims['cmp'];
    const estabClaim = claims['establecimiento'];

    return {
      preferredUsername: claims['preferred_username'],
      nombreCompleto: `${claims['given_name'] ?? ''} ${claims['family_name'] ?? ''}`.trim(),
      email: claims['email'] as string,
      roles,
      dni: Array.isArray(dniClaim) ? dniClaim[0] : (dniClaim as string | undefined),
      cmp: Array.isArray(cmpClaim) ? cmpClaim[0] : (cmpClaim as string | undefined),
      establecimiento: Array.isArray(estabClaim) ? estabClaim[0] : (estabClaim as string | undefined)
    };
  }
}
