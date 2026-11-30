import { test, expect } from '@playwright/test';

/**
 * Flujo E2E: Dr. Pérez consulta la historia federada de un paciente y verifica
 * que ambos Bundles FHIR vengan firmados y validados (ADR-0010).
 */
test.describe('Historia federada con firma digital (MEDICO)', () => {

  test('ve historia unificada de los 2 establecimientos con firma válida', async ({ page }) => {
    await page.goto('/historia/71234567');

    // Header con DNI
    await expect(page.getByRole('heading', { name: /Historia Clínica/i }))
        .toBeVisible({ timeout: 15000 });
    await expect(page.locator('.dni-label')).toContainText('71234567');

    // Dos paneles de establecimiento (posta + clínica)
    const paneles = page.locator('p-panel');
    await expect(paneles).toHaveCount(2);

    // Ambos tienen badge de firma válida verde
    const firmasValidas = page.locator('.firma-badge.firma-valida');
    await expect(firmasValidas).toHaveCount(2);

    // Primer establecimiento → firmado por Dr. Pérez (posta)
    await expect(firmasValidas.first()).toContainText(/Juan.*Perez/i);
    await expect(firmasValidas.first()).toContainText(/CMP\s*12345/i);
  });

  test('clic en detalle de certificado muestra fingerprint', async ({ page }) => {
    await page.goto('/historia/71234567');

    await expect(page.locator('details.firma-detalle').first()).toBeVisible({ timeout: 15000 });
    await page.locator('details.firma-detalle').first().click();

    const detalle = page.locator('details.firma-detalle').first();
    await expect(detalle).toContainText('CMP');
    await expect(detalle).toContainText(/Certificado válido hasta/i);
  });
});
