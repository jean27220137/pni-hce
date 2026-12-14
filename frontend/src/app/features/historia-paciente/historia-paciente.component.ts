import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe, JsonPipe } from '@angular/common';
import { ActivatedRoute } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { CardModule } from 'primeng/card';
import { TagModule } from 'primeng/tag';
import { PanelModule } from 'primeng/panel';
import { DividerModule } from 'primeng/divider';
import { TabsModule } from 'primeng/tabs';
import { HistoriaService, HistoriaResponse, EstablecimientoResumen } from '../../core/services/historia.service';
import { EstadoVistaComponent, VistaEstado } from '../../shared/estado-vista/estado-vista.component';

type Recurso = Record<string, unknown>;

export interface DatosPaciente { nombre: string; fechaNacimiento: string; genero: string; }
export interface Condicion { id: string; codigo: string; descripcion: string; inicio: string; }
export interface Alergia { id: string; descripcion: string; criticidad: string; }
export interface Medicamento { id: string; descripcion: string; estado: string; }
export interface Encuentro { id: string; tipo: string; periodo: string; }
export interface Observacion { id: string; descripcion: string; valor: string; fecha: string; }
export interface Inmunizacion { id: string; vacuna: string; fecha: string; }
export interface Procedimiento { id: string; descripcion: string; fecha: string; resultado: string; }
export interface InformeDiagnostico { id: string; titulo: string; fecha: string; conclusion: string; }
export interface ResumenGlobal {
  condicionesUnicas: Condicion[];
  medicamentosActivos: Medicamento[];
  todasAlergias: Array<Alergia & { fuente: string }>;
}

const TIPO_SEVERITY: Record<string, 'success' | 'info' | 'warn' | 'danger'> = {
  HOSPITAL: 'danger', CENTRO_SALUD: 'warn', POSTA: 'info', CLINICA: 'success'
};

function maskDni(dni: string): string {
  if (!/^\d{8}$/.test(dni)) return dni;
  return `${dni[0]}***${dni.slice(5)}`;
}

function entradas(bundle: Record<string, unknown> | null, tipo: string): Recurso[] {
  if (!bundle || !Array.isArray(bundle['entry'])) return [];
  return (bundle['entry'] as Recurso[])
    .map(e => e['resource'] as Recurso | undefined)
    .filter((r): r is Recurso => !!r && r['resourceType'] === tipo);
}

function primerCodigo(res: Recurso, campo: string): string {
  return textoConcepto(res[campo]) || String(res['id'] ?? '');
}

function textoConcepto(concepto: unknown): string {
  const wrapper = concepto as Record<string, unknown> | undefined;
  const coding = wrapper?.['coding'];
  const c = Array.isArray(coding) ? coding[0] as Record<string, string> | undefined : undefined;
  return String(wrapper?.['text'] || c?.['display'] || c?.['code'] || '');
}

@Component({
  selector: 'app-historia-paciente',
  standalone: true,
  imports: [DatePipe, JsonPipe, CardModule, TagModule, PanelModule, DividerModule, TabsModule, EstadoVistaComponent],
  templateUrl: './historia-paciente.component.html',
  styleUrl: './historia-paciente.component.scss'
})
export class HistoriaPacienteComponent {
  private historia = inject(HistoriaService);
  private route = inject(ActivatedRoute);

  estado = signal<VistaEstado>('loading');
  resultado = signal<HistoriaResponse | null>(null);
  errorMsg = signal('');
  dniMasked = signal('');
  tabActiva = 'resumen';
  tipoSeverity = TIPO_SEVERITY;

  // Cabecera sticky: datos del primer paciente disponible
  pacientePrincipal = computed<DatosPaciente | null>(() => {
    for (const est of this.resultado()?.establecimientos ?? []) {
      if (est.disponible) {
        const p = this.pacienteDeBundle(est);
        if (p) return p;
      }
    }
    return null;
  });

  edadPaciente = computed<number | null>(() => {
    const dob = this.pacientePrincipal()?.fechaNacimiento;
    if (!dob) return null;
    const hoy = new Date();
    const nac = new Date(dob);
    let edad = hoy.getFullYear() - nac.getFullYear();
    if (hoy.getMonth() < nac.getMonth() || (hoy.getMonth() === nac.getMonth() && hoy.getDate() < nac.getDate())) edad--;
    return edad;
  });

  establecimientosNoDisponibles = computed(() =>
    (this.resultado()?.establecimientos ?? []).filter(e => !e.disponible)
  );

  // Vistas agregadas (para los tabs)
  todasAlergiasConFuente = computed<Array<Alergia & { fuente: string }>>(() =>
    (this.resultado()?.establecimientos ?? [])
      .filter(e => e.disponible)
      .flatMap(est => this.alergiasDeBundle(est).map(a => ({ ...a, fuente: est.nombre })))
  );

  todasAtenciones = computed(() =>
    (this.resultado()?.establecimientos ?? [])
      .filter(e => e.disponible)
      .flatMap(est => this.encuentrosDeBundle(est).map(e => ({ ...e, establecimiento: est.nombre })))
  );

  todasObservaciones = computed(() =>
    (this.resultado()?.establecimientos ?? [])
      .filter(e => e.disponible)
      .flatMap(est => this.observacionesDeBundle(est).map(o => ({ ...o, establecimiento: est.nombre })))
  );

  todosMedicamentos = computed(() =>
    (this.resultado()?.establecimientos ?? [])
      .filter(e => e.disponible)
      .flatMap(est => this.medicamentosDeBundle(est).map(m => ({ ...m, establecimiento: est.nombre })))
  );

  todasVacunas = computed(() =>
    (this.resultado()?.establecimientos ?? [])
      .filter(e => e.disponible)
      .flatMap(est => this.inmunizacionesDeBundle(est).map(v => ({ ...v, establecimiento: est.nombre })))
  );

  todosProcedimientos = computed(() =>
    (this.resultado()?.establecimientos ?? [])
      .filter(e => e.disponible)
      .flatMap(est => this.procedimientosDeBundle(est).map(p => ({ ...p, establecimiento: est.nombre })))
  );

  todosInformes = computed(() =>
    (this.resultado()?.establecimientos ?? [])
      .filter(e => e.disponible)
      .flatMap(est => this.informesDeBundle(est).map(i => ({ ...i, establecimiento: est.nombre })))
  );

  resumenGlobal = computed<ResumenGlobal | null>(() => {
    const r = this.resultado();
    if (!r || r.establecimientos.length === 0) return null;
    const condMap = new Map<string, Condicion>();
    const medMap = new Map<string, Medicamento>();
    const alergias: Array<Alergia & { fuente: string }> = [];
    for (const est of r.establecimientos) {
      if (!est.disponible) continue;
      this.condicionesDeBundle(est).forEach(c => condMap.set(c.codigo + '|' + c.descripcion, c));
      this.medicamentosDeBundle(est)
        .filter(m => m.estado === 'active')
        .forEach(m => medMap.set(m.descripcion, m));
      this.alergiasDeBundle(est).forEach(a => alergias.push({ ...a, fuente: est.nombre }));
    }
    const condicionesUnicas = Array.from(condMap.values());
    const medicamentosActivos = Array.from(medMap.values());
    if (condicionesUnicas.length === 0 && medicamentosActivos.length === 0 && alergias.length === 0) return null;
    return { condicionesUnicas, medicamentosActivos, todasAlergias: alergias };
  });

  private dni = '';

  constructor() {
    this.dni = this.route.snapshot.paramMap.get('dni') ?? '';
    this.dniMasked.set(maskDni(this.dni));
    this.cargar();
  }

  cargar(): void {
    this.estado.set('loading');
    this.historia.obtenerHistoria(this.dni).subscribe({
      next: res => {
        this.resultado.set(res);
        this.estado.set(res.establecimientos.length === 0 ? 'vacio' : 'ok');
      },
      error: (err: HttpErrorResponse) => {
        if (err.status === 403) {
          this.errorMsg.set(err.error?.title ?? '');
          this.estado.set('forbidden');
        } else {
          this.errorMsg.set(err.error?.detail ?? 'Error al obtener la historia clínica.');
          this.estado.set('error');
        }
      }
    });
  }

  pacienteDeBundle(est: EstablecimientoResumen): DatosPaciente | null {
    const bundle = est.resumenFhir as Record<string, unknown> | null;
    const ps = entradas(bundle, 'Patient');
    if (ps.length === 0) return null;
    const p = ps[0];
    const names = p['name'] as Array<Record<string, unknown>> | undefined;
    const nombre = names?.[0]
      ? `${(names[0]['family'] ?? '')} ${((names[0]['given'] as string[] | undefined)?.[0] ?? '')}`.trim()
      : '—';
    const generoMap: Record<string, string> = { male: 'Masculino', female: 'Femenino', other: 'Otro', unknown: 'Desconocido' };
    return {
      nombre,
      fechaNacimiento: String(p['birthDate'] ?? ''),
      genero: generoMap[String(p['gender'] ?? '')] ?? String(p['gender'] ?? '—')
    };
  }

  condicionesDeBundle(est: EstablecimientoResumen): Condicion[] {
    const bundle = est.resumenFhir as Record<string, unknown> | null;
    return entradas(bundle, 'Condition').map(r => ({
      id: String(r['id'] ?? ''),
      codigo: primerCodigo(r, 'code'),
      descripcion: primerCodigo(r, 'code'),
      inicio: String((r['onsetDateTime'] ?? r['recordedDate'] ?? ''))
    }));
  }

  alergiasDeBundle(est: EstablecimientoResumen): Alergia[] {
    const bundle = est.resumenFhir as Record<string, unknown> | null;
    return entradas(bundle, 'AllergyIntolerance').map(r => ({
      id: String(r['id'] ?? ''),
      descripcion: primerCodigo(r, 'code'),
      criticidad: String(r['criticality'] ?? 'unknown')
    }));
  }

  medicamentosDeBundle(est: EstablecimientoResumen): Medicamento[] {
    const bundle = est.resumenFhir as Record<string, unknown> | null;
    return entradas(bundle, 'MedicationStatement').map(r => {
      const med = r['medication'] as Record<string, unknown> | undefined;
      const nombre = textoConcepto(r['medicationCodeableConcept'] ?? med?.['concept']) || '—';
      return { id: String(r['id'] ?? ''), descripcion: nombre, estado: String(r['status'] ?? '') };
    });
  }

  encuentrosDeBundle(est: EstablecimientoResumen): Encuentro[] {
    const bundle = est.resumenFhir as Record<string, unknown> | null;
    return entradas(bundle, 'Encounter').map(r => {
      const period = r['period'] as Record<string, string> | undefined;
      return {
        id: String(r['id'] ?? ''),
        tipo: Array.isArray(r['type'])
          ? textoConcepto(r['type'][0]) || '—'
          : primerCodigo(r, 'type'),
        periodo: period ? `${period['start'] ?? ''} – ${period['end'] ?? ''}` : '—'
      };
    });
  }

  observacionesDeBundle(est: EstablecimientoResumen): Observacion[] {
    const bundle = est.resumenFhir as Record<string, unknown> | null;
    return entradas(bundle, 'Observation').slice(0, 10).map(r => {
      const qty = r['valueQuantity'] as Record<string, unknown> | undefined;
      const valor = qty ? `${qty['value'] ?? ''} ${qty['unit'] ?? ''}`.trim() : String(r['valueString'] ?? '—');
      return {
        id: String(r['id'] ?? ''),
        descripcion: primerCodigo(r, 'code'),
        valor,
        fecha: String(r['effectiveDateTime'] ?? '')
      };
    });
  }

  inmunizacionesDeBundle(est: EstablecimientoResumen): Inmunizacion[] {
    const bundle = est.resumenFhir as Record<string, unknown> | null;
    return entradas(bundle, 'Immunization').map(r => ({
      id: String(r['id'] ?? ''),
      vacuna: textoConcepto(r['vaccineCode']) || '—',
      fecha: String(r['occurrenceDateTime'] ?? r['occurrenceString'] ?? '')
    }));
  }

  procedimientosDeBundle(est: EstablecimientoResumen): Procedimiento[] {
    const bundle = est.resumenFhir as Record<string, unknown> | null;
    return entradas(bundle, 'Procedure').map(r => {
      const outcome = r['outcome'] as Record<string, unknown> | undefined;
      return {
        id: String(r['id'] ?? ''),
        descripcion: textoConcepto(r['code']) || '—',
        fecha: String(r['performedDateTime'] ?? r['performedPeriod'] ?? ''),
        resultado: String(outcome?.['text'] ?? '')
      };
    });
  }

  informesDeBundle(est: EstablecimientoResumen): InformeDiagnostico[] {
    const bundle = est.resumenFhir as Record<string, unknown> | null;
    return entradas(bundle, 'DiagnosticReport').map(r => ({
      id: String(r['id'] ?? ''),
      titulo: textoConcepto(r['code']) || '—',
      fecha: String(r['effectiveDateTime'] ?? r['effectivePeriod'] ?? ''),
      conclusion: String(r['conclusion'] ?? '')
    }));
  }

  tieneDatos(est: EstablecimientoResumen): boolean {
    return !!(
      this.pacienteDeBundle(est) ||
      this.condicionesDeBundle(est).length ||
      this.alergiasDeBundle(est).length ||
      this.medicamentosDeBundle(est).length ||
      this.encuentrosDeBundle(est).length ||
      this.observacionesDeBundle(est).length ||
      this.inmunizacionesDeBundle(est).length ||
      this.procedimientosDeBundle(est).length ||
      this.informesDeBundle(est).length
    );
  }
}
