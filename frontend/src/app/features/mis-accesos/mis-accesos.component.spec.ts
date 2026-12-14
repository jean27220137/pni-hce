import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { Acceso, AuditService } from '../../core/services/audit.service';
import { MisAccesosComponent } from './mis-accesos.component';

const acceso: Acceso = {
  id: 'demo', dniMasked: '7***567', usuario: 'dr.perez', establecimientoOrigen: 'POSTA0001',
  renipressConsultado: 'CLINI0001', operacion: 'CONSULTA_HISTORIA', exitoso: true,
  detalle: null, creadoEn: '2026-12-13T12:00:00Z',
};

describe('MisAccesosComponent', () => {
  const misAccesos = vi.fn<AuditService['misAccesos']>();
  const add = vi.fn();
  let componente: MisAccesosComponent;

  beforeEach(() => {
    misAccesos.mockReset();
    add.mockClear();
    TestBed.configureTestingModule({
      imports: [MisAccesosComponent],
      providers: [
        { provide: AuditService, useValue: { misAccesos } },
        { provide: AuthService, useValue: { perfil: signal({ dni: '71234567' }) } },
        { provide: MessageService, useValue: { add } },
      ],
    });
    componente = TestBed.createComponent(MisAccesosComponent).componentInstance;
  });

  it('carga y pagina los eventos del paciente con el DNI enmascarado', () => {
    misAccesos.mockReturnValue(of({ items: [acceso], page: 0, size: 20, totalElements: 21, totalPages: 2 }));
    componente.ngOnInit();
    expect(componente.dniMasked()).toBe('7***567');
    expect(misAccesos).toHaveBeenCalledWith(0, 20);
    expect(componente.accesos()).toEqual([acceso]);
    expect(componente.estado()).toBe('ok');
    componente.cargar({ first: 20, rows: 20 });
    expect(misAccesos).toHaveBeenLastCalledWith(1, 20);
    expect(componente.total()).toBe(21);
  });

  it('distingue ausencia de eventos de un error de red', () => {
    misAccesos.mockReturnValueOnce(of({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 }))
      .mockReturnValueOnce(throwError(() => new Error('Red')));
    componente.cargar({});
    expect(componente.estado()).toBe('vacio');
    componente.cargar({});
    expect(componente.estado()).toBe('error');
    expect(add).toHaveBeenCalledWith(expect.objectContaining({ severity: 'error' }));
  });
});
