import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { AuditService } from '../../core/services/audit.service';
import { MpiService } from '../../core/services/mpi.service';
import { DashboardComponent } from './dashboard.component';

describe('DashboardComponent', () => {
  const stats = vi.fn<MpiService['stats']>();
  const estadisticas = vi.fn<AuditService['estadisticas']>();
  const listar = vi.fn<AuditService['listar']>();
  const estadisticasPorUsuario = vi.fn<AuditService['estadisticasPorUsuario']>();
  const tieneRol = vi.fn<AuthService['tieneRol']>();

  beforeEach(() => {
    stats.mockReset();
    estadisticas.mockReset();
    listar.mockReset();
    estadisticasPorUsuario.mockReset();
    tieneRol.mockReset();
    TestBed.configureTestingModule({
      imports: [DashboardComponent],
      providers: [
        provideRouter([]),
        { provide: MpiService, useValue: { stats } },
        { provide: AuditService, useValue: { estadisticas, listar, estadisticasPorUsuario } },
        { provide: AuthService, useValue: { tieneRol } },
      ],
    });
  });

  it('muestra las estadísticas sin solicitar eventos a quien no tiene permiso', async () => {
    tieneRol.mockReturnValue(false);
    stats.mockReturnValue(of({ pacientesIndexados: 4, establecimientosActivos: 2, atencionesUltimos7Dias: 3 }));
    estadisticas.mockReturnValue(of({
      accesosHoy: 8, totalAccesos: 10, accesosExitosos: 9, accesosFallidos: 1, tasaExito: 90,
    }));
    const fixture = TestBed.createComponent(DashboardComponent);
    const componente = fixture.componentInstance;
    fixture.detectChanges();
    await vi.waitFor(() => expect(componente.loading()).toBe(false));
    expect(listar).not.toHaveBeenCalled();
    expect(componente.kpis().map(k => k.valor)).toEqual([2, 4, 8, '90%']);
  });

  it('permite cargar eventos de auditoría y avisa si faltan las métricas', async () => {
    tieneRol.mockReturnValue(true);
    stats.mockReturnValue(throwError(() => new Error('MPI no disponible')));
    estadisticas.mockReturnValue(throwError(() => new Error('Audit no disponible')));
    listar.mockReturnValue(of({ items: [], page: 0, size: 8, totalElements: 0, totalPages: 0 }));
    estadisticasPorUsuario.mockReturnValue(of([]));
    const fixture = TestBed.createComponent(DashboardComponent);
    const componente = fixture.componentInstance;
    fixture.detectChanges();
    await vi.waitFor(() => expect(componente.loading()).toBe(false));
    expect(listar).toHaveBeenCalledWith({ page: 0, size: 8 });
    expect(componente.error()).toContain('No se pudo cargar');
  });
});
