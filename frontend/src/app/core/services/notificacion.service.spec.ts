import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { MessageService } from 'primeng/api';
import { NotificacionService } from './notificacion.service';

describe('NotificacionService', () => {
  const add = vi.fn();

  beforeEach(() => {
    add.mockClear();
    TestBed.configureTestingModule({
      providers: [
        NotificacionService,
        { provide: MessageService, useValue: { add } }
      ]
    });
  });

  it('exito llama add con severity success', () => {
    const svc = TestBed.inject(NotificacionService);
    svc.exito('Guardado correctamente');
    expect(add).toHaveBeenCalledWith(expect.objectContaining({ severity: 'success', detail: 'Guardado correctamente' }));
  });

  it('error llama add con severity error', () => {
    const svc = TestBed.inject(NotificacionService);
    svc.error('Algo salió mal');
    expect(add).toHaveBeenCalledWith(expect.objectContaining({ severity: 'error', detail: 'Algo salió mal' }));
  });

  it('advertencia llama add con severity warn', () => {
    const svc = TestBed.inject(NotificacionService);
    svc.advertencia('Revise los datos');
    expect(add).toHaveBeenCalledWith(expect.objectContaining({ severity: 'warn' }));
  });

  it('desdeError mapea códigos HTTP conocidos al español', () => {
    const svc = TestBed.inject(NotificacionService);
    svc.desdeError(new HttpErrorResponse({ status: 403 }));
    expect(add).toHaveBeenCalledWith(expect.objectContaining({
      severity: 'error',
      detail: 'No tiene permisos para realizar esta acción.'
    }));
  });

  it('desdeError usa el detail del ProblemDetail si no hay mapeo de código', () => {
    const svc = TestBed.inject(NotificacionService);
    svc.desdeError(new HttpErrorResponse({ status: 418, error: { detail: 'Soy una tetera' } }));
    expect(add).toHaveBeenCalledWith(expect.objectContaining({ detail: 'Soy una tetera' }));
  });

  it('desdeError usa el fallback si no hay mapeo ni ProblemDetail', () => {
    const svc = TestBed.inject(NotificacionService);
    svc.desdeError(new HttpErrorResponse({ status: 418 }), 'Error personalizado');
    expect(add).toHaveBeenCalledWith(expect.objectContaining({ detail: 'Error personalizado' }));
  });
});
