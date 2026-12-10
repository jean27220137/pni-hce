import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AuditService, AccesosPage } from './audit.service';

describe('AuditService', () => {
  let service: AuditService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), AuditService]
    });
    service = TestBed.inject(AuditService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('listar envía los filtros como query params', () => {
    const mockPage: AccesosPage = { items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
    service.listar({ operacion: 'CONSULTA_HISTORIA', page: 0, size: 20 }).subscribe();
    const req = controller.expectOne(r => r.url === '/api/v1/audit/accesos');
    expect(req.request.params.get('operacion')).toBe('CONSULTA_HISTORIA');
    req.flush(mockPage);
  });

  it('misAccesos GET /api/v1/audit/mis-accesos', () => {
    const mockPage: AccesosPage = { items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };
    service.misAccesos(0, 20).subscribe(r => expect(r).toEqual(mockPage));
    const req = controller.expectOne(r => r.url === '/api/v1/audit/mis-accesos');
    expect(req.request.params.get('page')).toBe('0');
    req.flush(mockPage);
  });
});
