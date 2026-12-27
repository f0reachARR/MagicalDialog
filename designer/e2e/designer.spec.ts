import { expect, test, type Page } from '@playwright/test'
import { execFileSync } from 'node:child_process'
import { readFileSync } from 'node:fs'

const FONT = 'node_modules/@fontsource/dotgothic16/files/dotgothic16-latin-400-normal.woff2'
// 1x1 の PNG
const IMAGE = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==', 'base64')

const token = async (page: Page) => (await page.request.get('http://127.0.0.1:8125/token')).text()
const visit = async (page: Page) => page.goto(`/#token=${await token(page)}`)
const expire = (page: Page) => page.evaluate(() => sessionStorage.setItem('token', 'expired'))
const button = (page: Page, name: string) => page.getByRole('button', { name, exact: true })
const height = (page: Page) => page.getByRole('textbox', { name: '高さ', exact: true })
const notice = (page: Page, text: string) => page.getByRole('alert').filter({ hasText: text }).last()

async function create(page: Page, source: '見本から作成' | '空で作成', id: string) {
  await button(page, source).first().click()
  const form = page.getByRole('dialog')
  await form.getByRole('textbox').fill(id)
  await button(page, '作成').click()
  await expect(form).toBeHidden()
}

async function save(page: Page) {
  await button(page, '保存').click()
  await expect(button(page, '保存済み')).toBeVisible()
}

/** サーバーが検証とパックの生成を終え、開ける状態になっているか。 */
async function loaded(page: Page, id: string) {
  const headers = { Authorization: `Bearer ${await token(page)}` }
  const list = await (await page.request.get('/api/dialogs', { headers })).json()
  return list.find((d: { id: string }) => d.id === id)?.loaded
}

test.beforeEach(async ({ page }) => {
  const headers = { Authorization: `Bearer ${await token(page)}` }
  for (const { id } of await (await page.request.get('/api/dialogs', { headers })).json()) {
    await page.request.delete(`/api/dialogs/${id}`, { headers })
  }
  // どの操作でも、画面が例外で落ちないこと
  page.on('pageerror', (error) => { throw error })
  await visit(page)
  await expect(page).toHaveURL('/')
})

test('見本を保存して、読み直せる', async ({ page }) => {
  await create(page, '見本から作成', 'sample')
  await save(page)
  expect(await loaded(page, 'sample')).toBe(true)
  await page.reload()
  await button(page, 'sample サーバーメニュー').click()
  await expect(button(page, '保存済み')).toBeVisible()
  await button(page, 'ゲームで見る').click()
  await expect(notice(page, 'Steve の画面に表示しました')).toBeVisible()
})

test('追加できる部品は、どれも初期値のまま保存できる', async ({ page }) => {
  await create(page, '空で作成', 'parts')
  await button(page, '入力欄を追加').click()
  await button(page, 'ボタンを追加').click()
  await expect(page.getByText('統合版ではグラフィックを出せません')).toHaveCount(2)
  for (const name of ['パネル', 'テキスト', 'ボタン', '動的テキスト', 'スキンの立体', '差し替える画像', 'クリック領域']) await button(page, name).click()
  await save(page)
  expect(await loaded(page, 'parts')).toBe(true)
})

test('一覧に入れた要素を、枠の数だけ並べて保存できる', async ({ page }) => {
  await create(page, '空で作成', 'list')
  await button(page, '一覧を追加').click()
  await page.getByRole('textbox', { name: '名前', exact: true }).fill('gems')
  for (const name of ['ボタン', '差し替える画像']) {
    await button(page, name).click()
    await page.getByRole('combobox', { name: '一覧の枠ごとに繰り返す' }).click()
    await page.getByRole('option', { name: 'gems' }).click()
  }
  await save(page)
  expect(await loaded(page, 'list')).toBe(true)
  const headers = { Authorization: `Bearer ${await token(page)}` }
  const design = await (await page.request.get('/api/dialogs/list', { headers })).json()
  expect(design.lists).toEqual([{ key: 'gems', columns: 2, rows: 2, dx: 60, dy: 45 }])
  expect(design.elements.map((e: { list: string }) => e.list)).toEqual(['gems', 'gems'])
  expect(design.layers).toMatchObject([{ element: design.elements[0].id }])
})

test('数値は打ち終わるまで補正しない', async ({ page }) => {
  await create(page, '空で作成', 'number')
  await height(page).fill('')
  await height(page).pressSequentially('300')
  await expect(height(page)).toHaveValue('300')
  await height(page).blur()
  await expect(height(page)).toHaveValue('296')
})

test('リンクが切れても、発行し直せば編集を続けられる', async ({ page, context }) => {
  await create(page, '空で作成', 'expired')
  await expire(page)
  await button(page, '保存').click()
  await expect(notice(page, 'リンクの有効期限が切れています')).toBeVisible()
  await visit(page)
  await save(page)

  await button(page, 'パネル').click()
  await expire(page)
  const other = await context.newPage()
  await visit(other)
  await save(page)
})

test('別の画面での変更を、確認なしに上書きしない', async ({ page, context }) => {
  await create(page, '空で作成', 'conflict')
  await save(page)
  const other = await context.newPage()
  await visit(other)
  await other.getByRole('button', { name: /^conflict/ }).click()
  await button(other, 'パネル').click()
  await save(other)

  await button(page, 'テキスト').click()
  await button(page, '保存').click()
  await expect(page.getByRole('dialog', { name: '別の画面で変更されています' })).toBeVisible()
  await button(page, '保存しない').click()
  await button(page, '保存').click()
  await button(page, '上書きする').click()
  await expect(notice(page, '保存しました')).toBeVisible()
  await expect(button(page, '保存済み')).toBeVisible()
})

test('保存できない理由を、要素の名前で示す', async ({ page }) => {
  await create(page, '空で作成', 'invalid')
  await button(page, '動的テキスト').click()
  await page.getByRole('textbox', { name: '名前' }).fill('残高')
  await page.getByRole('textbox', { name: '内容' }).fill('§a100')
  await button(page, '保存').click()
  await expect(notice(page, '§ は使えません')).toContainText('「残高」')
})

test('画像とフォントは、別のダイアログに貼っても残る', async ({ page }) => {
  await create(page, '空で作成', 'source')
  const image = { name: 'dot.png', mimeType: 'image/png', buffer: IMAGE }
  // 同じファイルを続けて選べること
  for (const count of [1, 2]) {
    await page.locator('header input[type=file]').setInputFiles(image)
    await expect(button(page, 'dot.png')).toHaveCount(count)
  }
  await page.keyboard.press('Control+c')
  await save(page)
  await create(page, '空で作成', 'target')
  await page.keyboard.press('Control+v')
  await save(page)

  // 内蔵と同じ名前のフォント
  await button(page, 'テキスト').click()
  await page.locator('aside input[type=file]').setInputFiles({
    name: 'DotGothic16.woff2', mimeType: 'font/woff2', buffer: readFileSync(FONT),
  })
  await expect(page.getByRole('combobox', { name: 'フォント' }).or(page.getByRole('textbox', { name: 'フォント' })))
    .toHaveValue('DotGothic16 (2)')
  await save(page)
  const headers = { Authorization: `Bearer ${await token(page)}` }
  const design = await (await page.request.get('/api/dialogs/target', { headers })).json()
  expect(Object.keys(design.images)).toHaveLength(1)
  expect(Object.keys(design.fonts)).toEqual(['DotGothic16 (2)'])
})

test('コマを縦に並べた画像を、ホバー中だけ動かせる', async ({ page }, info) => {
  execFileSync('python3', ['-c', MOVING, info.outputPath('art')])
  await create(page, '空で作成', 'moving')
  await button(page, 'クリック領域').click()
  await page.locator('header input[type=file]').setInputFiles(info.outputPath('art/strip.png'))
  await page.getByRole('textbox', { name: 'コマ数', exact: true }).fill('3')
  await expect(page.getByText('今は最初のコマで止まります')).toBeVisible()
  // 1 コマの比率（160x120）になる
  await expect(page.getByRole('textbox', { name: '幅', exact: true })).toHaveValue('128')
  await expect(height(page)).toHaveValue('96')
  const looks = async () => {
    const seen = new Set<string>()
    for (let i = 0; i < 12; i++) {
      seen.add(await page.locator('canvas').first().evaluate((c: HTMLCanvasElement) => c.toDataURL()))
      await page.waitForTimeout(60)
    }
    return seen.size
  }
  expect(await looks()).toBe(1)
  await page.getByRole('combobox', { name: 'カーソルが乗ったときだけ表示' }).click()
  await page.getByRole('option', { name: 'クリック領域' }).click()
  await expect(page.getByText('今は最初のコマで止まります')).toBeHidden()
  expect(await looks()).toBe(3)
  await page.getByRole('combobox', { name: '1 秒あたりのコマ数' }).click()
  await page.getByRole('option', { name: '5', exact: true }).click()
  await save(page)
  expect(await loaded(page, 'moving')).toBe(true)
  const headers = { Authorization: `Bearer ${await token(page)}` }
  const design = await (await page.request.get('/api/dialogs/moving', { headers })).json()
  expect(design.layers).toEqual([expect.objectContaining({ frames: 3, frameTicks: 4 })])

  // 手で決めた幅は、コマ数を変えても残る
  const frames = page.getByRole('textbox', { name: 'コマ数', exact: true })
  const width = page.getByRole('textbox', { name: '幅', exact: true })
  await width.fill('64')
  await frames.fill('6')
  await expect(height(page)).toHaveValue('24')
  await frames.fill('3')
  await expect(width).toHaveValue('64')
  await expect(height(page)).toHaveValue('48')
  // 同じ並びの画像ならコマ数を保ち、静止画に差し替えたら 1 に戻す
  const replace = (file: string) => page.locator('aside input[type=file]').setInputFiles(info.outputPath(file))
  await replace('art/strip.png')
  await expect(frames).toHaveValue('3')
  await replace('art/bg.png')
  await expect(frames).toHaveValue('1')
  await frames.fill('64')
  await height(page).fill('200')
  await expect(page.getByText('大きすぎて保存できません')).toBeVisible()
})

test('スキンの立体を出し、同じスキンは 1 枚にまとめて保存できる', async ({ page }, info) => {
  execFileSync('python3', ['-c', SKINS, info.outputPath('art')])
  await create(page, '空で作成', 'figure')
  await button(page, 'スキンの立体').click()
  const look = () => page.locator('canvas').first().evaluate((c: HTMLCanvasElement) => c.toDataURL())
  const [viewer] = [await look()]
  await page.waitForTimeout(200)
  expect(await look()).toBe(viewer)
  const choose = (file: string) => page.locator('aside input[type=file]').setInputFiles(info.outputPath(file))
  await choose('art/wrong.png')
  await expect(notice(page, 'スキンではありません')).toBeVisible()
  await choose('art/old.png')
  await expect(button(page, 'スキンの画像を差し替える')).toBeVisible()
  await expect.poll(look).not.toBe(viewer)
  // 描いた色が実際に出ている（頭は赤、胴は緑）
  const colors = await page.locator('canvas').first().evaluate((c: HTMLCanvasElement) => {
    const data = c.getContext('2d')!.getImageData(0, 0, c.width, c.height).data
    const seen = { red: 0, green: 0 }
    for (let i = 0; i < data.length; i += 4) {
      if (data[i] > 100 && data[i + 1] < 40) seen.red++
      if (data[i + 1] > 60 && data[i] < 40 && data[i + 2] < 40) seen.green++
    }
    return seen
  })
  expect(colors.red).toBeGreaterThan(100)
  expect(colors.green).toBeGreaterThan(100)
  await page.getByRole('checkbox', { name: '回す' }).check()
  const before = await look()
  await expect.poll(look).not.toBe(before)
  await page.keyboard.press('Escape')
  await button(page, 'スキンの立体').last().click()
  await page.keyboard.press('Control+c')
  await page.keyboard.press('Control+v')
  await save(page)
  expect(await loaded(page, 'figure')).toBe(true)
  const headers = { Authorization: `Bearer ${await token(page)}` }
  const design = await (await page.request.get('/api/dialogs/figure', { headers })).json()
  expect(design.elements.map((e: { skin: string; spin: boolean }) => [e.skin, e.spin])).toEqual([['s0', true], ['s0', true]])
})

test('開く先のダイアログに値を渡せる', async ({ page }) => {
  await create(page, '空で作成', 'shop')
  await button(page, 'クリック領域').click()
  await page.getByRole('combobox', { name: '動作', exact: true }).click()
  await page.getByRole('option', { name: '別のダイアログを開く' }).click()
  await page.getByRole('combobox', { name: 'ダイアログ', exact: true }).fill('confirm')
  await page.getByRole('textbox', { name: '渡す値' }).pressSequentially('item=sword\nprice={arg:base}\n書きかけ')
  await save(page)
  const headers = { Authorization: `Bearer ${await token(page)}` }
  const design = await (await page.request.get('/api/dialogs/shop', { headers })).json()
  expect(design.elements[0].action.args).toEqual({ item: 'sword', price: '{arg:base}' })
  await page.getByRole('textbox', { name: '渡す値' }).fill('日本語=1')
  await button(page, '保存').click()
  await expect(notice(page, '渡す値の名前には')).toContainText('「クリック領域」')
})

/** 古い配置のスキンと、スキンではない画像 */
const SKINS = `
import sys
from pathlib import Path
from PIL import Image
out = Path(sys.argv[1])
out.mkdir(parents=True)
skin = Image.new('RGBA', (64, 32), 'blue')
skin.paste('red', (0, 0, 32, 16))
skin.paste('lime', (16, 16, 40, 32))
skin.save(out / 'old.png')
skin.resize((50, 50)).save(out / 'wrong.png')
`

/** 3 コマの、動く絵が付いたダイアログ */
const MOVING = `
import json, sys
from pathlib import Path
from PIL import Image, ImageDraw
out = Path(sys.argv[1])
out.mkdir(parents=True)
Image.new('RGBA', (800, 428), '#234').save(out / 'bg.png')
strip = Image.new('RGBA', (160, 360))
for i, color in enumerate(('red', 'lime', 'blue')):
    ImageDraw.Draw(strip).ellipse((10 + i * 20, i * 120 + 10, 90 + i * 20, i * 120 + 100), color)
strip.save(out / 'strip.png')
image = {'type': 'image', 'x': 0, 'y': 0}
elements = [{**image, 'id': 'bg', 'src': 'bg.png', 'action': {'type': 'close'}},
            {**image, 'id': 'move', 'src': 'strip.png', 'x': 20, 'y': 20, 'frames': 3, 'frameTicks': 4, 'hoverOf': 'bg'}]
json.dump({'id': 'metro', 'title': 'Server Metro', 'width': 200, 'height': 107, 'elements': elements},
          open(out / 'metro.json', 'w'))
`

for (const kind of ['見本', '動く絵'])
test(`AI 用のスクリプトで作ったものを、デザイナーで保存しても絵が変わらない（${kind}）`, async ({ page }, info) => {
  const skill = '../skills/magicaldialog-ui'
  const script = kind === '見本' ? [`${skill}/examples/metro/draw.py`] : ['-c', MOVING]
  execFileSync('python3', [...script, info.outputPath('art')])
  execFileSync('python3', [`${skill}/scripts/dialog.py`, 'build', info.outputPath('art/metro.json'), '--out', info.outputPath()])
  const built = info.outputPath('metro')
  const design = JSON.parse(readFileSync(`${built}/design.json`, 'utf8'))
  const baked = Object.fromEntries(design.layers.map(({ key }: { key: string }) => [
    key, `data:image/png;base64,${readFileSync(`${built}/baked/${key}.png`, 'base64')}`,
  ]))
  const headers = { Authorization: `Bearer ${await token(page)}` }
  // 本物の API に渡すので、サーバーの検証とパックの生成も通る
  expect((await page.request.put('/api/dialogs/metro', { headers, data: { design, baked } })).status()).toBe(200)
  // Blob で送られる本文は Playwright から読めないので、送る前に控える
  const sent: { design: { layers: unknown }; baked: Record<string, string> }[] = []
  await page.exposeFunction('keep', (body: string) => { sent.push(JSON.parse(body)) })
  await page.addInitScript(() => {
    const send = window.fetch
    window.fetch = async (url, init) => {
      if (init?.method === 'PUT') await (window as never as { keep(s: string): void }).keep(await (init.body as Blob).text())
      return send(url, init)
    }
  })
  await page.reload()
  await button(page, 'metro Server Metro').click()
  await page.getByRole('textbox', { name: '表示名', exact: true }).fill('Changed')
  await save(page)
  const [saved] = sent
  expect(saved.design.layers).toEqual(design.layers)
  const difference = await page.evaluate(async ([before, after]) => {
    const pixels = async (url: string) => {
      const image = new Image()
      image.src = url
      await image.decode()
      const canvas = new OffscreenCanvas(image.width, image.height)
      const ctx = canvas.getContext('2d')!
      ctx.drawImage(image, 0, 0)
      return ctx.getImageData(0, 0, image.width, image.height).data
    }
    let max = 0
    for (const key of Object.keys(before)) {
      const [a, b] = [await pixels(before[key]), await pixels(after[key])]
      if (a.length !== b.length) return Infinity
      // 透明に近い画素の色は、不透明度を掛けて比べる
      a.forEach((v, i) => {
        const [p, q] = [a[i | 3], b[i | 3]]
        max = Math.max(max, (i & 3) === 3 ? Math.abs(p - q) : Math.abs(v * p - b[i] * q) / 255)
      })
    }
    return max
  }, [baked, saved.baked])
  expect(difference).toBeLessThanOrEqual(3)
})

test.describe('英語のブラウザー', () => {
  test.use({ locale: 'en-US' })
  const JAPANESE = /[ぁ-んァ-ヶ一-龠]/

  test('日本語が残らず、サーバーの文も英語になる', async ({ page }) => {
    const english = async () => expect(await page.locator('body').innerText()).not.toMatch(JAPANESE)
    await button(page, 'From sample').first().click()
    await page.getByRole('dialog').getByRole('textbox').fill('english')
    await english()
    await button(page, 'Create').click()
    await english()
    await button(page, 'Add input').click()
    await button(page, 'Add button').click()
    // 上の追加ボタンと、下に残った削除ボタンなどの両方を含む状態で調べる
    for (const name of ['Panel', 'Text', 'Button', 'Live text', 'Skin figure', 'Click area']) {
      await page.locator('header').getByRole('button', { name, exact: true }).click()
      await english()
    }
    await button(page, 'Save').click()
    await expect(notice(page, 'Saved')).toBeVisible()
    await page.locator('header').getByRole('button', { name: 'Live text' }).click()
    await page.getByRole('textbox', { name: 'Content' }).fill('§a100')
    await button(page, 'Save').click()
    await expect(notice(page, '§ cannot be used')).toContainText('"Live text"')
  })

  test('言語を選び直せる', async ({ page }) => {
    await page.getByRole('combobox', { name: 'Language' }).or(page.getByLabel('Language')).first().click()
    await page.getByRole('option', { name: '日本語' }).click()
    await expect(button(page, '見本から作成').first()).toBeVisible()
    await page.reload()
    await expect(button(page, '見本から作成').first()).toBeVisible()
  })
})
