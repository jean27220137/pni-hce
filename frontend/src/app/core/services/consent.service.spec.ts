import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ConsentService } from './consent.service';

describe('ConsentService', () => {
  let servicio: ConsentService;
  let http: HttpTestingController;
  const ruta = '/api/v1/consent/pacientes/71234567';

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    servicio = TestBed.inject(ConsentService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulta el estado actual por GET', () => {
    servicio.consultar('71234567').subscribe(r => expect(r.estado).toBe('GRANTED'));
    http.expectOne({ url: ruta, method: 'GET' }).flush({ estado: 'GRANTED' });
  });

  it('envía la revocación con PUT y entrega la respuesta al componente', () => {
    servicio.registrar('71234567', { estado: 'REVOKED' }).subscribe(r => expect(r.estado).toBe('REVOKED'));
    const solicitud = http.expectOne({ url: ruta, method: 'PUT' });
    expect(solicitud.request.body).toEqual({ estado: 'REVOKED' });
    solicitud.flush({ estado: 'REVOKED' });
  });
});
