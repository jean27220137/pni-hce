import { Component, HostBinding, computed, effect, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { ToastModule } from 'primeng/toast';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { MenuModule } from 'primeng/menu';
import { AuthService, Rol } from './core/auth/auth.service';

const STORAGE_KEY = 'pni-hce.dark-mode';

interface NavItem {
  label: string;
  icon: string;
  route: string;
  roles: Rol[] | 'cualquiera';
}

const NAV: NavItem[] = [
  { label: 'Panel',             icon: 'pi pi-th-large', route: '/dashboard',       roles: 'cualquiera' },
  { label: 'Buscar Paciente',   icon: 'pi pi-search',   route: '/buscar',          roles: ['MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA'] },
  { label: 'Establecimientos',  icon: 'pi pi-building', route: '/establecimientos', roles: 'cualquiera' },
  { label: 'Consentimiento',    icon: 'pi pi-shield',   route: '/consentimiento',  roles: ['MEDICO','ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA'] },
  { label: 'Auditoría',         icon: 'pi pi-list',     route: '/auditoria',       roles: ['AUDITOR','ADMIN_PLATAFORMA'] },
  { label: 'Mis accesos',       icon: 'pi pi-eye',      route: '/mis-accesos',     roles: ['PACIENTE'] }
];

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, ButtonModule, ToastModule, ConfirmDialogModule, MenuModule],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {
  private auth = inject(AuthService);

  darkMode = signal<boolean>(this.leerPreferencia());

  perfil = this.auth.perfil;
  autenticado = this.auth.autenticado;

  navVisible = computed(() => {
    const p = this.perfil();
    const roles = p?.roles ?? [];
    return NAV.filter(it => it.roles === 'cualquiera' || it.roles.some(r => roles.includes(r)));
  });

  nombreCorto = computed(() => {
    const p = this.perfil();
    if (!p) return '';
    return p.nombreCompleto || p.preferredUsername;
  });

  rolPrincipal = computed(() => this.perfil()?.roles?.[0] ?? '');

  @HostBinding('class.app-dark') get appDark() { return this.darkMode(); }

  constructor() {
    effect(() => {
      const on = this.darkMode();
      document.documentElement.classList.toggle('app-dark', on);
      localStorage.setItem(STORAGE_KEY, on ? '1' : '0');
    });
  }

  toggleDark(): void {
    this.darkMode.set(!this.darkMode());
  }

  login(): void { this.auth.login(); }
  logout(): void { this.auth.logout(); }

  private leerPreferencia(): boolean {
    const guardado = localStorage.getItem(STORAGE_KEY);
    if (guardado !== null) return guardado === '1';
    return window.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false;
  }
}
