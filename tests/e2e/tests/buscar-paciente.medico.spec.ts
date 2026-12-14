import { test, expect } from './sesion';

/**
 * Flujo E2E: Dr. Pérez (MEDICO) busca a un paciente en el MPI y verifica
 * que la segunda consulta venga del caché Redis (MPI-RF-05).
 */
test.describe('Buscar paciente (MEDICO)', () => {

  test('usuario ve topbar con su rol tras login', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('.usuario-box')).toBeVisible();
    await expect(page.locator('.usuario-rol')).toContainText('MEDICO');
  });

  test('DNI inválido muestra aviso sin llamar al servidor', async ({ page }) => {
    await page.goto('/buscar');
    await page.locator('#dni').fill('1234');
    // El botón queda deshabilitado con DNI incompleto
    await expect(page.getByRole('button', { name: /Buscar$/i })).toBeDisabled();
    await expect(page.locator('.hint-error')).toContainText(/8 dígitos/);
  });

  test('busca DNI con historial, segunda consulta viene de caché', async ({ page }) => {
    await page.goto('/buscar');

    // La primera consulta puede encontrar una entrada creada en un ensayo anterior.
    await page.locator('#dni').fill('71234567');
    await page.getByRole('button', { name: /Buscar$/i }).click();

    await expect(page.locator('.resultados-header')).toBeVisible({ timeout: 10000 });
    await expect(page.locator('.est-card')).toHaveCount(2);

    // Segunda consulta → CACHE
    await page.getByRole('button', { name: /Limpiar/i }).click();
    await page.locator('#dni').fill('71234567');
    await page.getByRole('button', { name: /Buscar$/i }).click();

    await expect(page.locator('.fuente-badge')).toContainText(/caché/i, { timeout: 10000 });
  });

  test('DNI sin vinculos devuelve lista vacía', async ({ page }) => {
    await page.goto('/buscar');
    await page.locator('#dni').fill('60000001');
    await page.getByRole('button', { name: /Buscar$/i }).click();

    await expect(page.locator('.empty-state')).toBeVisible({ timeout: 10000 });
  });
});
