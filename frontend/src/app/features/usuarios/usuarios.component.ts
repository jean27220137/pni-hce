import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CommonModule } from '@angular/common';
import { TableModule } from 'primeng/table';
import { ButtonModule } from 'primeng/button';
import { TagModule } from 'primeng/tag';
import { DialogModule } from 'primeng/dialog';
import { InputTextModule } from 'primeng/inputtext';
import { SelectModule } from 'primeng/select';
import { ToggleSwitchModule } from 'primeng/toggleswitch';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { ToastModule } from 'primeng/toast';
import { ConfirmationService, MessageService } from 'primeng/api';
import { ClipboardModule } from '@angular/cdk/clipboard';

import {
  UsuariosService, UsuarioResponse, UsuariosFiltros,
  DatosIdentidad, DatosMedico, RegistroUsuarioRequest
} from '../../core/services/usuarios.service';
import { AuthService } from '../../core/auth/auth.service';
import { EstadoVistaComponent } from '../../shared/estado-vista/estado-vista.component';

type VistaEstado = 'loading' | 'ok' | 'vacio' | 'error';

@Component({
  selector: 'app-usuarios',
  standalone: true,
  imports: [
    CommonModule, FormsModule,
    TableModule, ButtonModule, TagModule, DialogModule,
    InputTextModule, SelectModule, ToggleSwitchModule,
    ConfirmDialogModule, ToastModule, ClipboardModule,
    EstadoVistaComponent
  ],
  providers: [ConfirmationService, MessageService],
  templateUrl: './usuarios.component.html',
  styleUrl: './usuarios.component.scss'
})
export class UsuariosComponent implements OnInit {
  private svc = inject(UsuariosService);
  private auth = inject(AuthService);
  private confirm = inject(ConfirmationService);
  private toast = inject(MessageService);

  esAdminPlataforma = computed(() => this.auth.tieneRol('ADMIN_PLATAFORMA'));

  // ── tabla ────────────────────────────────────────────────────────────────
  estado = signal<VistaEstado>('loading');
  errorMsg = signal('');
  usuarios = signal<UsuarioResponse[]>([]);
  totalElements = signal(0);
  currentPage = signal(0);
  pageSize = 20;

  // filtros
  busqueda = signal('');
  rolFiltro = signal('');
  estabFiltro = signal('');

  rolesOpciones = [
    { label: 'Todos los roles', value: '' },
    { label: 'Médico', value: 'MEDICO' },
    { label: 'Admin Establecimiento', value: 'ADMIN_ESTABLECIMIENTO' },
    { label: 'Auditor', value: 'AUDITOR' },
    { label: 'Admin Plataforma', value: 'ADMIN_PLATAFORMA' }
  ];

  // ── diálogo registro ──────────────────────────────────────────────────────
  dialogVisible = signal(false);
  paso = signal<1 | 2>(1);
  cargandoDni = signal(false);
  cargandoCmp = signal(false);

  // formulario paso 1
  formDni = signal('');
  formCmp = signal('');
  datosIdentidad = signal<DatosIdentidad | null>(null);
  datosMedico = signal<DatosMedico | null>(null);
  errorDni = signal('');
  errorCmp = signal('');

  // formulario paso 2
  formEmail = signal('');
  formRol = signal('MEDICO');
  formEstab = signal('');
  formPassword = signal('');
  guardando = signal(false);

  rolesCreables = computed(() => {
    if (this.esAdminPlataforma()) {
      return [
        { label: 'Médico', value: 'MEDICO' },
        { label: 'Admin Establecimiento', value: 'ADMIN_ESTABLECIMIENTO' },
        { label: 'Auditor', value: 'AUDITOR' }
      ];
    }
    return [{ label: 'Médico', value: 'MEDICO' }];
  });

  // resultado del alta
  passwordTemporal = signal<string | null>(null);
  passwordCopiado = signal(false);
  passwordDialogVisible = signal(false);

  ngOnInit(): void {
    this.cargar(0);
  }

  cargar(page = this.currentPage()): void {
    this.estado.set('loading');
    const filtros: UsuariosFiltros = {
      page, size: this.pageSize,
      q: this.busqueda() || undefined,
      rol: this.rolFiltro() || undefined,
      establecimiento: this.estabFiltro() || undefined
    };
    this.svc.listar(filtros).subscribe({
      next: res => {
        this.usuarios.set(res.items);
        this.totalElements.set(res.totalElements);
        this.currentPage.set(page);
        this.estado.set(res.items.length === 0 ? 'vacio' : 'ok');
      },
      error: () => {
        this.estado.set('error');
        this.errorMsg.set('No se pudo cargar la lista de usuarios.');
      }
    });
  }

  onPage(event: { first: number; rows: number }): void {
    this.cargar(Math.floor(event.first / event.rows));
  }

  aplicarFiltros(): void { this.cargar(0); }

  // ── estado ──────────────────────────────────────────────────────────────
  cambiarEstado(u: UsuarioResponse, habilitado: boolean): void {
    const accion = habilitado ? 'habilitar' : 'deshabilitar';
    this.confirm.confirm({
      header: `¿${habilitado ? 'Habilitar' : 'Deshabilitar'} usuario?`,
      message: `¿Desea ${accion} al usuario <strong>${u.username}</strong>?`,
      icon: habilitado ? 'pi pi-user-plus' : 'pi pi-user-minus',
      acceptLabel: habilitado ? 'Habilitar' : 'Deshabilitar',
      rejectLabel: 'Cancelar',
      acceptButtonProps: { severity: habilitado ? 'success' : 'danger' },
      accept: () => {
        this.svc.cambiarEstado(u.id, habilitado).subscribe({
          next: () => {
            u.habilitado = habilitado;
            this.toast.add({ severity: 'success', summary: 'Actualizado',
              detail: `Usuario ${u.username} ${habilitado ? 'habilitado' : 'deshabilitado'}` });
          },
          error: (err) => {
            const msg = err?.error?.detail ?? `No se pudo ${accion} el usuario`;
            this.toast.add({ severity: 'error', summary: 'Error', detail: msg });
          }
        });
      }
    });
  }

  // ── reset password ────────────────────────────────────────────────────────
  resetPassword(u: UsuarioResponse): void {
    this.confirm.confirm({
      header: 'Resetear contraseña',
      message: `Se generará una contraseña temporal para <strong>${u.username}</strong>. El usuario deberá cambiarla en el primer inicio de sesión.`,
      icon: 'pi pi-key',
      acceptLabel: 'Resetear',
      rejectLabel: 'Cancelar',
      acceptButtonProps: { severity: 'warn' },
      accept: () => {
        this.svc.resetPassword(u.id).subscribe({
          next: res => {
            this.passwordTemporal.set(res.passwordTemporal);
            this.passwordDialogVisible.set(true);
          },
          error: () => this.toast.add({ severity: 'error', summary: 'Error',
            detail: 'No se pudo resetear la contraseña' })
        });
      }
    });
  }

  copiarPassword(): void {
    navigator.clipboard?.writeText(this.passwordTemporal() ?? '').catch(() => {});
    this.passwordCopiado.set(true);
    setTimeout(() => this.passwordCopiado.set(false), 2500);
  }

  // ── registro ──────────────────────────────────────────────────────────────
  abrirRegistro(): void {
    this.paso.set(1);
    this.formDni.set(''); this.formCmp.set('');
    this.datosIdentidad.set(null); this.datosMedico.set(null);
    this.errorDni.set(''); this.errorCmp.set('');
    this.formEmail.set(''); this.formRol.set('MEDICO');
    this.formEstab.set(this.auth.perfil()?.establecimiento ?? '');
    this.formPassword.set('');
    this.guardando.set(false);
    this.dialogVisible.set(true);
  }

  validarDni(): void {
    const dni = this.formDni().trim();
    if (!/^\d{8}$/.test(dni)) { this.errorDni.set('DNI debe tener 8 dígitos'); return; }
    this.cargandoDni.set(true);
    this.errorDni.set('');
    this.svc.validarDni(dni).subscribe({
      next: d => { this.datosIdentidad.set(d); this.cargandoDni.set(false); },
      error: () => {
        this.errorDni.set('DNI no encontrado en RENIEC');
        this.datosIdentidad.set(null);
        this.cargandoDni.set(false);
      }
    });
  }

  validarCmp(): void {
    const cmp = this.formCmp().trim();
    if (!cmp) { this.errorCmp.set('Ingrese el número CMP'); return; }
    this.cargandoCmp.set(true);
    this.errorCmp.set('');
    this.svc.validarCmp(cmp).subscribe({
      next: m => { this.datosMedico.set(m); this.cargandoCmp.set(false); },
      error: () => {
        this.errorCmp.set('CMP no encontrado o no habilitado');
        this.datosMedico.set(null);
        this.cargandoCmp.set(false);
      }
    });
  }

  puedePasar2 = computed(() =>
    this.datosIdentidad() !== null
    && (this.formRol() !== 'MEDICO' || this.datosMedico() !== null));

  siguientePaso(): void { if (this.puedePasar2()) this.paso.set(2); }

  registrar(): void {
    const identidad = this.datosIdentidad();
    if (!identidad) return;
    this.guardando.set(true);
    const req: RegistroUsuarioRequest = {
      dni: identidad.dni,
      cmp: this.datosMedico()?.cmp,
      email: this.formEmail().trim(),
      rol: this.formRol(),
      codigoRenipress: this.formEstab() || undefined,
      password: this.formPassword()
    };
    this.svc.registrar(req).subscribe({
      next: res => {
        this.guardando.set(false);
        this.dialogVisible.set(false);
        this.toast.add({ severity: 'success', summary: 'Usuario creado',
          detail: `${res.nombreCompleto} registrado como ${res.rol}` });
        this.cargar(0);
      },
      error: err => {
        this.guardando.set(false);
        const msg = err?.error?.detail ?? 'No se pudo registrar el usuario';
        this.toast.add({ severity: 'error', summary: 'Error', detail: msg });
      }
    });
  }

  // ── etiquetas ─────────────────────────────────────────────────────────────
  rolSeverity(rol: string): 'success' | 'info' | 'warn' | 'danger' | 'secondary' {
    switch (rol) {
      case 'MEDICO': return 'info';
      case 'ADMIN_ESTABLECIMIENTO': return 'warn';
      case 'ADMIN_PLATAFORMA': return 'danger';
      case 'AUDITOR': return 'secondary';
      default: return 'secondary';
    }
  }
}
