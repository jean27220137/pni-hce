import { Injectable, inject } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { MessageService } from 'primeng/api';

const MENSAJES_HTTP: Record<number, string> = {
  400: 'Los datos enviados no son válidos.',
  401: 'Su sesión ha expirado. Inicie sesión nuevamente.',
  403: 'No tiene permisos para realizar esta acción.',
  404: 'El recurso solicitado no fue encontrado.',
  409: 'Conflicto: el recurso ya existe o está en uso.',
  422: 'Los datos ingresados no superaron la validación.',
  500: 'Error interno del servidor. Intente nuevamente.',
  502: 'Servicio no disponible temporalmente.',
  503: 'Servicio no disponible. Intente en unos momentos.'
};

@Injectable({ providedIn: 'root' })
export class NotificacionService {
  private msg = inject(MessageService, { optional: true });

  exito(detail: string, summary = 'Éxito'): void {
    this.msg?.add({ severity: 'success', summary, detail, life: 4000 });
  }

  error(detail: string, summary = 'Error'): void {
    this.msg?.add({ severity: 'error', summary, detail, life: 6000 });
  }

  advertencia(detail: string, summary = 'Aviso'): void {
    this.msg?.add({ severity: 'warn', summary, detail, life: 5000 });
  }

  desdeError(err: HttpErrorResponse, fallback = 'Error inesperado.'): void {
    const errBody = err.error as Record<string, string> | null;
    const detail = MENSAJES_HTTP[err.status] ?? errBody?.['detail'] ?? errBody?.['title'] ?? fallback;
    this.error(detail);
  }
}
