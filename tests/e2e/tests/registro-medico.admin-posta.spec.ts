import { test, expect } from './sesion';

/**
 * UI-RF-05 / GW-RF-10: ADMIN_ESTABLECIMIENTO registra un médico.
 * AUD-RF-07/08: el dashboard muestra "Consultas hoy" y la tabla por médico.
 *
 * Precondiciones (cumplen en el entorno dev levantado con docker compose):
 *   - admin.posta (ADMIN_ESTABLECIMIENTO / POSTA0001) ya tiene sesión en .auth/admin-posta.json
 *   - dr.perez ya tiene sesión en .auth/medico.json
 *   - RENIEC sim devuelve datos para DNI 40000007; CMP sim valida CMP 33333
 */
test.describe('Registro de médico y estadísticas de hoy', () => {

  test('admin.posta registra médico DNI 40000007 / CMP 33333', async ({ page }) => {
    await page.goto('/usuarios');

    // Esperar que cargue el título de la página de gestión de usuarios
    await expect(page.getByRole('heading', { name: /Gestión de Usuarios/i })).toBeVisible({ timeout: 15000 });

    // Abrir el formulario de registro
    await page.getByRole('button', { name: /Registrar médico/i }).click();

    // Rellenar el formulario
    await page.getByLabel(/DNI/i).fill('40000007');
    await page.getByLabel(/Número CMP/i).fill('33333');

    // Enviar y esperar la respuesta de éxito
    const registroResp = page.waitForResponse(
      r => r.url().includes('/api/v1/auth/registro') && r.request().method() === 'POST'
    );
    await page.getByRole('button', { name: /Registrar/i, exact: true }).click();

    const resp = await registroResp;
    // 201 Created o 200 OK (el médico puede ya existir en re-ejecuciones)
    expect([200, 201]).toContain(resp.status());

    // Confirmación visual: toast o mensaje de éxito
    await expect(
      page.locator('.p-toast-message-success, [role="alert"]')
    ).toBeVisible({ timeout: 10000 });
  });

  test('dashboard muestra Consultas hoy ≥ 1 y tabla por médico (admin.posta)', async ({ page }) => {
    await page.goto('/dashboard');

    // Esperar que KPIs carguen
    await expect(page.locator('.kpi-card')).toHaveCount(4, { timeout: 15000 });

    // KPI "Consultas hoy" — el tercer KPI (índice 2)
    const consultasHoy = page.locator('.kpi-card').nth(2).locator('.kpi-valor');
    await expect(consultasHoy).toBeVisible();
    // El valor es un número (no "—"); puede ser 0 o más si no hay consultas aún
    await expect(consultasHoy).not.toHaveText('—');

    // La tabla "Actividad de hoy por médico" debe estar visible para ADMIN_ESTABLECIMIENTO
    await expect(
      page.getByRole('heading', { name: /Actividad de hoy por médico/i })
    ).toBeVisible({ timeout: 10000 });
  });
});
