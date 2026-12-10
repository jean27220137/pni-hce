import { test, expect } from '@playwright/test';

/**
 * E2E: Flujo completo del médico
 * Prerequisito: docker compose up (stack local corriendo en localhost)
 */
test.describe('Flujo completo: médico consulta historia', () => {
  test.beforeEach(async ({ page }) => {
    // Simulamos autenticación guardando un token en localStorage (Keycloak dev)
    await page.goto('/');
  });

  test('página de búsqueda carga correctamente', async ({ page }) => {
    await page.goto('/buscar');
    await expect(page.locator('h1')).toContainText('Buscar');
  });

  test('buscar paciente con DNI inválido muestra error', async ({ page }) => {
    await page.goto('/buscar');
    const input = page.locator('input[placeholder="12345678"]');
    await input.fill('123');
    await page.locator('p-button[label="Buscar"] button').click();
    await expect(page.locator('.hint-error')).toBeVisible();
  });
});
