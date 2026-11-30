import { Component, HostBinding, signal, effect } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { ToastModule } from 'primeng/toast';
import { ConfirmDialogModule } from 'primeng/confirmdialog';

const STORAGE_KEY = 'pni-hce.dark-mode';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, ButtonModule, ToastModule, ConfirmDialogModule],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {
  darkMode = signal<boolean>(this.leerPreferencia());

  @HostBinding('class.app-dark') get appDark() { return this.darkMode(); }

  constructor() {
    effect(() => {
      const on = this.darkMode();
      document.documentElement.classList.toggle('app-dark', on);
      localStorage.setItem(STORAGE_KEY, on ? '1' : '0');
    });
  }

  toggleDark(): void {
    this.darkMode.set(!this.darkMode());
  }

  private leerPreferencia(): boolean {
    const guardado = localStorage.getItem(STORAGE_KEY);
    if (guardado !== null) return guardado === '1';
    return window.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false;
  }
}
