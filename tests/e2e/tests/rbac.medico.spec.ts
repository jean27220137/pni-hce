import { test, expect } from '@playwright/test';

/**
 * RBAC desde la UI: un MEDICO NO debe ver la sección de Auditoría en el menú,
 * y si la escribe directo en la URL cae en /sin-acceso.
 */
test.describe('RBAC desde el frontend (MEDICO)', () => {

  test('menú del topbar NO muestra Auditoría', async ({ page }) => {
    await page.goto('/');
    // El menú del MEDICO tiene: Panel, Buscar, Establecimientos, Consentimiento
    await expect(page.getByRole('link', { name: /Panel/i })).toBeVisible();
    await expect(page.getByRole('link', { name: /Buscar Paciente/i })).toBeVisible();
    await expect(page.getByRole('link', { name: /Auditoría/i })).not.toBeVisible();
  });

  test('entrar manualmente a /auditoria redirige a /sin-acceso', async ({ page }) => {
    await page.goto('/auditoria');
    await expect(page).toHaveURL(/\/sin-acceso/);
    await expect(page.getByRole('heading', { name: /Sin permisos/i })).toBeVisible();
  });
});
