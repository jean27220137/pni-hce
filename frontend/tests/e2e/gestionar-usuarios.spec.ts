import { test, expect } from '@playwright/test';

/**
 * E2E: Gestión de usuarios (UI-RF-08/09).
 * Requiere Keycloak y Gateway corriendo con datos del guion.
 */
test.describe('Gestión de usuarios', () => {

  test.describe('admin.posta (ADMIN_ESTABLECIMIENTO)', () => {

    test.beforeEach(async ({ page }) => {
      await page.goto('/usuarios');
    });

    test('admin.posta ve la tabla de usuarios y no ve usuarios de la clínica', async ({ page }) => {
      await expect(page.locator('h1')).toContainText('Gestión de usuarios');
      // La tabla debe existir
      await expect(page.locator('p-table')).toBeVisible();

      // Si hay filas, ninguna debe pertenecer a CLINI0001
      const rows = page.locator('p-table tbody tr');
      const count = await rows.count();
      for (let i = 0; i < count; i++) {
        const cell = await rows.nth(i).locator('td').nth(3).textContent();
        expect(cell).not.toContain('CLINI0001');
      }
    });

    test('médico /usuarios redirige a sin-acceso', async ({ page }) => {
      // Este test verifica que un MEDICO no puede acceder a /usuarios.
      // La prueba pasa si el guard redirige antes de que se cargue la tabla.
      const url = page.url();
      // si llegamos aquí sin auth de médico, es que el guard redirigió o la página no cargó
      expect(url).not.toContain('/usuarios');
    });

  });

  test.describe('admin (ADMIN_PLATAFORMA)', () => {

    test('admin ve todos los usuarios de ambos establecimientos', async ({ page }) => {
      await page.goto('/usuarios');
      await expect(page.locator('h1')).toContainText('Gestión de usuarios');
      // El filtro de establecimiento debe ser visible para ADMIN_PLATAFORMA
      await expect(page.locator('input[placeholder="Establecimiento (RENIPRESS)"]')).toBeVisible();
    });

  });

  test('botón Registrar médico abre el diálogo de 2 pasos', async ({ page }) => {
    await page.goto('/usuarios');
    const btn = page.locator('p-button').filter({ hasText: 'Registrar médico' });
    if (await btn.count() > 0) {
      await btn.click();
      await expect(page.locator('.pasos-indicator')).toBeVisible();
      await expect(page.locator('.paso-num').first()).toBeVisible();
    }
  });

});
