import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';
import { VitePWA } from 'vite-plugin-pwa';

const API_PROXY_TARGET =
  process.env.VITE_API_PROXY_TARGET ||
  process.env.VITE_API_URL ||
  'http://localhost:8080';

const gatewayProxy = (prefixes: string[]) => ({
  '/api': {
    target: API_PROXY_TARGET,
    changeOrigin: true,
    rewrite: (path: string) => path.replace(/^\/api/, ''),
  },
  ...Object.fromEntries(
    prefixes.map((p) => [
      p,
      {
        target: API_PROXY_TARGET,
        changeOrigin: true,
        bypass: (req: { headers?: { accept?: string } }) =>
          req.headers?.accept?.includes('text/html') ? '/index.html' : undefined,
      },
    ]),
  ),
});

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    react(),
    tailwindcss(),
    VitePWA({
      registerType: 'autoUpdate',
      includeAssets: ['icon.svg', 'favicon.svg', 'pwa-192x192.png', 'pwa-512x512.png'],
      manifest: {
        name: 'ZAQSA Hospital OS',
        short_name: 'ZAQSA OS',
        description: 'Hospital Operating System — Clinical, ERP, and Analytics Platform',
        theme_color: '#8c173c',
        background_color: '#ffffff',
        display: 'standalone',
        start_url: '/',
        icons: [
          {
            src: 'pwa-192x192.png',
            sizes: '192x192',
            type: 'image/png',
          },
          {
            src: 'pwa-512x512.png',
            sizes: '512x512',
            type: 'image/png',
          },
          {
            src: 'pwa-512x512.png',
            sizes: '512x512',
            type: 'image/png',
            purpose: 'maskable',
          },
        ],
      },
      workbox: {
        navigateFallback: '/index.html',
        navigateFallbackDenylist: [
          /^\/(api|auth|patients|appointments|slots|emr|ipd|billing|pharmacy|lab|radiology|inventory|hr|reports|ai|notifications|public)(\/|$)/,
        ],
      },
    }),
  ],
  server: {
    port: Number(process.env.PORT || 5173),
    proxy: gatewayProxy([
      '/auth',
      '/patients',
      '/appointments',
      '/slots',
      '/emr',
      '/ipd',
      '/billing',
      '/pharmacy',
      '/lab',
      '/radiology',
      '/inventory',
      '/hr',
      '/reports',
      '/ai',
      '/notifications',
      '/public',
    ]),
  },
});
