import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [react()],
  server: {
    // La web y la API comparten origen, igual que en producción: por eso la API no necesita CORS.
    proxy: { '/api': 'http://localhost:8080' },
  },
  test: {
    environment: 'jsdom',
    setupFiles: './src/preparar-pruebas.ts',
    restoreMocks: true,
    unstubGlobals: true,
  },
})
