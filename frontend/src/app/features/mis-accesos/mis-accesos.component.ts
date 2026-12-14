import { Component, inject, OnInit, signal } from '@angular/core';
import { DatePipe, TitleCasePipe } from '@angular/common';
import { TableModule, TableLazyLoadEvent } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { MessageService } from 'primeng/api';
import { AuditService, Acceso } from '../../core/services/audit.service';
import { AuthService } from '../../core/auth/auth.service';
import { EstadoVistaComponent, VistaEstado } from '../../shared/estado-vista/estado-vista.component';

@Component({
  selector: 'app-mis-accesos',
  standalone: true,
  imports: [DatePipe, TitleCasePipe, TableModule, TagModule, EstadoVistaComponent],
  templateUrl: './mis-accesos.component.html',
  styleUrl: './mis-accesos.component.scss'
})
export class MisAccesosComponent implements OnInit {
  private audit = inject(AuditService);
  private auth = inject(AuthService);
  private messages = inject(MessageService);

  accesos = signal<Acceso[]>([]);
  total = signal(0);
  estado = signal<VistaEstado>('loading');

  dniMasked = signal('');

  ngOnInit(): void {
    const dni = this.auth.perfil()?.dni ?? '';
    if (dni.length === 8) {
      this.dniMasked.set(`${dni[0]}***${dni.slice(5)}`);
    }
    this.cargar({ first: 0, rows: 20 });
  }

  cargar(event: TableLazyLoadEvent): void {
    this.estado.set('loading');
    const first = event.first ?? 0;
    const rows = event.rows ?? 20;
    const page = Math.floor(first / rows);

    this.audit.misAccesos(page, rows).subscribe({
      next: resp => {
        this.accesos.set(resp.items);
        this.total.set(resp.totalElements);
        this.estado.set(resp.items.length === 0 ? 'vacio' : 'ok');
      },
      error: () => {
        this.messages.add({ severity: 'error', summary: 'Error', detail: 'No se pudieron cargar sus accesos.' });
        this.estado.set('error');
      }
    });
  }

  severidad(exitoso: boolean): 'success' | 'danger' {
    return exitoso ? 'success' : 'danger';
  }
}
