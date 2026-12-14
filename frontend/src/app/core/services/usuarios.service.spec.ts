import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { UsuariosService } from './usuarios.service';

describe('UsuariosService', () => {
  let service: UsuariosService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(UsuariosService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  // UI-RF-08: listar usuarios paginados
  it('listar llama a GET /api/v1/usuarios con parámetros correctos', () => {
    service.listar({ page: 0, size: 20, rol: 'MEDICO' }).subscribe();
    const req = http.expectOne(r => r.url === '/api/v1/usuarios' && r.params.get('rol') === 'MEDICO');
    expect(req.request.method).toBe('GET');
    req.flush({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
  });

  // UI-RF-09: cambiar estado
  it('cambiarEstado llama a PATCH /api/v1/usuarios/:id/estado', () => {
    service.cambiarEstado('id-123', false).subscribe();
    const req = http.expectOne('/api/v1/usuarios/id-123/estado');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ habilitado: false });
    req.flush(null);
  });

  // UI-RF-09: reset password
  it('resetPassword llama a POST /api/v1/usuarios/:id/reset-password', () => {
    service.resetPassword('id-456').subscribe();
    const req = http.expectOne('/api/v1/usuarios/id-456/reset-password');
    expect(req.request.method).toBe('POST');
    req.flush({ passwordTemporal: 'abc123!Aa1' });
  });

  // UI-RF-09: validar DNI
  it('validarDni llama a GET /api/v1/identidad/dni/:dni', () => {
    service.validarDni('71234567').subscribe();
    const req = http.expectOne('/api/v1/identidad/dni/71234567');
    expect(req.request.method).toBe('GET');
    req.flush({ dni: '71234567', nombres: 'Demo', apellidos: 'Paciente', activo: true });
  });

  // UI-RF-09: registrar usuario
  it('registrar llama a POST /api/v1/auth/registro', () => {
    service.registrar({ dni: '40000099', email: 'e@e.pe', rol: 'MEDICO', password: 'p' }).subscribe();
    const req = http.expectOne('/api/v1/auth/registro');
    expect(req.request.method).toBe('POST');
    req.flush({ usuario: 'j.test', dni: '40000099', nombreCompleto: 'J Test',
                rol: 'MEDICO', establecimiento: 'POSTA0001', identityProviderUserId: 'kc-id' });
  });
});
