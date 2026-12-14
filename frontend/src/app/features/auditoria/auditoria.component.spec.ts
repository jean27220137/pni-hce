import { TestBed } from '@angular/core/testing';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { Acceso, AuditService } from '../../core/services/audit.service';
import { AuditoriaComponent } from './auditoria.component';

const evento: Acceso = {
  id: 'demo', dniMasked: '7***567', usuario: 'medico.demo', establecimientoOrigen: null,
  renipressConsultado: 'POSTA0001', operacion: 'CONSULTA_HISTORIA', exitoso: true,
  detalle: 'Resultado, "validado"', creadoEn: '2026-12-13T12:00:00Z',
};

describe('AuditoriaComponent', () => {
  const listar = vi.fn<AuditService['listar']>();
  const add = vi.fn();
  let componente: AuditoriaComponent;

  beforeEach(() => {
    listar.mockReset();
    add.mockClear();
    TestBed.configureTestingModule({
      imports: [AuditoriaComponent],
      providers: [
        { provide: AuditService, useValue: { listar } },
        { provide: MessageService, useValue: { add } },
      ],
    });
    TestBed.overrideComponent(AuditoriaComponent, { set: { template: '' } });
    componente = TestBed.createComponent(AuditoriaComponent).componentInstance;
  });

  afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
  });

  it('conserva el filtro de fallos al paginar y lo elimina al limpiar', () => {
    listar.mockReturnValue(of({ items: [evento], totalElements: 21, page: 1, size: 20, totalPages: 2 }));
    componente.fExitoso = false;
    componente.fOperacion = 'CONSULTA_HISTORIA';
    componente.fDesde = new Date('2026-12-01T00:00:00Z');
    componente.fHasta = new Date('2026-12-30T00:00:00Z');

    componente.cargar({ first: 20, rows: 20 });

    expect(listar).toHaveBeenCalledWith({
      page: 1, size: 20, exitoso: false, operacion: 'CONSULTA_HISTORIA',
      desde: '2026-12-01T00:00:00.000Z', hasta: '2026-12-30T00:00:00.000Z',
    });
    expect(componente.accesos()).toEqual([evento]);
    componente.limpiarFiltros();
    expect(listar).toHaveBeenLastCalledWith(expect.objectContaining({ page: 0, exitoso: undefined }));
  });

  it('avisa cuando falla la consulta y cuando el CSV no tiene filas', () => {
    listar.mockReturnValue(throwError(() => new Error('Red')));
    componente.cargar({});
    expect(componente.loading()).toBe(false);
    expect(add).toHaveBeenLastCalledWith(expect.objectContaining({ severity: 'error' }));
    componente.exportarCsv();
    expect(add).toHaveBeenLastCalledWith(expect.objectContaining({ summary: 'Sin datos' }));
  });

  it('exporta el usuario y conserva las comillas y comas del detalle', async () => {
    const crearUrl = vi.fn<(blob: Blob) => string>().mockReturnValue('blob:informe');
    const revocarUrl = vi.fn();
    vi.stubGlobal('URL', class extends URL {
      static override createObjectURL = crearUrl;
      static override revokeObjectURL = revocarUrl;
    });
    const descargar = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
    componente.accesos.set([evento]);
    componente.exportarCsv();
    expect(descargar).toHaveBeenCalledOnce();
    expect(revocarUrl).toHaveBeenCalledWith('blob:informe');

    const contenido = await new Promise<string>((resolve, reject) => {
      const lector = new FileReader();
      lector.onload = () => resolve(String(lector.result));
      lector.onerror = reject;
      lector.readAsText(crearUrl.mock.calls[0][0]);
    });
    expect(contenido).toContain('dni_masked,usuario,operacion');
    expect(contenido).toContain('"medico.demo"');
    expect(contenido).toContain('"Resultado, ""validado"""');
  });
});
