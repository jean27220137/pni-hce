import { Component, inject, signal } from '@angular/core';
import { DatePipe, JsonPipe } from '@angular/common';
import { ActivatedRoute } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { CardModule } from 'primeng/card';
import { TagModule } from 'primeng/tag';
import { PanelModule } from 'primeng/panel';
import { DividerModule } from 'primeng/divider';
import { HistoriaService, HistoriaResponse, EstablecimientoResumen } from '../../core/services/historia.service';
import { EstadoVistaComponent, VistaEstado } from '../../shared/estado-vista/estado-vista.component';
import { FirmaBadgeComponent } from '../../shared/firma-badge/firma-badge.component';

type Recurso = Record<string, unknown>;

export interface DatosPaciente { nombre: string; fechaNacimiento: string; genero: string; }
export interface Condicion { id: string; codigo: string; descripcion: string; inicio: string; }
export interface Alergia { id: string; descripcion: string; criticidad: string; }
export interface Medicamento { id: string; descripcion: string; estado: string; }
export interface Encuentro { id: string; tipo: string; periodo: string; }
export interface Observacion { id: string; descripcion: string; valor: string; fecha: string; }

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
  const wrapper = res[campo] as Record<string, unknown[]> | undefined;
  const coding = wrapper?.['coding'];
  if (!Array.isArray(coding) || coding.length === 0) return String(res['id'] ?? '');
  const c = coding[0] as Record<string, string>;
  return c['display'] || c['code'] || '';
}

@Component({
  selector: 'app-historia-paciente',
  standalone: true,
  imports: [DatePipe, JsonPipe, CardModule, TagModule, PanelModule, DividerModule, EstadoVistaComponent, FirmaBadgeComponent],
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
  tipoSeverity = TIPO_SEVERITY;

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
      const coding = (med?.['concept'] as Record<string, unknown[]> | undefined)?.['coding'];
      const nombre = Array.isArray(coding) && coding.length > 0
        ? String((coding[0] as Record<string, string>)['display'] ?? '')
        : '—';
      return { id: String(r['id'] ?? ''), descripcion: nombre, estado: String(r['status'] ?? '') };
    });
  }

  encuentrosDeBundle(est: EstablecimientoResumen): Encuentro[] {
    const bundle = est.resumenFhir as Record<string, unknown> | null;
    return entradas(bundle, 'Encounter').map(r => {
      const period = r['period'] as Record<string, string> | undefined;
      return {
        id: String(r['id'] ?? ''),
        tipo: primerCodigo(r, 'type'),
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
}
