import { TestBed } from '@angular/core/testing';
import { OAuthService } from 'angular-oauth2-oidc';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  const oauth = {
    configure: vi.fn(),
    setupAutomaticSilentRefresh: vi.fn(),
    loadDiscoveryDocumentAndTryLogin: vi.fn<() => Promise<boolean>>(),
    hasValidAccessToken: vi.fn<() => boolean>(),
    getIdentityClaims: vi.fn<() => Record<string, unknown> | null>(),
    getAccessToken: vi.fn(),
    initCodeFlow: vi.fn(),
    logOut: vi.fn(),
  };
  let servicio: AuthService;

  beforeEach(() => {
    vi.clearAllMocks();
    oauth.loadDiscoveryDocumentAndTryLogin.mockResolvedValue(true);
    oauth.hasValidAccessToken.mockReturnValue(true);
    oauth.getIdentityClaims.mockReturnValue({
      preferred_username: 'medico.demo', given_name: 'Ana', family_name: 'Díaz',
      email: 'medico@example.org', realm_access: { roles: ['SERVICIO', 'MEDICO'] },
      dni: ['40000001'], cmp: '12345', establecimiento: ['POSTA0001'],
    });
    TestBed.configureTestingModule({ providers: [{ provide: OAuthService, useValue: oauth }] });
    servicio = TestBed.inject(AuthService);
  });

  it('restaura el perfil, filtra los roles permitidos y normaliza los claims', async () => {
    await servicio.init();
    expect(oauth.configure).toHaveBeenCalledOnce();
    expect(oauth.setupAutomaticSilentRefresh).toHaveBeenCalledOnce();
    expect(servicio.perfil()).toMatchObject({
      nombreCompleto: 'Ana Díaz', dni: '40000001', cmp: '12345', establecimiento: 'POSTA0001', roles: ['MEDICO'],
    });
    expect(servicio.tieneRol('MEDICO', 'AUDITOR')).toBe(true);
    expect(servicio.tieneRol('AUDITOR')).toBe(false);
  });

  it('mantiene la sesión cerrada si falta un token válido o la identidad', async () => {
    oauth.hasValidAccessToken.mockReturnValueOnce(false);
    await servicio.init();
    expect(servicio.autenticado()).toBe(false);
    expect(oauth.getIdentityClaims).not.toHaveBeenCalled();

    oauth.getIdentityClaims.mockReturnValueOnce(null);
    await servicio.init();
    expect(servicio.tieneRol('MEDICO')).toBe(false);
  });

  it('delega login y logout en el proveedor OIDC', async () => {
    servicio.login();
    await servicio.init();
    oauth.getAccessToken.mockReturnValue('token-de-prueba');
    expect(servicio.token()).toBe('token-de-prueba');
    servicio.logout();
    expect(oauth.initCodeFlow).toHaveBeenCalledOnce();
    expect(oauth.logOut).toHaveBeenCalledOnce();
    expect(servicio.autenticado()).toBe(false);
  });
});
