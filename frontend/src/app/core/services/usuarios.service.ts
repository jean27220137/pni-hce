import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface UsuarioResponse {
  id: string;
  username: string;
  nombreCompleto: string;
  email: string;
  roles: string[];
  establecimiento: string | null;
  cmp: string | null;
  dniMasked: string | null;
  habilitado: boolean;
  creadoEnMs: number | null;
}

export interface UsuariosPageResponse {
  items: UsuarioResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface UsuariosFiltros {
  rol?: string;
  establecimiento?: string;
  q?: string;
  page?: number;
  size?: number;
}

export interface RegistroUsuarioRequest {
  dni: string;
  cmp?: string;
  email: string;
  rol: string;
  codigoRenipress?: string;
  password: string;
}

export interface RegistroUsuarioResponse {
  usuario: string;
  dni: string;
  nombreCompleto: string;
  rol: string;
  establecimiento: string | null;
  identityProviderUserId: string;
}

export interface ResetPasswordResponse {
  passwordTemporal: string;
}

export interface DatosIdentidad {
  dni: string;
  nombres: string;
  apellidos: string;
  activo: boolean;
}

export interface DatosMedico {
  cmp: string;
  dni: string;
  nombreCompleto: string;
  especialidad: string;
  habilitado: boolean;
}

const API = '/api/v1';

@Injectable({ providedIn: 'root' })
export class UsuariosService {
  private http = inject(HttpClient);

  listar(filtros: UsuariosFiltros = {}): Observable<UsuariosPageResponse> {
    let params = new HttpParams()
      .set('page', String(filtros.page ?? 0))
      .set('size', String(filtros.size ?? 20));
    if (filtros.rol) params = params.set('rol', filtros.rol);
    if (filtros.establecimiento) params = params.set('establecimiento', filtros.establecimiento);
    if (filtros.q) params = params.set('q', filtros.q);
    return this.http.get<UsuariosPageResponse>(`${API}/usuarios`, { params });
  }

  obtener(id: string): Observable<UsuarioResponse> {
    return this.http.get<UsuarioResponse>(`${API}/usuarios/${id}`);
  }

  cambiarEstado(id: string, habilitado: boolean): Observable<void> {
    return this.http.patch<void>(`${API}/usuarios/${id}/estado`, { habilitado });
  }

  resetPassword(id: string): Observable<ResetPasswordResponse> {
    return this.http.post<ResetPasswordResponse>(`${API}/usuarios/${id}/reset-password`, {});
  }

  registrar(req: RegistroUsuarioRequest): Observable<RegistroUsuarioResponse> {
    return this.http.post<RegistroUsuarioResponse>(`${API}/auth/registro`, req);
  }

  validarDni(dni: string): Observable<DatosIdentidad> {
    return this.http.get<DatosIdentidad>(`${API}/identidad/dni/${dni}`);
  }

  validarCmp(cmp: string): Observable<DatosMedico> {
    return this.http.get<DatosMedico>(`${API}/identidad/cmp/${cmp}`);
  }
}
