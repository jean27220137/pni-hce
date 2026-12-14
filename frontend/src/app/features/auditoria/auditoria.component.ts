import { Component, inject, OnInit, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';

import { TableModule, TableLazyLoadEvent } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { SelectModule } from 'primeng/select';
import { DatePickerModule } from 'primeng/datepicker';
import { MessageService } from 'primeng/api';

import { AuditService, Acceso, AuditFiltros } from '../../core/services/audit.service';

function csvCelda(valor: string): string {
  const texto = /^[\s]*[=+@-]/u.test(valor) ? "'" + valor : valor;
  return '"' + texto.replaceAll('"', '""') + '"';
}

@Component({
  selector: 'app-auditoria',
  imports: [
    DatePipe, FormsModule,
    TableModule, TagModule, ButtonModule, InputTextModule, SelectModule, DatePickerModule
  ],
  templateUrl: './auditoria.component.html',
  styleUrl: './auditoria.component.scss'
})
export class AuditoriaComponent implements OnInit {
  private audit = inject(AuditService);
  private messages = inject(MessageService);

  accesos = signal<Acceso[]>([]);
  total = signal(0);
  loading = signal(false);

  fDesde: Date | null = null;
  fHasta: Date | null = null;
  fOperacion: string | null = null;
  fExitoso: boolean | null = null;

  operaciones = [
    { label: 'Todas', value: null },
    { label: 'Búsqueda MPI', value: 'BUSQUEDA_MPI' },
    { label: 'Consulta Historia', value: 'CONSULTA_HISTORIA' },
    { label: 'Registro Vínculo', value: 'REGISTRO_VINCULO' },
    { label: 'Consentimiento', value: 'CONSENTIMIENTO' }
  ];

  estados = [
    { label: 'Todos', value: null },
    { label: 'Éxito', value: true },
    { label: 'Fallo', value: false }
  ];

  ngOnInit(): void {}

  cargar(event: TableLazyLoadEvent): void {
    this.loading.set(true);
    const first = event.first ?? 0;
    const rows = event.rows ?? 20;
    const page = Math.floor(first / rows);

    const filtros: AuditFiltros = {
      page,
      size: rows,
      desde: this.fDesde?.toISOString(),
      hasta: this.fHasta?.toISOString(),
      operacion: this.fOperacion ?? undefined,
      exitoso: this.fExitoso ?? undefined
    };

    this.audit.listar(filtros).subscribe({
      next: resp => {
        this.accesos.set(resp.items);
        this.total.set(resp.totalElements);
        this.loading.set(false);
      },
      error: () => {
        this.messages.add({ severity: 'error', summary: 'Error', detail: 'No se pudo cargar la auditoría.' });
        this.loading.set(false);
      }
    });
  }

  aplicarFiltros(): void {
    this.cargar({ first: 0, rows: 20 });
  }

  limpiarFiltros(): void {
    this.fDesde = null;
    this.fHasta = null;
    this.fOperacion = null;
    this.fExitoso = null;
    this.aplicarFiltros();
  }

  exportarCsv(): void {
    const rows = this.accesos();
    if (rows.length === 0) {
      this.messages.add({ severity: 'warn', summary: 'Sin datos', detail: 'No hay accesos para exportar.' });
      return;
    }
    const header = ['fecha', 'dni_masked', 'usuario', 'operacion', 'origen', 'renipress', 'exitoso', 'detalle'];
    const csv = [
      header.join(','),
      ...rows.map(a => [
        a.creadoEn,
        a.dniMasked,
        a.usuario ?? '',
        a.operacion,
        a.establecimientoOrigen ?? '',
        a.renipressConsultado,
        a.exitoso ? 'SI' : 'NO',
        a.detalle ?? ''
      ].map(csvCelda).join(','))
    ].join('\n');

    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `auditoria-pni-hce-${new Date().toISOString().slice(0, 10)}.csv`;
    link.click();
    URL.revokeObjectURL(url);

    this.messages.add({ severity: 'success', summary: 'Exportado', detail: `${rows.length} filas en CSV.` });
  }

  severidad(exitoso: boolean): 'success' | 'danger' {
    return exitoso ? 'success' : 'danger';
  }
}
