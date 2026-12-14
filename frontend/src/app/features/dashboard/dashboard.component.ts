import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { CardModule } from 'primeng/card';
import { TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { SkeletonModule } from 'primeng/skeleton';
import { ButtonModule } from 'primeng/button';
import { MessageModule } from 'primeng/message';

import { AuthService } from '../../core/auth/auth.service';
import { MpiService, MpiStats } from '../../core/services/mpi.service';
import { AuditService, AuditStats, Acceso, EstadisticasPorUsuario } from '../../core/services/audit.service';

const RECIENTES_KEY = 'pni-hce.recientes';

function maskDni(dni: string): string {
  if (!/^\d{8}$/.test(dni)) return dni;
  return `${dni[0]}***${dni.slice(5)}`;
}

interface Kpi {
  label: string;
  valor: string | number;
  icono: string;
  color: string;
  detalle?: string;
}

@Component({
  selector: 'app-dashboard',
  imports: [DatePipe, RouterLink, CardModule, TableModule, TagModule, SkeletonModule, ButtonModule, MessageModule],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.scss'
})
export class DashboardComponent implements OnInit {
  private mpi = inject(MpiService);
  private audit = inject(AuditService);
  private auth = inject(AuthService);

  puedeVerAuditoria = computed(() => this.auth.tieneRol('AUDITOR', 'ADMIN_PLATAFORMA'));
  puedeVerPorUsuario = computed(() => this.auth.tieneRol('AUDITOR', 'ADMIN_PLATAFORMA', 'ADMIN_ESTABLECIMIENTO'));
  esMedico = computed(() => this.auth.tieneRol('MEDICO'));
  esAdmin = computed(() => this.auth.tieneRol('ADMIN_ESTABLECIMIENTO', 'ADMIN_PLATAFORMA'));

  loading = signal(true);
  error = signal('');
  kpis = signal<Kpi[]>([]);
  ultimosAccesos = signal<Acceso[]>([]);
  auditStats = signal<AuditStats | null>(null);
  statsPorUsuario = signal<EstadisticasPorUsuario[]>([]);
  pacientesRecientes = signal<string[]>([]);

  maskDni = maskDni;

  ngOnInit(): void {
    // Cargar últimos pacientes del localStorage (UI-RF-12 MEDICO)
    try {
      const guardados: string[] = JSON.parse(localStorage.getItem(RECIENTES_KEY) ?? '[]');
      this.pacientesRecientes.set(guardados);
    } catch { /* storage no disponible */ }

    Promise.all([
      this.mpi.stats().toPromise().catch(() => null),
      this.audit.estadisticas().toPromise().catch(() => null),
      this.puedeVerAuditoria()
        ? this.audit.listar({ page: 0, size: 8 }).toPromise().catch(() => null)
        : Promise.resolve(null),
      this.puedeVerPorUsuario()
        ? this.audit.estadisticasPorUsuario().toPromise().catch(() => null)
        : Promise.resolve(null)
    ]).then(([mpiStats, aud, accesosPage, porUsuario]) => {
      if (!mpiStats && !aud) {
        this.error.set('No se pudo cargar la información del panel. Verifique que los servicios estén activos.');
      }
      this.kpis.set(this.armarKpis(mpiStats, aud));
      this.auditStats.set(aud ?? null);
      this.ultimosAccesos.set(accesosPage?.items ?? []);
      this.statsPorUsuario.set(porUsuario ?? []);
      this.loading.set(false);
    });
  }

  private armarKpis(mpi: MpiStats | null | undefined, aud: AuditStats | null | undefined): Kpi[] {
    return [
      {
        label: 'Establecimientos activos',
        valor: mpi?.establecimientosActivos ?? '—',
        icono: 'pi pi-building',
        color: 'kpi-blue',
        detalle: 'Red federada de Ayacucho'
      },
      {
        label: 'Pacientes indexados',
        valor: mpi?.pacientesIndexados ?? '—',
        icono: 'pi pi-users',
        color: 'kpi-green',
        detalle: `${mpi?.atencionesUltimos7Dias ?? 0} atenciones últimos 7 días`
      },
      {
        label: 'Consultas hoy',
        valor: aud?.accesosHoy ?? '—',
        icono: 'pi pi-chart-line',
        color: 'kpi-purple',
        detalle: `${aud?.totalAccesos ?? 0} totales acumulados`
      },
      {
        label: 'Tasa de éxito',
        valor: aud ? `${aud.tasaExito}%` : '—',
        icono: 'pi pi-check-circle',
        color: 'kpi-amber',
        detalle: `${aud?.accesosFallidos ?? 0} accesos fallidos`
      }
    ];
  }

  severidad(exitoso: boolean): 'success' | 'danger' {
    return exitoso ? 'success' : 'danger';
  }
}
