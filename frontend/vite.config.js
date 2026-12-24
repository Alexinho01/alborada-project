import { defineConfig } from 'vite'

export default defineConfig({
  server: {
    // Mismo origen para el navegador: así funcionan la cookie de sesión y la de CSRF
    proxy: { '/api': process.env.API_URL || 'http://localhost:8080' },
  },
})
