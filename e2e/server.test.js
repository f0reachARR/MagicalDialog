import assert from 'node:assert/strict'
import { after, before, test } from 'node:test'
import { join } from './player.js'
import { startServer } from './server.js'

// 押した要素の番号は、dialogs/*.json で押せる要素を並べた順
const SHOP = { sword: 0, shield: 1, vip: 2, next: 3 }
const CONFIRM = { yes: 0, no: 1 }

let server
let player

before(async () => {
  server = await startServer()
  player = await join(server, 'Alex')
}, { timeout: 360_000 })

after(async () => {
  player?.leave()
  await server?.stop()
})

test('すべてのダイアログを読み込み、統合版のパックを配る', async () => {
  const dialogs = await (await server.api('GET', 'api/dialogs')).json()
  assert.deepEqual(dialogs.map((d) => [d.id, d.loaded]), [['confirm', true], ['metro', true], ['shop', true]])
  // Geyser 自身のパックも届くので、書き出されたファイルの大きさで見分ける
  assert.ok(player.packs.some((pack) => Number(pack.size) === server.bedrockPackSize()), 'プラグインのパックが届いていない')
})

test('押した商品の値が確認画面に渡り、コマンドに入る', async () => {
  const shop = await player.open('shop')
  assert.match(shop.title, /^(§.)+Shop$/)
  player.press(SHOP.shield)
  const confirm = await player.show()
  assert.match(confirm.title, /Confirm$/)
  assert.equal(confirm.texts.at(-1), 'shield: 80')
  const bought = server.ask('list', /\* Alex buys shield for 80/)
  player.press(CONFIRM.yes)
  await bought
})

test('渡した値は、次の画面へ引き継がれる', async () => {
  const first = await player.open('shop', 'page=1')
  assert.equal(first.texts.at(-1), 'Alex page 1')
  player.press(SHOP.next)
  assert.equal((await player.show()).texts.at(-1), 'Alex page 2')
  player.press(SHOP.sword)
  await player.show()
  player.press(CONFIRM.no)
  assert.equal((await player.show()).texts.at(-1), 'Alex page 2')
})

test('見えない要素は内容を送らず、押しても実行しない', async () => {
  const shop = await player.open('shop')
  assert.deepEqual(shop.texts, ['sword', '§6Shield', '', 'next', 'Alex page '])
  player.press(SHOP.vip)
  // 後から送った操作が処理された時点で、前の操作の結果も出ている
  const { texts } = await player.open('shop', 'page=9')
  assert.equal(texts.at(-1), 'Alex page 9')
  assert.doesNotMatch(server.log(), /got a secret/)
})

test('デザイナーから保存した内容が、すぐ反映される', async () => {
  const design = await (await server.api('GET', 'api/dialogs/confirm')).json()
  design.elements.find((e) => e.id === 'text').text = 'New {arg:item}'
  assert.equal((await server.api('PUT', 'api/dialogs/confirm', { design, baked: {} })).status, 200)
  assert.equal((await player.open('confirm', 'item=bow')).texts.at(-1), 'New bow')
})

test('ログに例外が出ていない', () => {
  assert.doesNotMatch(server.log(), /Exception|\[MagicalDialog\] .*(WARN|ERROR)|(WARN|ERROR)\]: \[MagicalDialog\]/)
})
