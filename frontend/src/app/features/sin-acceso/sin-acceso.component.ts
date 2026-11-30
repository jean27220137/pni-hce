import { Component, inject } from '@angular/core';
import { ButtonModule } from 'primeng/button';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';

@Component({
  selector: 'app-sin-acceso',
  imports: [ButtonModule],
  template: `
    <div class="page-header">
      <h1>Sin permisos suficientes</h1>
      <p>Tu rol actual no autoriza el acceso a esa sección.</p>
    </div>
    <div style="display:flex; gap:.5rem; margin-top:1rem;">
      <p-button label="Ir al Panel" icon="pi pi-th-large" (onClick)="irAlDashboard()" />
      <p-button label="Cerrar sesión" icon="pi pi-sign-out" severity="secondary" [outlined]="true" (onClick)="salir()" />
    </div>
    @if (perfil(); as p) {
      <p style="margin-top:1rem; color: var(--p-text-muted-color);">
        Usuario: <strong>{{ p.preferredUsername }}</strong> — Roles: {{ p.roles.join(', ') }}
      </p>
    }
  `
})
export class SinAccesoComponent {
  private router = inject(Router);
  private auth   = inject(AuthService);

  perfil = this.auth.perfil;

  irAlDashboard(): void { this.router.navigate(['/dashboard']); }
  salir(): void { this.auth.logout(); }
}
