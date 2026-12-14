import { expect, restaurarSesion, test } from './sesion';
import { join } from 'path';

const estado = (rol: string) => join(__dirname, '..', '.auth', rol + '.json');
const origen = 'http://localhost:4200';
const apiHistoria = '/api/v1/pacientes/70111222/historia';

test('otorgar y revocar cambia el acceso a la historia en el momento', async ({ page, browser }) => {
  const contexto = await browser.newContext({ baseURL: origen, storageState: estado('admin-posta') });
  await restaurarSesion(contexto, estado('admin-posta'));
  const admin = await contexto.newPage();
  async function cambiarConsentimiento(revocar: boolean) {
    await admin.goto('/consentimiento');
    await admin.getByLabel('DNI del paciente').fill('70111222');
    const accion = revocar ? /Revocar consentimiento$/ : /Otorgar consentimiento$/;
    if (revocar) {
      await admin.locator('p-selectbutton').getByRole('button', { name: accion }).click();
    }
    await admin.locator('.form-actions').getByRole('button', { name: accion }).click();
    if (revocar) {
      await admin.getByRole('alertdialog').getByRole('button', { name: /Revocar$/ }).click();
    }
    await expect(admin.getByText(revocar ? /Consentimiento revocado correctamente/ : /Consentimiento otorgado correctamente/)).toBeVisible();
  }

  async function historiaEstado(status: number) {
    const respuesta = page.waitForResponse(r => new URL(r.url()).pathname === apiHistoria);
    await page.goto('/historia/70111222');
    expect((await respuesta).status()).toBe(status);
    if (status === 403) await expect(page.getByText('Consentimiento requerido', { exact: true })).toBeVisible();
  }

  try {
    await historiaEstado(403);
    await cambiarConsentimiento(false);
    await historiaEstado(200);
    await expect(page.getByRole('heading', { name: /San Juan Bautista/ })).toBeVisible();
    await cambiarConsentimiento(true);
    await historiaEstado(403);
  } finally {
    await contexto.close();
  }
});

test('el paciente y el auditor ven las consultas recién hechas por los dos médicos', async ({ page, browser }) => {
  const clinica = await browser.newContext({ baseURL: origen, storageState: estado('medica-clinica') });
  const paciente = await browser.newContext({ baseURL: origen, storageState: estado('paciente') });
  const auditor = await browser.newContext({ baseURL: origen, storageState: estado('auditor') });
  await restaurarSesion(auditor, estado('auditor'));
  await restaurarSesion(clinica, estado('medica-clinica'));
  await restaurarSesion(paciente, estado('paciente'));
  const corte = Date.now();
  try {
    for (const medico of [page, await clinica.newPage()]) {
      await medico.goto('/historia/71234567');
      await expect(medico.locator('.firma-badge.firma-valida')).toHaveCount(2);
    }
    const accesos = await paciente.newPage();
    await expect.poll(async () => {
      const consulta = accesos.waitForResponse(r => new URL(r.url()).pathname === '/api/v1/audit/mis-accesos');
      await accesos.goto('/mis-accesos');
      const resultado = await (await consulta).json();
      return new Set(resultado.items
        .filter((a: { creadoEn: string }) => Date.parse(a.creadoEn) >= corte)
        .map((a: { usuario: string }) => a.usuario));
    }).toEqual(new Set(['dr.perez', 'dra.torres']));
    await expect(accesos.getByRole('heading', { name: '¿Quién vio mi historia?' })).toBeVisible();
    await expect(accesos.getByRole('cell', { name: 'dr.perez', exact: true }).first()).toBeVisible();
    await expect(accesos.getByRole('cell', { name: 'dra.torres', exact: true }).first()).toBeVisible();
    const audit = await auditor.newPage();
    await audit.goto('/auditoria');
    for (const usuario of ['dr.perez', 'dra.torres']) {
      const filas = audit.getByRole('row').filter({
        has: audit.getByRole('cell', { name: usuario, exact: true })
      });
      const pacienteEnmascarado = audit.getByRole('cell', { name: '7***567', exact: true });
      await expect(filas.filter({ has: pacienteEnmascarado }).first()).toBeVisible();
    }
  } finally {
    await Promise.all([clinica.close(), paciente.close(), auditor.close()]);
  }
});
