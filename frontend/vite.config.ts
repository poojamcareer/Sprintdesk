import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    proxy: {
      // The browser talks only to :5173. Vite forwards /api to Spring Boot.
      // We run the backend on 8081 so it never clashes with your other project on 8080.
      '/api': 'http://localhost:8081',
      // The WebSocket for real-time updates. ws: true lets the upgrade request through.
      '/ws': { target: 'http://localhost:8081', ws: true },
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: './src/test/setup.ts',
    include: ['src/**/*.test.{ts,tsx}'],
  },
})