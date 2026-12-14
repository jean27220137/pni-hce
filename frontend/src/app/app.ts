import { Component, HostBinding, computed, effect, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { filter } from 'rxjs/operators';
import { ButtonModule } from 'primeng/button';
import { ToastModule } from 'primeng/toast';
import { AuthService, Rol } from './core/auth/auth.service';

const STORAGE_KEY = 'pni-hce.dark-mode';
const RECIENTES_KEY = 'pni-hce.recientes';
const MAX_RECIENTES = 5;

function maskDni(dni: string): string {
  if (!/^\d{8}$/.test(dni)) return dni;
  return `${dni[0]}***${dni.slice(5)}`;
}

function leerRecientes(): string[] {
  try { return JSON.parse(localStorage.getItem(RECIENTES_KEY) ?? '[]'); } catch { return []; }
}

function guardarRecienteStorage(dni: string): void {
  try {
    const list = leerRecientes().filter(d => d !== dni);
    list.unshift(dni);
    localStorage.setItem(RECIENTES_KEY, JSON.stringify(list.slice(0, MAX_RECIENTES)));
  } catch { /* storage not available */ }
}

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
  { label: 'Usuarios',          icon: 'pi pi-users',    route: '/usuarios',        roles: ['ADMIN_ESTABLECIMIENTO','ADMIN_PLATAFORMA'] },
  { label: 'Mis accesos',       icon: 'pi pi-eye',      route: '/mis-accesos',     roles: ['PACIENTE'] }
];

const ROUTE_LABELS: Record<string, string> = {
  dashboard: 'Panel', buscar: 'Buscar paciente', historia: 'Historia clínica',
  consentimiento: 'Consentimiento', auditoria: 'Auditoría',
  establecimientos: 'Establecimientos', usuarios: 'Usuarios',
  'mis-accesos': 'Mis accesos', 'sin-acceso': 'Sin acceso'
};

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, ButtonModule, ToastModule, FormsModule],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {
  private auth = inject(AuthService);
  private router = inject(Router);

  darkMode = signal<boolean>(this.leerPreferencia());
  sidebarCollapsed = signal<boolean>(false);
  mobileSidebarOpen = signal<boolean>(false);
  currentUrl = signal('');

  // Buscador global de DNI (UI-RF-10)
  dniInput = '';
  searchFocus = signal(false);
  recientes = signal<string[]>(leerRecientes());

  tieneSearchBar = computed(() => {
    const roles = this.perfil()?.roles ?? [];
    return roles.some(r => (['MEDICO', 'ADMIN_ESTABLECIMIENTO', 'ADMIN_PLATAFORMA'] as Rol[]).includes(r));
  });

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
    return (p.nombreCompleto || p.preferredUsername).split(' ')[0];
  });

  rolPrincipal = computed(() => this.perfil()?.roles?.[0] ?? '');
  establecimiento = computed(() => this.perfil()?.establecimiento ?? '');

  breadcrumbs = computed(() => {
    const url = this.currentUrl();
    const parts = url.split('/').filter(Boolean);
    if (!parts.length) return [];
    return parts.map((p, i) => ({
      label: ROUTE_LABELS[p] ?? p,
      route: '/' + parts.slice(0, i + 1).join('/')
    }));
  });

  @HostBinding('class.app-dark') get appDark() { return this.darkMode(); }

  constructor() {
    effect(() => {
      const on = this.darkMode();
      document.documentElement.classList.toggle('app-dark', on);
      localStorage.setItem(STORAGE_KEY, on ? '1' : '0');
    });
    this.router.events.pipe(filter(e => e instanceof NavigationEnd)).subscribe(e => {
      this.currentUrl.set((e as NavigationEnd).urlAfterRedirects.split('?')[0]);
      this.mobileSidebarOpen.set(false);
    });
  }

  toggleSidebar(): void { this.sidebarCollapsed.set(!this.sidebarCollapsed()); }
  toggleMobileSidebar(): void { this.mobileSidebarOpen.set(!this.mobileSidebarOpen()); }
  toggleDark(): void { this.darkMode.set(!this.darkMode()); }

  login(): void { this.auth.login(); }
  logout(): void { this.auth.logout(); }

  buscarDni(dni: string): void {
    const limpio = dni.trim();
    if (!/^\d{8}$/.test(limpio)) return;
    guardarRecienteStorage(limpio);
    this.recientes.set(leerRecientes());
    this.dniInput = '';
    this.searchFocus.set(false);
    this.router.navigate(['/historia', limpio]);
  }

  navegarReciente(dni: string): void {
    guardarRecienteStorage(dni);
    this.recientes.set(leerRecientes());
    this.searchFocus.set(false);
    this.router.navigate(['/historia', dni]);
  }

  maskDni(dni: string): string { return maskDni(dni); }

  private leerPreferencia(): boolean {
    const guardado = localStorage.getItem(STORAGE_KEY);
    if (guardado !== null) return guardado === '1';
    return window.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false;
  }
}
