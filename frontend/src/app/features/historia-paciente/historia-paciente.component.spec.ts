import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of, Subject, throwError } from 'rxjs';
import { EstablecimientoResumen, HistoriaResponse, HistoriaService } from '../../core/services/historia.service';
import { HistoriaPacienteComponent } from './historia-paciente.component';

const dni = '71234567';
const sede: EstablecimientoResumen = {
  codigoRenipress: 'POSTA0001', nombre: 'Posta de prueba', tipo: 'POSTA', sector: 'MINSA',
  ultimaAtencion: '2026-12-01', disponible: true, resumenFhir: null, firma: null,
};

describe('HistoriaPacienteComponent', () => {
  const obtenerHistoria = vi.fn<HistoriaService['obtenerHistoria']>();

  beforeEach(() => {
    obtenerHistoria.mockReset();
    TestBed.configureTestingModule({
      imports: [HistoriaPacienteComponent],
      providers: [
        { provide: HistoriaService, useValue: { obtenerHistoria } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ dni }) } } },
      ],
    });
  });

  it('enmascara el DNI y conserva el resultado al completar la solicitud', () => {
    const respuesta = new Subject<HistoriaResponse>();
    obtenerHistoria.mockReturnValue(respuesta);
    const componente = TestBed.createComponent(HistoriaPacienteComponent).componentInstance;

    expect(componente.dniMasked()).toBe('7***567');
    expect(componente.estado()).toBe('loading');
    expect(obtenerHistoria).toHaveBeenCalledWith(dni);

    respuesta.next({ dni, establecimientos: [sede] });
    respuesta.complete();
    expect(componente.estado()).toBe('ok');
    expect(componente.resultado()?.establecimientos).toEqual([sede]);
  });

  it('muestra el consentimiento requerido y permite consultar otra vez', () => {
    obtenerHistoria.mockReturnValueOnce(throwError(() => new HttpErrorResponse({
      status: 403, error: { title: 'Consentimiento requerido' },
    }))).mockReturnValueOnce(of({ dni, establecimientos: [] }));

    const componente = TestBed.createComponent(HistoriaPacienteComponent).componentInstance;
    expect(componente.estado()).toBe('forbidden');
    expect(componente.errorMsg()).toBe('Consentimiento requerido');
    componente.cargar();
    expect(componente.estado()).toBe('vacio');
  });

  it('presenta los detalles del error de disponibilidad', () => {
    obtenerHistoria.mockReturnValue(throwError(() => new HttpErrorResponse({
      status: 503, error: { detail: 'Consentimiento no disponible' },
    })));
    const componente = TestBed.createComponent(HistoriaPacienteComponent).componentInstance;
    expect(componente.estado()).toBe('error');
    expect(componente.errorMsg()).toBe('Consentimiento no disponible');
  });

  it('interpreta datos FHIR R4 de los distintos tipos de recurso', () => {
    obtenerHistoria.mockReturnValue(of({ dni, establecimientos: [] }));
    const componente = TestBed.createComponent(HistoriaPacienteComponent).componentInstance;
    const recursos = [
      { resourceType: 'Patient', name: [{ family: 'Pérez', given: ['Juan'] }], gender: 'male' },
      { resourceType: 'Condition', id: 'c1', code: { coding: [{ code: 'I10', display: 'Hipertensión' }] } },
      { resourceType: 'AllergyIntolerance', id: 'a1', code: { text: 'Polen' }, criticality: 'low' },
      { resourceType: 'MedicationStatement', id: 'm1', medicationCodeableConcept: { text: 'Losartán' }, status: 'active' },
      { resourceType: 'Encounter', id: 'e1', type: [{ text: 'Consulta ambulatoria' }], period: { start: '2026-12-01' } },
      { resourceType: 'Observation', id: 'o1', code: { text: 'Peso' }, valueQuantity: { value: 70, unit: 'kg' } },
      { resourceType: 'Observation', id: 'o2', valueString: 'Sin observaciones' },
    ];
    const historia = { ...sede, resumenFhir: { entry: recursos.map(resource => ({ resource })) } };

    expect(componente.pacienteDeBundle(sede)).toBeNull();
    expect(componente.pacienteDeBundle(historia)).toMatchObject({ nombre: 'Pérez Juan', genero: 'Masculino' });
    expect(componente.condicionesDeBundle(historia)[0]?.descripcion).toBe('Hipertensión');
    expect(componente.alergiasDeBundle(historia)[0]?.descripcion).toBe('Polen');
    expect(componente.medicamentosDeBundle(historia)[0]?.descripcion).toBe('Losartán');
    expect(componente.encuentrosDeBundle(historia)[0]?.tipo).toBe('Consulta ambulatoria');
    expect(componente.observacionesDeBundle(historia).map(o => o.valor)).toEqual(['70 kg', 'Sin observaciones']);
  });
});
