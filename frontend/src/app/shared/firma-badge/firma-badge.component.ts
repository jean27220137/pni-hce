import { Component, computed, signal, Input } from '@angular/core';
import { TooltipModule } from 'primeng/tooltip';
import { FirmaInfo } from '../../core/services/historia.service';

/**
 * UI-RNF-02: badge que muestra el estado de la firma JWS del Bundle FHIR.
 * - válida:   verde con firmante y CMP
 * - inválida: rojo con motivo
 * - null:     gris "Sin firma"
 */
@Component({
  selector: 'app-firma-badge',
  standalone: true,
  imports: [TooltipModule],
  templateUrl: './firma-badge.component.html',
  styleUrl: './firma-badge.component.scss'
})
export class FirmaBadgeComponent {
  private _firma = signal<FirmaInfo | null>(null);
  @Input() set firma(v: FirmaInfo | null) { this._firma.set(v ?? null); }

  badgeClass = computed(() => {
    const f = this._firma();
    if (!f) return 'firma-sin-firma';
    return f.valida ? 'firma-valida' : 'firma-invalida';
  });

  badgeIcon = computed(() => {
    const f = this._firma();
    if (!f) return 'pi-question-circle';
    return f.valida ? 'pi-verified' : 'pi-exclamation-triangle';
  });

  badgeLabel = computed(() => {
    const f = this._firma();
    if (!f) return 'Sin firma';
    if (!f.valida) return 'Firma inválida';
    return `${f.firmanteNombre ?? 'Firmado'} · CMP ${f.firmanteCmp ?? '—'}`;
  });

  tooltip = computed(() => {
    const f = this._firma();
    if (!f) return 'Bundle FHIR recibido sin firma digital';
    if (!f.valida) return `Firma inválida: ${f.motivo}`;
    const hasta = f.certificadoValidoHasta
      ? new Date(f.certificadoValidoHasta).toLocaleDateString('es-PE')
      : '—';
    return `Firmante: ${f.firmanteNombre}\nCMP: ${f.firmanteCmp}\nEstablecimiento: ${f.firmanteEstablecimiento}\nVálido hasta: ${hasta}\nSerial: ${f.certificadoSerial}`;
  });
}
