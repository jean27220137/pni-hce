import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { signal } from '@angular/core';
import { authGuard } from './auth.guard';
import { AuthService, Rol } from './auth.service';

function makeAuth(autenticado: boolean, roles: Rol[] = []) {
  return {
    autenticado: signal(autenticado),
    login: vi.fn(),
    tieneRol: (...r: Rol[]) => r.some(x => roles.includes(x))
  };
}

describe('authGuard', () => {
  let routerSpy: { navigate: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    routerSpy = { navigate: vi.fn() };
  });

  function run(auth: ReturnType<typeof makeAuth>, rolesPermitidos: Rol[] = []) {
    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: auth },
        { provide: Router, useValue: routerSpy }
      ]
    });
    return TestBed.runInInjectionContext(() =>
      authGuard(rolesPermitidos)({} as any, {} as any)
    );
  }

  it('redirige a login si no autenticado', () => {
    const auth = makeAuth(false);
    const result = run(auth);
    expect(result).toBe(false);
    expect(auth.login).toHaveBeenCalledOnce();
  });

  it('permite acceso sin restricción de roles', () => {
    const auth = makeAuth(true, ['MEDICO']);
    expect(run(auth, [])).toBe(true);
  });

  it('permite si tiene el rol requerido', () => {
    const auth = makeAuth(true, ['AUDITOR']);
    expect(run(auth, ['AUDITOR', 'ADMIN_PLATAFORMA'])).toBe(true);
  });

  it('rechaza si no tiene el rol requerido', () => {
    const auth = makeAuth(true, ['MEDICO']);
    const result = run(auth, ['AUDITOR']);
    expect(result).toBe(false);
    expect(routerSpy.navigate).toHaveBeenCalledWith(['/sin-acceso']);
  });
});
