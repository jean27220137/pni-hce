import { test, expect } from './sesion';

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
    await expect(page.getByText('7***567', { exact: true })).toBeVisible();

    // Dos paneles de establecimiento (posta + clínica)
    const paneles = page.locator('.est-section');
    await expect(paneles).toHaveCount(2);

    // Ambos tienen badge de firma válida verde
    const firmasValidas = page.locator('.firma-badge.firma-valida');
    await expect(firmasValidas).toHaveCount(2);

    // Primer establecimiento → firmado por Dr. Pérez (posta)
    await expect(firmasValidas.filter({ hasText: /CMP\s*12345/i })).toContainText(/Juan.*P[eé]rez/i);
    await expect(firmasValidas.filter({ hasText: /CMP\s*67890/i })).toBeVisible();
  });

  test('muestra la vigencia del certificado en el tooltip', async ({ page }) => {
    await page.goto('/historia/71234567');
    const firma = page.locator('.firma-badge.firma-valida').filter({ hasText: /CMP\s*12345/i });
    await firma.hover({ timeout: 15000 });
    await expect(page.getByRole('tooltip')).toContainText(/Válido hasta/i);
  });
});
