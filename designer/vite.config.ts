import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  base: './',
  plugins: [react()],
  build: { chunkSizeWarningLimit: 1200, license: { fileName: 'licenses.md' } },
  test: { include: ['src/**/*.test.ts'] },
  server: {
    // runServer で起動したプラグインに接続する
    proxy: { '/api': 'http://127.0.0.1:8123' },
    fs: { allow: ['..'] },
  },
})
