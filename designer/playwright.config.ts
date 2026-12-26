import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: 'e2e',
  // 1 つのサーバーに保存した内容を共有するので、順に実行する
  workers: 1,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: 'http://127.0.0.1:8124',
    // ブラウザーは別に取得せず、インストール済みの Chrome を使う
    channel: 'chrome',
    locale: 'ja-JP',
    viewport: { width: 1600, height: 900 },
    trace: 'retain-on-failure',
  },
  webServer: {
    command: './gradlew :plugin:designerServer',
    cwd: '..',
    url: 'http://127.0.0.1:8125/token',
    timeout: 300_000,
    reuseExistingServer: false,
  },
})
