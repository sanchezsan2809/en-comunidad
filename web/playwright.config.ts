import { defineConfig } from '@playwright/test'

const COMPUTADORA = { width: 1366, height: 768 }
const CELULAR = { width: 390, height: 844 }
const APARTE = ['sin-api.e2e.ts', 'primera-cuenta.e2e.ts', 'mantener.e2e.ts']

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
    // La clave de la primera cuenta es temporal: se cambia una sola vez, antes de las demás.
    { name: 'primera-cuenta', testMatch: 'primera-cuenta.e2e.ts' },
    { name: 'computadora', testIgnore: APARTE, dependencies: ['primera-cuenta'], use: { viewport: COMPUTADORA } },
    {
      name: 'celular',
      testIgnore: APARTE,
      dependencies: ['primera-cuenta'],
      use: { viewport: CELULAR, isMobile: true, hasTouch: true },
    },
    // Publica un recorrido, que cambia lo que ve todo el mundo: van después de las demás y de a una.
    {
      name: 'mantener',
      testMatch: 'mantener.e2e.ts',
      dependencies: ['computadora', 'celular'],
      use: { viewport: COMPUTADORA },
    },
    {
      name: 'mantener-celular',
      testMatch: 'mantener.e2e.ts',
      dependencies: ['mantener'],
      use: { viewport: CELULAR, isMobile: true, hasTouch: true },
    },
    // Detiene la API, así que espera a que terminen las demás.
    {
      name: 'sin-api',
      testMatch: 'sin-api.e2e.ts',
      dependencies: ['mantener-celular'],
      use: { viewport: CELULAR, isMobile: true, hasTouch: true },
    },
  ],
})
