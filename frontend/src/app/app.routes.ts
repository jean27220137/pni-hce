import { Routes } from '@angular/router';
import { authGuard } from './core/auth/auth.guard';

export const routes: Routes = [
  { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
  {
    path: 'dashboard',
    canActivate: [authGuard()],
    loadComponent: () =>
      import('./features/dashboard/dashboard.component').then(m => m.DashboardComponent)
  },
  {
    path: 'buscar',
    canActivate: [authGuard(['MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA'])],
    loadComponent: () =>
      import('./features/buscar-paciente/buscar-paciente.component').then(m => m.BuscarPacienteComponent)
  },
  {
    path: 'establecimientos',
    canActivate: [authGuard()],
    loadComponent: () =>
      import('./features/establecimientos/establecimientos.component').then(m => m.EstablecimientosComponent)
  },
  {
    path: 'historia/:dni',
    canActivate: [authGuard(['MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA'])],
    loadComponent: () =>
      import('./features/historia-paciente/historia-paciente.component').then(m => m.HistoriaPacienteComponent)
  },
  {
    path: 'consentimiento',
    canActivate: [authGuard(['MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA'])],
    loadComponent: () =>
      import('./features/registrar-consentimiento/registrar-consentimiento.component').then(m => m.RegistrarConsentimientoComponent)
  },
  {
    path: 'auditoria',
    canActivate: [authGuard(['AUDITOR','ADMIN_PLATAFORMA'])],
    loadComponent: () =>
      import('./features/auditoria/auditoria.component').then(m => m.AuditoriaComponent)
  },
  {
    path: 'mis-accesos',
    canActivate: [authGuard(['PACIENTE'])],
    loadComponent: () =>
      import('./features/mis-accesos/mis-accesos.component').then(m => m.MisAccesosComponent)
  },
  {
    path: 'usuarios',
    canActivate: [authGuard(['ADMIN_ESTABLECIMIENTO', 'ADMIN_PLATAFORMA'])],
    loadComponent: () =>
      import('./features/usuarios/usuarios.component').then(m => m.UsuariosComponent)
  },
  {
    path: 'sin-acceso',
    loadComponent: () =>
      import('./features/sin-acceso/sin-acceso.component').then(m => m.SinAccesoComponent)
  }
];
