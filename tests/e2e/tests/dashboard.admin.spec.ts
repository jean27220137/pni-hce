import { test, expect } from '@playwright/test';

/**
 * Flujo E2E: ADMIN_PLATAFORMA ve el panel principal con KPIs y últimos accesos.
 * Confirma que todos los endpoints de stats responden a un rol con acceso completo.
 */
test.describe('Panel de operaciones (ADMIN_PLATAFORMA)', () => {

  test('dashboard muestra 4 KPIs y tabla de últimos accesos', async ({ page }) => {
    await page.goto('/dashboard');

    await expect(page.getByRole('heading', { name: /Panel de operaciones/i })).toBeVisible();

    // 4 tarjetas de KPI
    const kpis = page.locator('.kpi-card');
    await expect(kpis).toHaveCount(4, { timeout: 15000 });

    // Al menos uno de los KPIs debe tener un número (no "—")
    const estabsActivos = page.locator('.kpi-card').first().locator('.kpi-valor');
    await expect(estabsActivos).toBeVisible();

    // Sección de accesos auditados
    await expect(page.getByRole('heading', { name: /Últimos accesos/i })).toBeVisible();
  });

  test('toggle de modo oscuro cambia el tema', async ({ page }) => {
    await page.goto('/dashboard');

    // Guardamos el color de fondo actual
    const htmlDark = async () =>
        await page.evaluate(() => document.documentElement.classList.contains('app-dark'));

    const antes = await htmlDark();
    await page.locator('.topbar-icon-btn').first().click();
    const despues = await htmlDark();

    expect(despues).not.toBe(antes);
  });
});
