import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

// changeOrigin makes the backend see localhost:8080, so the OAuth callback URL matches the one registered at GitHub
const backend = { target: 'http://localhost:8080', changeOrigin: true }

export default defineConfig({
  plugins: [react(), tailwindcss()],
  test: { environment: 'jsdom', restoreMocks: true, unstubGlobals: true },
  server: {
    port: 5173,
    strictPort: true,
    proxy: { '/api': backend, '/oauth2': backend },
  },
})
