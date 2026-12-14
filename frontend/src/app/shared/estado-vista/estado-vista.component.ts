import { Component, input, output } from '@angular/core';
import { ButtonModule } from 'primeng/button';
import { SkeletonModule } from 'primeng/skeleton';

export type VistaEstado = 'loading' | 'ok' | 'vacio' | 'error' | 'forbidden';

/**
 * UI-RNF-01: componente reutilizable para estados de carga, vacío, error y sin permisos.
 * Uso:
 *   <app-estado-vista [estado]="estado()" [errorMsg]="errorMsg()" (reintentar)="cargar()">
 *     <!-- contenido cuando estado === 'ok' -->
 *   </app-estado-vista>
 */
@Component({
  selector: 'app-estado-vista',
  standalone: true,
  imports: [SkeletonModule, ButtonModule],
  templateUrl: './estado-vista.component.html',
  styleUrl: './estado-vista.component.scss'
})
export class EstadoVistaComponent {
  estado = input.required<VistaEstado>();
  errorMsg = input<string>('Ocurrió un error inesperado.');
  mensajeSinPermiso = input('');
  reintentar = output<void>();
}
