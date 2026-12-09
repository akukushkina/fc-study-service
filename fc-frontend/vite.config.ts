import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// In dev, the browser talks to Vite and Vite forwards /api to the right backend.
// This avoids CORS, because the browser only ever sees one origin.
// The study app needs two backends: study-service for sessions, deck-card-service for the deck list.
// Replace both targets with the api-gateway URL once the gateway exists.
//
// Port 5174 so this app can run next to the deck-card frontend (5173).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5174,
    proxy: {
      '/api/v1/sessions': {
        target: 'http://localhost:8082',
        changeOrigin: true,
      },
      '/api/v1/decks': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
});
