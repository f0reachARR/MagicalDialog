import assert from 'node:assert/strict'
import { after, before, test } from 'node:test'
import { join } from './player.js'
import { HTTP_PORT, startServer } from './server.js'

let server
let player

before(async () => {
  server = await startServer(['web:', '  enabled: false', `  port: ${HTTP_PORT}`])
}, { timeout: 360_000 })

after(async () => {
  player?.leave()
  await server?.stop()
})

test('HTTP のポートを開かず、起動したときにパックを書き出す', async () => {
  await assert.rejects(fetch(`http://127.0.0.1:${HTTP_PORT}/`))
  assert.ok(server.log().includes(server.exportedHash()), 'SHA-1 がログに出ていない')
})

test('ダイアログが変わると、パックも書き直す', async () => {
  const before = server.exportedHash()
  // 絵の位置は、パックのフォントに入る
  server.editDialog('metro', ({ layers }) => { layers.at(-1).y -= 1 })
  const [after] = await server.ask('magicaldialog reload', /\b[0-9a-f]{40}\b/)
  assert.notEqual(after, before)
  assert.equal(server.exportedHash(), after)
})

test('統合版の画面は、HTTP サーバーなしで開く', async () => {
  player = await join(server, 'Alex')
  assert.ok(player.packs.some((pack) => Number(pack.size) === server.bedrockPackSize()), 'プラグインのパックが届いていない')
  assert.match((await player.open('shop')).title, /Shop$/)
})

test('ログに例外が出ていない', () => {
  assert.doesNotMatch(server.log(), /Exception|\bat me\.f0reach/)
})
