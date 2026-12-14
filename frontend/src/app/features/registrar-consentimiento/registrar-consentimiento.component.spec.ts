import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Confirmation, ConfirmationService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { ConsentService } from '../../core/services/consent.service';
import { RegistrarConsentimientoComponent } from './registrar-consentimiento.component';

describe('RegistrarConsentimientoComponent', () => {
  const registrar = vi.fn<ConsentService['registrar']>();
  const confirm = vi.fn<(confirmacion: Confirmation) => void>();
  let componente: RegistrarConsentimientoComponent;

  beforeEach(() => {
    registrar.mockReset();
    confirm.mockClear();
    TestBed.configureTestingModule({
      imports: [RegistrarConsentimientoComponent],
      providers: [
        { provide: ConsentService, useValue: { registrar } },
        { provide: ConfirmationService, useValue: { confirm } },
      ],
    });
    TestBed.overrideComponent(RegistrarConsentimientoComponent, { set: { template: '' } });
    componente = TestBed.createComponent(RegistrarConsentimientoComponent).componentInstance;
  });

  it('rechaza un DNI incompleto antes de llamar al servicio', () => {
    componente.dni.set('7123');
    componente.registrar();
    expect(componente.estado()).toBe('error');
    expect(registrar).not.toHaveBeenCalled();
  });

  it('recorta los campos y permite limpiar tras otorgar el consentimiento', () => {
    registrar.mockReturnValue(of({ estado: 'GRANTED', actualizadoEn: '2026-12-13T12:00:00Z' }));
    componente.dni.set(' 71234567 ');
    componente.establecimientoOrigen.set(' POSTA0001 ');
    componente.observacion.set(' Prueba ');
    componente.registrar();

    expect(confirm).not.toHaveBeenCalled();
    expect(registrar).toHaveBeenCalledWith('71234567', {
      estado: 'GRANTED', establecimientoOrigen: 'POSTA0001', observacion: 'Prueba',
    });
    expect(componente.mensajeOk()).toContain('otorgado');
    componente.limpiar();
    expect([componente.dni(), componente.observacion(), componente.estado()]).toEqual(['', '', 'idle']);
  });

  it('solo revoca al confirmar y enmascara el DNI en el diálogo', () => {
    componente.dni.set('71234567');
    componente.estadoSeleccionado.set('REVOKED');
    registrar.mockReturnValue(of({ estado: 'REVOKED', actualizadoEn: '2026-12-13T12:00:00Z' }));

    componente.registrar();

    expect(registrar).not.toHaveBeenCalled();
    const confirmacion = confirm.mock.calls[0][0];
    expect(confirmacion.message).toContain('7***567');
    confirmacion.accept?.();
    expect(registrar).toHaveBeenCalledWith('71234567', expect.objectContaining({ estado: 'REVOKED' }));
    expect(componente.mensajeOk()).toContain('revocado');
  });

  it('muestra errores devueltos por Consent', () => {
    componente.dni.set('71234567');
    registrar.mockReturnValue(throwError(() => new HttpErrorResponse({
      status: 503, error: { detail: 'Servicio no disponible' },
    })));
    componente.registrar();
    expect(componente.estado()).toBe('error');
    expect(componente.errorMsg()).toBe('Servicio no disponible');
  });
});
