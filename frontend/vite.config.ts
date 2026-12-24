import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    proxy: {
      // The browser talks only to :5173. Vite forwards /api to Spring Boot.
      // We run the backend on 8081 so it never clashes with your other project on 8080.
      '/api': 'http://localhost:8081',
    },
  },
})