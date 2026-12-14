import { Component, inject, OnInit, signal } from '@angular/core';
import { TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { MpiService, EstablecimientoDto } from '../../core/services/mpi.service';
import { EstadoVistaComponent, VistaEstado } from '../../shared/estado-vista/estado-vista.component';

const TIPO_SEVERITY: Record<string, 'success' | 'info' | 'warn' | 'danger'> = {
  HOSPITAL:     'danger',
  CENTRO_SALUD: 'warn',
  POSTA:        'info',
  CLINICA:      'success'
};

@Component({
  selector: 'app-establecimientos',
  imports: [TableModule, TagModule, EstadoVistaComponent],
  templateUrl: './establecimientos.component.html',
  styleUrl: './establecimientos.component.scss'
})
export class EstablecimientosComponent implements OnInit {
  private mpi = inject(MpiService);

  establecimientos = signal<EstablecimientoDto[]>([]);
  estado = signal<VistaEstado>('loading');
  errorMsg = signal('');

  tipoSeverity = TIPO_SEVERITY;

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.estado.set('loading');
    this.mpi.listarEstablecimientos().subscribe({
      next: data => {
        this.establecimientos.set(data);
        this.estado.set(data.length === 0 ? 'vacio' : 'ok');
      },
      error: () => {
        this.errorMsg.set('No se pudo cargar la lista de establecimientos.');
        this.estado.set('error');
      }
    });
  }
}
