import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Acceso {
  id: string;
  dniMasked: string;
  usuario: string | null;
  establecimientoOrigen: string | null;
  renipressConsultado: string;
  operacion: string;
  exitoso: boolean;
  detalle: string | null;
  creadoEn: string;
}

export interface AccesosPage {
  items: Acceso[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface AuditStats {
  totalAccesos: number;
  accesosHoy: number;
  accesosExitosos: number;
  accesosFallidos: number;
  tasaExito: number;
}

export interface EstadisticasPorUsuario {
  usuario: string;
  consultasHoy: number;
}

export interface AuditFiltros {
  desde?: string;
  hasta?: string;
  operacion?: string;
  exitoso?: boolean;
  page?: number;
  size?: number;
}

const API = '/api/v1/audit';

@Injectable({ providedIn: 'root' })
export class AuditService {
  private http = inject(HttpClient);

  listar(filtros: AuditFiltros): Observable<AccesosPage> {
    let params = new HttpParams();
    if (filtros.desde)     params = params.set('desde', filtros.desde);
    if (filtros.hasta)     params = params.set('hasta', filtros.hasta);
    if (filtros.operacion) params = params.set('operacion', filtros.operacion);
    if (filtros.exitoso !== undefined && filtros.exitoso !== null) {
      params = params.set('exitoso', String(filtros.exitoso));
    }
    params = params.set('page', String(filtros.page ?? 0));
    params = params.set('size', String(filtros.size ?? 20));

    return this.http.get<AccesosPage>(`${API}/accesos`, { params });
  }

  misAccesos(page = 0, size = 20): Observable<AccesosPage> {
    const params = new HttpParams().set('page', String(page)).set('size', String(size));
    return this.http.get<AccesosPage>(`${API}/mis-accesos`, { params });
  }

  estadisticas(): Observable<AuditStats> {
    return this.http.get<AuditStats>(`${API}/estadisticas`);
  }

  estadisticasPorUsuario(): Observable<EstadisticasPorUsuario[]> {
    return this.http.get<EstadisticasPorUsuario[]>(`${API}/estadisticas/por-usuario`);
  }
}
