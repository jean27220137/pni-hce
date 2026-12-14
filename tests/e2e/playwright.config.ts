import { defineConfig, devices } from '@playwright/test';
import { join } from 'path';

const AUTH_DIR = join(__dirname, '.auth');

export default defineConfig({
  testDir: './tests',
  fullyParallel: false,
  workers: 1, // Las pruebas comparten la base de datos y Redis.
  retries: 1,
  reporter: [['html'], ['list']],
  use: {
    baseURL: 'http://localhost:4200',
    trace: 'on-first-retry',
    screenshot: 'only-on-failure',
    video: 'retain-on-failure'
  },
  projects: [
    // 1. Setup: hace login UI contra Keycloak y guarda el storageState por rol
    {
      name: 'setup',
      testMatch: /auth\.setup\.ts/
    },

    // 2. Tests que requieren rol MEDICO (buscar paciente, historia, consentimiento)
    {
      name: 'medico',
      dependencies: ['setup'],
      use: {
        ...devices['Desktop Chrome'],
        storageState: join(AUTH_DIR, 'medico.json')
      },
      testMatch: /.*\.medico\.spec\.ts/
    },

    // 3. Tests que requieren rol AUDITOR (auditoría + export CSV)
    {
      name: 'auditor',
      dependencies: ['setup'],
      use: {
        ...devices['Desktop Chrome'],
        storageState: join(AUTH_DIR, 'auditor.json')
      },
      testMatch: /.*\.auditor\.spec\.ts/
    },

    // 4. Tests de RBAC: ADMIN_PLATAFORMA puede ver todo
    {
      name: 'admin',
      dependencies: ['setup'],
      use: {
        ...devices['Desktop Chrome'],
        storageState: join(AUTH_DIR, 'admin.json')
      },
      testMatch: /.*\.admin\.spec\.ts/
    },

    // 5. Tests ADMIN_ESTABLECIMIENTO (admin.posta)
    {
      name: 'admin-posta',
      dependencies: ['setup'],
      use: {
        ...devices['Desktop Chrome'],
        storageState: join(AUTH_DIR, 'admin-posta.json')
      },
      testMatch: /.*\.admin-posta\.spec\.ts/
    }
  ]
});
