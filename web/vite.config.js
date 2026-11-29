import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// En desarrollo, /ajedrez se reenvía al WildFly local para evitar CORS.
// Compilada, la web se sirve desde el mismo .war en /ajedrez/.
export default defineConfig(({ command }) => ({
  base: command === 'build' ? '/ajedrez/' : '/',
  plugins: [react()],
  server: {
    proxy: { '/ajedrez': 'http://localhost:8080' },
  },
}))
