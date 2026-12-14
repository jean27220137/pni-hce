import { test as base, type BrowserContext, type Page } from '@playwright/test';
import { readFile, writeFile } from 'node:fs/promises';

export { expect } from '@playwright/test';

export async function guardarSesion(page: Page, archivo: string) {
  await page.context().storageState({ path: archivo });
  const values = await page.evaluate(() => Object.entries(sessionStorage));
  await writeFile(archivo + '.session', JSON.stringify({ origin: new URL(page.url()).origin, values }));
}

export async function restaurarSesion(context: BrowserContext, archivo: string) {
  const session: { origin: string; values: Array<[string, string]> } = JSON.parse(
    await readFile(archivo + '.session', 'utf-8')
  );
  await context.addInitScript(({ origin, values }) => {
    if (location.origin !== origin || sessionStorage.getItem('playwright-session-initialized')) return;
    for (const [key, value] of values) sessionStorage.setItem(key, value);
    sessionStorage.setItem('playwright-session-initialized', 'true');
  }, session);
}

export const test = base.extend({
  context: async ({ context, storageState }, use) => {
    if (typeof storageState === 'string') await restaurarSesion(context, storageState);
    await use(context);
  }
});
