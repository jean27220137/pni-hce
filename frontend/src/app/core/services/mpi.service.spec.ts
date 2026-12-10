import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MpiService, VinculoPacienteResponse } from './mpi.service';

describe('MpiService', () => {
  let service: MpiService;
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), MpiService]
    });
    service = TestBed.inject(MpiService);
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  it('buscarPaciente GET /api/v1/mpi/pacientes/{dni}/establecimientos', () => {
    const mockResp: VinculoPacienteResponse = { dni: '12345678', establecimientos: [], fuente: 'db' };
    service.buscarPaciente('12345678').subscribe(r => expect(r).toEqual(mockResp));
    controller.expectOne('/api/v1/mpi/pacientes/12345678/establecimientos').flush(mockResp);
  });

  it('listarEstablecimientos GET /api/v1/mpi/establecimientos', () => {
    service.listarEstablecimientos().subscribe(r => expect(r).toEqual([]));
    controller.expectOne('/api/v1/mpi/establecimientos').flush([]);
  });

  it('stats GET /api/v1/mpi/stats', () => {
    const mockStats = { establecimientosActivos: 2, pacientesIndexados: 10, atencionesUltimos7Dias: 5 };
    service.stats().subscribe(r => expect(r).toEqual(mockStats));
    controller.expectOne('/api/v1/mpi/stats').flush(mockStats);
  });
});
