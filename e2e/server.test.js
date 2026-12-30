import assert from 'node:assert/strict'
import { after, before, test } from 'node:test'
import { join } from './player.js'
import { startServer } from './server.js'

// 押した要素の番号は、dialogs/*.json で押せる要素を並べた順
const SHOP = { sword: 0, shield: 1, vip: 2, next: 3 }
const CONFIRM = { yes: 0, no: 1 }

// examples/shop の画面。押せる要素の後ろに、動的テキストが並ぶ
const DEMO = { card: (i) => i, buy: (i) => 8 + i, back: 16, next: 17 }
const demo = ({ texts, images }) => ({
  balance: texts[19], names: texts.slice(20, 28).filter(Boolean), page: texts[37], images,
})
const DEMO_CONFIRM = { yes: 0, no: 1 }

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
  assert.deepEqual(dialogs.map((d) => [d.id, d.loaded]), [
    ['confirm', true], ['demo-confirm', true], ['demo-shop', true], ['metro', true], ['shop', true],
  ])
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

test('他のプラグインが作った画面に、開くたびの値と画像が入る', async () => {
  const first = demo(await player.open('demo-shop'))
  assert.equal(first.balance, '100 coins')
  assert.deepEqual([first.names.length, first.names[0], first.page, first.images.length], [8, 'Ruby', '1 / 2', 8])
  assert.equal(new Set(first.images).size, 8)
  player.press(DEMO.next)
  const second = demo(await player.show())
  assert.deepEqual([second.names, second.page, second.images.length], [
    ['Aquamarine', 'Zircon', 'Sapphire', 'Tanzanite'], '2 / 2', 4])
})

test('押した商品がプラグインに届き、同じページのまま新しい値で描き直される', async () => {
  const bought = server.ask('list', /Alex bought zircon/)
  player.press(DEMO.buy(1))
  await bought
  const after = demo(await player.show())
  assert.deepEqual([after.balance, after.page], ['50 coins', '2 / 2'])
  // 買えなくなった商品のボタンは、隠れていて押せない
  const log = server.log().length
  player.press(DEMO.buy(2))
  assert.equal(demo(await player.open('demo-shop', 'page-gems=2')).page, '2 / 2')
  assert.doesNotMatch(server.log().slice(log), /bought/)
})

test('後から終わる処理の結果も画面に出て、元のページに戻れる', async () => {
  player.press(DEMO.card(0))
  const confirm = await player.show()
  assert.ok(confirm.texts.includes('Buy Aquamarine for 45?') && confirm.texts.includes('You have 50 coins'), confirm.texts.join())
  player.press(DEMO_CONFIRM.yes)
  // 押した直後の古い画面は出さず、処理が終わってから 1 回だけ出す
  assert.ok((await player.show()).texts.includes('You have 5 coins'))
  await player.nothingMore()
  player.press(DEMO_CONFIRM.no)
  const shop = demo(await player.show())
  assert.deepEqual([shop.balance, shop.page], ['5 coins', '2 / 2'])
})

test('後から終わる処理が失敗して閉じると、画面は出ない', async () => {
  // 残高が足りない
  await player.open('demo-confirm', 'gem=emerald name=Emerald price=80')
  player.press(DEMO_CONFIRM.yes)
  await player.told(/You cannot afford this/)
  await player.nothingMore()
})

test('続けて開いても、画面を重ねず最後のものだけを出す', async () => {
  await player.open('shop', 'page=1')
  server.run('magicaldialog open shop Alex page=2')
  assert.equal((await player.open('shop', 'page=3')).texts.at(-1), 'Alex page 3')
  await player.nothingMore()
})

test('プラグインの画面を保存すると、保存した見た目に同じ処理が付く', async () => {
  const response = await server.api('GET', 'api/dialogs/demo-confirm')
  const design = await response.json()
  assert.equal(response.headers.get('Dialog-Version'), '')
  design.elements.find((e) => e.id === 'question').text = 'Really buy {arg:name}?'
  const baked = { l0: design.images['panel.png'] }
  assert.equal((await server.api('PUT', 'api/dialogs/demo-confirm', { design, baked })).status, 200)
  const { texts } = await player.open('demo-confirm', 'name=Jade')
  assert.ok(texts.includes('Really buy Jade?') && texts.includes('You have 5 coins'), texts.join())
})

test('デザイナーから保存した内容が、すぐ反映される', async () => {
  const design = await (await server.api('GET', 'api/dialogs/confirm')).json()
  design.elements.find((e) => e.id === 'text').text = 'New {arg:item}'
  assert.equal((await server.api('PUT', 'api/dialogs/confirm', { design, baked: {} })).status, 200)
  assert.equal((await player.open('confirm', 'item=bow')).texts.at(-1), 'New bow')
})

test('配っているものと同じパックを、ファイルに書き出せる', async () => {
  const [hash] = await server.ask('magicaldialog export', /\b[0-9a-f]{40}\b/)
  assert.equal(server.exportedHash(), hash)
  assert.equal((await server.api('GET', `pack/${hash}.zip`)).status, 200)
})

test('コマンドが開いた別の画面に、元の画面を重ねない', async () => {
  const design = await (await server.api('GET', 'api/dialogs/confirm')).json()
  const command = 'dialog show Alex {type:"minecraft:notice",title:"Foreign"}'
  design.elements.find((e) => e.action?.type === 'command').action = { type: 'command', value: command, close: false }
  assert.equal((await server.api('PUT', 'api/dialogs/confirm', { design, baked: {} })).status, 200)
  await server.ask('op Alex', /Made Alex a server operator/)
  await player.open('confirm', 'item=bow')
  player.press(CONFIRM.yes)
  assert.match((await player.show()).title, /Foreign/)
  await player.nothingMore()
})

test('ログに例外が出ていない', () => {
  assert.doesNotMatch(server.log(), /Exception|\[MagicalDialog\] .*(WARN|ERROR)|(WARN|ERROR)\]: \[MagicalDialog\]/)
})
