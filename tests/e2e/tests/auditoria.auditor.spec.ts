import { test, expect } from './sesion';

/**
 * Flujo E2E: Auditor consulta la tabla de accesos, aplica filtros y exporta CSV.
 * Cumple el criterio de Ley 29733 (auditoría consultable).
 */
test.describe('Auditoría consultable (AUDITOR)', () => {

  test('ve la tabla con accesos registrados', async ({ page }) => {
    await page.goto('/auditoria');
    await expect(page.getByRole('heading', { name: /Auditoría/i })).toBeVisible();

    // La tabla PrimeNG se renderiza como <p-table>
    await expect(page.locator('p-table')).toBeVisible({ timeout: 10000 });
  });

  test('filtra por operación y por estado = Fallo', async ({ page }) => {
    await page.goto('/auditoria');

    await page.getByRole('combobox', { name: 'Todas' }).click();
    await page.getByRole('option', { name: /Consulta Historia/i }).click();

    // Estado: Fallo
    await page.getByRole('combobox', { name: 'Todos' }).click();
    await page.getByRole('option', { name: /^Fallo$/i }).click();

    const consulta = page.waitForResponse(r => {
      const url = new URL(r.url());
      return url.pathname === '/api/v1/audit/accesos'
        && url.searchParams.get('operacion') === 'CONSULTA_HISTORIA'
        && url.searchParams.get('exitoso') === 'false';
    });
    await page.getByRole('button', { name: /Filtrar/i }).click();
    expect((await consulta).ok()).toBe(true);

    // La tabla se recarga; aceptamos que esté vacía o con filas, solo que la tabla responda
    await expect(page.locator('p-table')).toBeVisible();
  });

  test('exportar CSV descarga un archivo', async ({ page }) => {
    await page.goto('/auditoria');
    // Esperar a que carguen datos o estado "sin accesos"
    await page.waitForTimeout(1500);

    const downloadPromise = page.waitForEvent('download', { timeout: 10000 }).catch(() => null);
    await page.getByRole('button', { name: /Exportar CSV/i }).click();

    // Si hay filas, se dispara la descarga; si no, aparece un toast "Sin datos"
    const download = await downloadPromise;
    if (download) {
      expect(download.suggestedFilename()).toMatch(/auditoria-pni-hce-\d{4}-\d{2}-\d{2}\.csv/);
    } else {
      await expect(page.locator('.p-toast-message-warn')).toContainText(/Sin datos/i);
    }
  });
});
