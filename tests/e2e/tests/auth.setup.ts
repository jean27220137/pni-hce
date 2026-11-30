import { test as setup, expect } from '@playwright/test';
import { join } from 'path';

/**
 * Ejecuta el flujo de login OIDC real contra Keycloak y guarda el storage state
 * (localStorage con tokens angular-oauth2-oidc + cookies de sesión Keycloak) para
 * que cada proyecto de tests reutilice la sesión sin volver a loguearse.
 *
 * Patrón estándar de Playwright: https://playwright.dev/docs/auth
 */

const AUTH_DIR = join(__dirname, '..', '.auth');

async function login(page: any, usuario: string, password: string): Promise<void> {
  await page.goto('/');
  // Click en el botón de "Iniciar sesión" (pantalla de bienvenida sin sesión)
  await page.getByRole('button', { name: /Iniciar sesión/i }).first().click();

  // Keycloak nos lleva a su propia página de login
  await page.waitForURL(/realms\/pni-hce\/protocol\/openid-connect\/auth/, { timeout: 15000 });

  await page.locator('#username').fill(usuario);
  await page.locator('#password').fill(password);
  await page.locator('#kc-login').click();

  // Vuelve al portal; aparece el topbar con el nombre del usuario
  await page.waitForURL(/localhost:4200/, { timeout: 15000 });
  await expect(page.locator('.usuario-box')).toBeVisible({ timeout: 10000 });
}

setup('autenticar como MEDICO (dr.perez)', async ({ page }) => {
  await login(page, 'dr.perez', 'medico123');
  await page.context().storageState({ path: join(AUTH_DIR, 'medico.json') });
});

setup('autenticar como AUDITOR', async ({ page }) => {
  await login(page, 'auditor', 'auditor123');
  await page.context().storageState({ path: join(AUTH_DIR, 'auditor.json') });
});

setup('autenticar como ADMIN_PLATAFORMA', async ({ page }) => {
  await login(page, 'admin', 'admin123');
  await page.context().storageState({ path: join(AUTH_DIR, 'admin.json') });
});
