import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// The backend only allows the origins listed in app.cors.allowed-origins
// (http://localhost:3000 and http://localhost:5173), so the dev server must stay on 5173.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
  },
  // Unit tests (HOM-41): `npm test`. jsdom provides window, localStorage and the DOM for the React tests.
  test: {
    environment: 'jsdom',
    include: ['src/**/*.test.{js,jsx}'],
  },
})
