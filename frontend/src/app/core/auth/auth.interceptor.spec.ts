import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let controller: HttpTestingController;

  function setup(token: string | null) {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { token: () => token } }
      ]
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
  }

  afterEach(() => controller.verify());

  it('agrega Authorization cuando hay token', () => {
    setup('tok-123');
    http.get('/api/v1/mpi/stats').subscribe();
    const req = controller.expectOne('/api/v1/mpi/stats');
    expect(req.request.headers.get('Authorization')).toBe('Bearer tok-123');
    req.flush({});
  });

  it('no agrega Authorization cuando no hay token', () => {
    setup(null);
    http.get('/api/v1/mpi/stats').subscribe();
    const req = controller.expectOne('/api/v1/mpi/stats');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });
});
