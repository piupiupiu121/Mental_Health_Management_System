import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    vue(),
    vueDevTools(),
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    host: '0.0.0.0',
    port: 5173,
    // 将 /api 请求代理到后端，避免跨域问题
    proxy: {
      '/api': {
        target: 'http://localhost:8081',
        changeOrigin: true,
        // SSE 有心跳保活；代理超时放宽到 10 分钟
        timeout: 900000,
        proxyTimeout: 900000,
      },
      // WebSocket（在线沟通 STOMP）代理到后端
      '/ws': {
        target: 'ws://localhost:8081',
        ws: true,
        changeOrigin: true,
        timeout: 300000,
      },
    },
  },
})

