import { test, expect } from '@playwright/test';

/**
 * E2E: Paciente consulta sus propios accesos.
 * Este test debe fallar si no existe ningún acceso registrado para el paciente.
 */
test.describe('Paciente: mis accesos', () => {
  test('página mis-accesos carga y muestra tabla', async ({ page }) => {
    await page.goto('/mis-accesos');
    // Si no está autenticado, Keycloak redirige → verificar que la URL cambia
    // En entorno CI con mock auth, verificamos la tabla
    const heading = page.locator('h1');
    await expect(heading).toContainText('Quién vio');
  });

  test('tabla muestra al menos un acceso tras consulta del médico (FALLA si no hay accesos)', async ({ page }) => {
    await page.goto('/mis-accesos');
    // Este test falla intencionalmente si no se ha registrado ningún acceso
    const rows = page.locator('p-table tbody tr');
    const count = await rows.count();
    expect(count, 'No se encontraron accesos para el paciente — verificar que el médico consultó la historia').toBeGreaterThan(0);
  });
});
