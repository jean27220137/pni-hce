import { test, expect } from '@playwright/test';

test.describe('Revocación de consentimiento', () => {
  test('muestra diálogo de confirmación antes de revocar', async ({ page }) => {
    await page.goto('/consentimiento');
    // Fill DNI
    await page.locator('input[placeholder="12345678"]').fill('12345678');
    // Select REVOKED
    await page.locator('p-selectbutton [data-value="REVOKED"]').click();
    // Click revoke
    await page.locator('p-button[severity="danger"] button').click();
    // Dialog should appear
    await expect(page.locator('.p-confirmdialog')).toBeVisible();
    // Cancel
    await page.locator('.p-confirmdialog button:has-text("Cancelar")').click();
    await expect(page.locator('.p-confirmdialog')).not.toBeVisible();
  });
});
