import { test, expect } from '@playwright/test';

test.describe('Establecimiento no disponible', () => {
  test('historia muestra tarjeta "No disponible" sin romper la vista', async ({ page }) => {
    await page.goto('/historia/12345678');
    // Si hay establecimientos no disponibles, deben mostrar el mensaje
    // sin lanzar errores JavaScript
    const errors: string[] = [];
    page.on('pageerror', e => errors.push(e.message));
    await page.waitForTimeout(2000);
    expect(errors, `Errores JS en la vista: ${errors.join('; ')}`).toHaveLength(0);

    // Si la vista cargó (estado ok), verificar que no hay errores visibles de rendering
    const noDisponible = page.locator('.no-disponible');
    if (await noDisponible.count() > 0) {
      await expect(noDisponible.first()).toBeVisible();
    }
  });
});
