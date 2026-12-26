import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// The UI runs on http://localhost:5173 during development and the Spring Boot backend on
// http://localhost:8080. The proxy forwards backend calls, so the browser only ever talks to
// one origin and no CORS configuration is needed.
const BACKEND_URL = process.env.BACKEND_URL ?? 'http://localhost:8080'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/actuator': BACKEND_URL,
      '/api': BACKEND_URL,
    },
  },
})
