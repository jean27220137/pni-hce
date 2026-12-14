import { test as setup, expect } from '@playwright/test';
import { join } from 'path';
import { guardarSesion } from './sesion';

/**
 * Ejecuta el flujo de login OIDC real contra Keycloak y guarda el storage state
 * (sessionStorage con tokens angular-oauth2-oidc y cookies de Keycloak) para
 * que cada proyecto de tests reutilice la sesión sin volver a loguearse.
 *
 * Patrón estándar de Playwright: https://playwright.dev/docs/auth
 */

const AUTH_DIR = join(__dirname, '..', '.auth');

async function login(page: any, usuario: string, password: string): Promise<void> {
  // Navegar a cualquier ruta protegida dispara el redirect automático a Keycloak
  await page.goto('/dashboard');
  await page.waitForURL(/realms\/pni-hce\/protocol\/openid-connect\/auth/, { timeout: 15000 });

  await page.locator('#username').fill(usuario);
  await page.locator('#password').fill(password);
  await page.locator('#kc-login').click();

  // Keycloak redirige de vuelta al portal con el code → el callback obtiene el token
  await page.waitForURL(/localhost:4200/, { timeout: 15000 });
  await expect(page.locator('.usuario-box')).toBeVisible({ timeout: 15000 });
}

setup('autenticar como MEDICO (dr.perez)', async ({ page }) => {
  await login(page, 'dr.perez', 'medico123');
  await guardarSesion(page, join(AUTH_DIR, 'medico.json'));
});

setup('autenticar como AUDITOR', async ({ page }) => {
  await login(page, 'auditor', 'auditor123');
  await guardarSesion(page, join(AUTH_DIR, 'auditor.json'));
});

setup('autenticar como ADMIN_PLATAFORMA', async ({ page }) => {
  await login(page, 'admin', 'admin123');
  await guardarSesion(page, join(AUTH_DIR, 'admin.json'));
});

setup('autenticar como admin.posta, paciente.demo y dra.torres', async ({ browser }) => {
  for (const [usuario, password, archivo] of [
    ['admin.posta', 'admin123', 'admin-posta'],
    ['paciente.demo', 'paciente123', 'paciente'],
    ['dra.torres', 'medico123', 'medica-clinica']
  ]) {
    const context = await browser.newContext({ baseURL: 'http://localhost:4200' });
    try {
      const page = await context.newPage();
      await login(page, usuario, password);
      await guardarSesion(page, join(AUTH_DIR, archivo + '.json'));
    } finally {
      await context.close();
    }
  }
});
