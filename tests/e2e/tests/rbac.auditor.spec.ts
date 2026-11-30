import { test, expect } from '@playwright/test';

/**
 * RBAC desde la UI: el AUDITOR NO puede acceder a buscar paciente ni a consentimiento.
 */
test.describe('RBAC desde el frontend (AUDITOR)', () => {

  test('menú del topbar muestra Auditoría pero NO Buscar Paciente', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('.usuario-rol')).toContainText('AUDITOR');
    await expect(page.getByRole('link', { name: /Auditoría/i })).toBeVisible();
    await expect(page.getByRole('link', { name: /Buscar Paciente/i })).not.toBeVisible();
    await expect(page.getByRole('link', { name: /Consentimiento/i })).not.toBeVisible();
  });

  test('entrar manualmente a /buscar redirige a /sin-acceso', async ({ page }) => {
    await page.goto('/buscar');
    await expect(page).toHaveURL(/\/sin-acceso/);
  });
});
