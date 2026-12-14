import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Start with: npm run dev  ->  http://localhost:5176
export default defineConfig({
  // On GitHub Pages the site lives under /JeevSetu-FullStack/ (set by the deploy workflow)
  base: process.env.VITE_BASE || '/',
  plugins: [react()],
  server: { port: 5176 },
  // Leaflet + React make one ~570 kB file; that is fine for this app
  build: { chunkSizeWarningLimit: 800 },
})
