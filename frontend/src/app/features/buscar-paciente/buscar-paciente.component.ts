import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { InputTextModule } from 'primeng/inputtext';
import { ButtonModule } from 'primeng/button';
import { CardModule } from 'primeng/card';
import { TagModule } from 'primeng/tag';
import { ProgressSpinnerModule } from 'primeng/progressspinner';
import { MessageModule } from 'primeng/message';
import { SkeletonModule } from 'primeng/skeleton';
import { MessageService } from 'primeng/api';
import { MpiService, VinculoPacienteResponse } from '../../core/services/mpi.service';

type Estado = 'idle' | 'loading' | 'ok' | 'error';

const TIPO_SEVERITY: Record<string, 'success' | 'info' | 'warn' | 'danger'> = {
  HOSPITAL:      'danger',
  CENTRO_SALUD:  'warn',
  POSTA:         'info',
  CLINICA:       'success'
};

const SECTOR_LABEL: Record<string, string> = {
  MINSA:    'MINSA',
  ESSALUD:  'EsSalud',
  PRIVADO:  'Privado',
  FFAA_PNP: 'FF.AA./PNP'
};

@Component({
  selector: 'app-buscar-paciente',
  imports: [FormsModule, RouterLink, InputTextModule, ButtonModule, CardModule, TagModule, ProgressSpinnerModule, MessageModule, SkeletonModule],
  templateUrl: './buscar-paciente.component.html',
  styleUrl: './buscar-paciente.component.scss'
})
export class BuscarPacienteComponent {
  private mpi = inject(MpiService);
  private messages = inject(MessageService);

  dni = signal('');
  estado = signal<Estado>('idle');
  resultado = signal<VinculoPacienteResponse | null>(null);
  errorMsg = signal('');

  dniValido = computed(() => /^\d{8}$/.test(this.dni().trim()));
  mostrarAvisoDni = computed(() => this.dni().length > 0 && !this.dniValido());

  tipoSeverity = TIPO_SEVERITY;
  sectorLabel = SECTOR_LABEL;

  onDniInput(valor: string): void {
    // Solo dígitos, máximo 8
    const limpio = valor.replace(/\D/g, '').slice(0, 8);
    this.dni.set(limpio);
  }

  buscar(): void {
    if (!this.dniValido()) {
      this.errorMsg.set('El DNI debe tener exactamente 8 dígitos.');
      this.estado.set('error');
      this.messages.add({ severity: 'warn', summary: 'DNI inválido', detail: 'Ingrese 8 dígitos numéricos.' });
      return;
    }

    this.estado.set('loading');
    this.resultado.set(null);

    this.mpi.buscarPaciente(this.dni().trim()).subscribe({
      next: res => {
        this.resultado.set(res);
        this.estado.set('ok');
        if (res.establecimientos.length === 0) {
          this.messages.add({ severity: 'info', summary: 'Sin historial', detail: 'Este DNI no tiene vínculos registrados.' });
        } else {
          this.messages.add({
            severity: 'success',
            summary: 'Consulta exitosa',
            detail: `${res.establecimientos.length} establecimiento(s) · fuente: ${res.fuente.toUpperCase()}`
          });
        }
      },
      error: (err: HttpErrorResponse) => {
        const detail = err.error?.detail ?? 'Error al consultar el MPI.';
        this.errorMsg.set(detail);
        this.estado.set('error');
        this.messages.add({ severity: 'error', summary: 'Error en la consulta', detail });
      }
    });
  }

  limpiar(): void {
    this.dni.set('');
    this.estado.set('idle');
    this.resultado.set(null);
  }
}
