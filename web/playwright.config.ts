import { defineConfig } from '@playwright/test'

const COMPUTADORA = { width: 1366, height: 768 }
const CELULAR = { width: 390, height: 844 }

/** Prueba la aplicación ya levantada con `docker compose up`. */
export default defineConfig({
  testDir: 'e2e',
  testMatch: '*.e2e.ts',
  forbidOnly: Boolean(process.env.CI),
  reporter: process.env.CI ? [['github'], ['list']] : 'list',
  use: {
    baseURL: 'http://localhost:8080',
    locale: 'es-AR',
    screenshot: 'only-on-failure',
    trace: 'retain-on-failure',
  },
  projects: [
    { name: 'computadora', testIgnore: 'sin-api.e2e.ts', use: { viewport: COMPUTADORA } },
    { name: 'celular', testIgnore: 'sin-api.e2e.ts', use: { viewport: CELULAR, isMobile: true, hasTouch: true } },
    // Detiene la API, así que espera a que terminen las demás.
    {
      name: 'sin-api',
      testMatch: 'sin-api.e2e.ts',
      dependencies: ['computadora', 'celular'],
      use: { viewport: CELULAR, isMobile: true, hasTouch: true },
    },
  ],
})
