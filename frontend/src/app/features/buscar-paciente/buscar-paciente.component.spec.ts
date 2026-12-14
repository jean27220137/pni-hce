import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { MpiService, VinculoPacienteResponse } from '../../core/services/mpi.service';
import { BuscarPacienteComponent } from './buscar-paciente.component';

describe('BuscarPacienteComponent', () => {
  const buscarPaciente = vi.fn<MpiService['buscarPaciente']>();
  const add = vi.fn();
  let componente: BuscarPacienteComponent;

  beforeEach(() => {
    buscarPaciente.mockReset();
    add.mockClear();
    TestBed.configureTestingModule({
      imports: [BuscarPacienteComponent],
      providers: [
        { provide: MpiService, useValue: { buscarPaciente } },
        { provide: MessageService, useValue: { add } },
      ],
    });
    componente = TestBed.createComponent(BuscarPacienteComponent).componentInstance;
  });

  it('rechaza un DNI incompleto después de sanear la entrada', () => {
    componente.onDniInput(' 71a23 ');
    expect(componente.dni()).toBe('7123');
    expect(componente.mostrarAvisoDni()).toBe(true);
    componente.buscar();
    expect(buscarPaciente).not.toHaveBeenCalled();
    expect(componente.estado()).toBe('error');
  });

  it('distingue un resultado en caché de una búsqueda sin vínculos', () => {
    const vacio: VinculoPacienteResponse = { dni: '71234567', establecimientos: [], fuente: 'db' };
    const conVinculo: VinculoPacienteResponse = {
      ...vacio, fuente: 'cache', establecimientos: [{
        codigoRenipress: 'POSTA0001', nombre: 'Posta', tipo: 'POSTA', sector: 'MINSA',
        idLocal: 'P001', ultimaAtencion: '2026-12-01', fhirBaseUrl: 'http://localhost',
      }],
    };
    buscarPaciente.mockReturnValueOnce(of(conVinculo)).mockReturnValueOnce(of(vacio));
    componente.onDniInput('712345679');
    componente.buscar();
    expect(buscarPaciente).toHaveBeenCalledWith('71234567');
    expect(componente.resultado()).toBe(conVinculo);
    expect(add).toHaveBeenCalledWith(expect.objectContaining({ severity: 'success' }));

    componente.buscar();
    expect(add).toHaveBeenLastCalledWith(expect.objectContaining({ summary: 'Sin historial' }));
    componente.limpiar();
    expect(componente.estado()).toBe('idle');
    expect(componente.resultado()).toBeNull();
  });

  it('informa el detalle de un fallo devuelto por MPI', () => {
    buscarPaciente.mockReturnValue(throwError(() => new HttpErrorResponse({
      status: 503, error: { detail: 'MPI no disponible' },
    })));
    componente.onDniInput('71234567');
    componente.buscar();
    expect(componente.estado()).toBe('error');
    expect(componente.errorMsg()).toBe('MPI no disponible');
  });
});
