import { TestBed } from '@angular/core/testing';
import { ComponentFixture } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { of, throwError } from 'rxjs';
import { signal } from '@angular/core';
import { UsuariosComponent } from './usuarios.component';
import { UsuariosService } from '../../core/services/usuarios.service';
import { AuthService } from '../../core/auth/auth.service';

function mockAuthService(rol = 'ADMIN_PLATAFORMA') {
  const perfil = signal<any>({ preferredUsername: 'admin', nombreCompleto: 'Admin',
    email: 'a@b.pe', roles: [rol], establecimiento: 'POSTA0001' });
  return {
    perfil,
    autenticado: () => true,
    tieneRol: (...roles: string[]) => roles.includes(rol)
  };
}

function mockUsuariosService() {
  return {
    listar: vi.fn(),
    cambiarEstado: vi.fn(),
    resetPassword: vi.fn(),
    registrar: vi.fn(),
    validarDni: vi.fn(),
    validarCmp: vi.fn()
  };
}

const paginaVacia = { items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 };

describe('UsuariosComponent', () => {
  let fixture: ComponentFixture<UsuariosComponent>;
  let component: UsuariosComponent;
  let svc: ReturnType<typeof mockUsuariosService>;

  beforeEach(async () => {
    svc = mockUsuariosService();
    svc.listar.mockReturnValue(of(paginaVacia));

    await TestBed.configureTestingModule({
      imports: [UsuariosComponent],
      providers: [
        provideHttpClient(), provideHttpClientTesting(), provideRouter([]),
        { provide: UsuariosService, useValue: svc },
        { provide: AuthService, useValue: mockAuthService() }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(UsuariosComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  // UI-RF-08: carga inicial
  it('ngOnInit carga la lista de usuarios', () => {
    expect(svc.listar).toHaveBeenCalledWith(expect.objectContaining({ page: 0 }));
    expect(component.estado()).toBe('vacio');
  });

  // UI-RF-08: estado ok cuando hay resultados
  it('estado ok cuando hay usuarios', () => {
    const items = [{ id: '1', username: 'dr.perez', nombreCompleto: 'Juan Pérez',
      email: 'j@p.pe', roles: ['MEDICO'], establecimiento: 'POSTA0001',
      cmp: '12345', dniMasked: '4***001', habilitado: true, creadoEnMs: null }];
    svc.listar.mockReturnValue(of({ items, page: 0, size: 20, totalElements: 1, totalPages: 1 }));
    component.cargar(0);
    expect(component.estado()).toBe('ok');
    expect(component.usuarios().length).toBe(1);
  });

  // UI-RF-08: estado error cuando falla el servicio
  it('estado error cuando listar falla', () => {
    svc.listar.mockReturnValue(throwError(() => new Error('500')));
    component.cargar(0);
    expect(component.estado()).toBe('error');
  });

  // UI-RF-09: abrirRegistro inicializa el diálogo en paso 1
  it('abrirRegistro inicializa el formulario en paso 1', () => {
    component.abrirRegistro();
    expect(component.dialogVisible()).toBe(true);
    expect(component.paso()).toBe(1);
    expect(component.formDni()).toBe('');
  });

  // UI-RF-09: rolSeverity
  it('rolSeverity MEDICO devuelve info', () => {
    expect(component.rolSeverity('MEDICO')).toBe('info');
  });

  it('rolSeverity ADMIN_PLATAFORMA devuelve danger', () => {
    expect(component.rolSeverity('ADMIN_PLATAFORMA')).toBe('danger');
  });
});
