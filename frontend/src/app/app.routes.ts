import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', redirectTo: 'dashboard', pathMatch: 'full' },
  {
    path: 'dashboard',
    loadComponent: () =>
      import('./features/dashboard/dashboard.component').then(m => m.DashboardComponent)
  },
  {
    path: 'buscar',
    loadComponent: () =>
      import('./features/buscar-paciente/buscar-paciente.component').then(m => m.BuscarPacienteComponent)
  },
  {
    path: 'establecimientos',
    loadComponent: () =>
      import('./features/establecimientos/establecimientos.component').then(m => m.EstablecimientosComponent)
  },
  {
    path: 'historia/:dni',
    loadComponent: () =>
      import('./features/historia-paciente/historia-paciente.component').then(m => m.HistoriaPacienteComponent)
  },
  {
    path: 'consentimiento',
    loadComponent: () =>
      import('./features/registrar-consentimiento/registrar-consentimiento.component').then(m => m.RegistrarConsentimientoComponent)
  },
  {
    path: 'auditoria',
    loadComponent: () =>
      import('./features/auditoria/auditoria.component').then(m => m.AuditoriaComponent)
  }
];
