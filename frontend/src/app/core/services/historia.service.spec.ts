import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { HistoriaService, HistoriaResponse } from './historia.service';

describe('HistoriaService', () => {
  let service: HistoriaService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), HistoriaService]
    });
    service = TestBed.inject(HistoriaService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('obtenerHistoria GET /api/v1/pacientes/{dni}/historia', () => {
    const mockResp: HistoriaResponse = { dni: '12345678', establecimientos: [] };
    service.obtenerHistoria('12345678').subscribe(r => expect(r).toEqual(mockResp));
    controller.expectOne('/api/v1/pacientes/12345678/historia').flush(mockResp);
  });
});
