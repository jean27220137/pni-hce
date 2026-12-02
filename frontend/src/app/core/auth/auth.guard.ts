import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService, Rol } from './auth.service';

/** Guarda que exige sesión y, opcionalmente, un conjunto de roles. */
export const authGuard = (rolesPermitidos: Rol[] = []): CanActivateFn => {
  return () => {
    const auth = inject(AuthService);
    const router = inject(Router);

    if (!auth.autenticado()) {
      auth.login();
      return false;
    }
    if (rolesPermitidos.length > 0 && !auth.tieneRol(...rolesPermitidos)) {
      router.navigate(['/sin-acceso']);
      return false;
    }
    return true;
  };
};
