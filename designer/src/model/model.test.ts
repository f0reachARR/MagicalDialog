import { describe, expect, it } from 'vitest'
import { normalize, placeOnScreen, snapHeight, snapWidth } from './geometry'
import { advance, layoutLive } from './metrics'
import { emptyDesign } from './presets'
import { ICONS } from './icons'
import { frameAt, groupLayers } from './layers'
import { expand, isOutside, withLists } from './lists'
import { sampleDesign } from './sample'
import type { DesignElement } from './types'

const el = (id: string, rest: Partial<DesignElement> = {}): DesignElement => ({
  id, type: 'box', name: id, x: 0, y: 0, w: 10, h: 10, ...rest,
})
const text = (lines: { char: string }[][]) => lines.map((l) => l.map((c) => c.char).join(''))

describe('geometry', () => {
  it('サーバーの検証を通る大きさに丸める', () => {
    for (let n = 0; n < 1200; n++) {
      expect(snapWidth(n) % 2).toBe(0)
      expect((snapHeight(n) - 8) % 9).toBe(0)
      expect(snapHeight(n)).toBeLessThanOrEqual(512)
    }
  })
  it('動的テキストを行に吸着させる', () => {
    expect(normalize(el('a', { type: 'live', y: 20, h: 14 }))).toMatchObject({ y: 22, h: 18 })
  })
  it('画面に収まらない場合を検出する', () => {
    const d = { ...emptyDesign('a'), height: 197 }
    expect(placeOnScreen(d, { w: 480, h: 270 })).toMatchObject({ x: 90, y: 58, scrolls: false })
    expect(placeOnScreen(d, { w: 320, h: 240 }).scrolls).toBe(true)
  })
})

describe('live text', () => {
  it('バニラの送り幅を返す', () => {
    expect([advance(0x41), advance(0x69), advance(0x3042), advance(0x20)]).toEqual([6, 2, 9, 4])
  })
  it('空白か文字の間で折り返し、あふれたら省略する', () => {
    expect(text(layoutLive('aaa bbb', 30, 2))).toEqual(['aaa', 'bbb'])
    expect(text(layoutLive('あいうえお', 27, 2))).toEqual(['あいう', 'えお'])
    expect(text(layoutLive('あいうえお', 27, 1))).toEqual(['あい...'])
    expect(text(layoutLive('<red>a</red><br>b', 27, 2))).toEqual(['a', 'b'])
    expect(text(layoutLive('{online}/{max} {arg:x}', 200, 1))).toEqual(['24/100 {arg:x}'])
  })
})

it('条件付きの要素だけを別レイヤーに分け、重なり順を保つ', () => {
  const when = { type: 'permission' as const, left: 'x', right: '' }
  const elements = [el('a'), el('b'), el('c', { when }), el('t', { type: 'live' }), el('d'), el('e')]
  const groups = groupLayers({ ...emptyDesign('x'), elements })
  expect(groups.map((g) => g.members.map((m) => m.id))).toEqual([['a', 'b'], ['c'], ['d', 'e']])
  expect(groups.map((g) => g.element)).toEqual([undefined, 'c', undefined])
})

it('ホバー表示はホバー元ごとにまとめ、常に表示する画像を分断しない', () => {
  const elements = [el('a'), el('h1', { hoverOf: 'a' }), el('b'), el('h2', { hoverOf: 'b' }), el('h3', { hoverOf: 'a' })]
  const groups = groupLayers({ ...emptyDesign('x'), elements })
  expect(groups.map((g) => [g.hover, g.members.map((m) => m.id)])).toEqual([
    [undefined, ['a', 'b']], ['a', ['h1', 'h3']], ['b', ['h2']],
  ])
})

it('動く画像は単独のレイヤーにし、ホバー表示でなければ動かさない', () => {
  const image = { type: 'image' as const, frames: 4, frameTicks: 2 }
  const elements = [
    el('a', image), el('b'), el('h1', { hoverOf: 'b' }), el('h2', { ...image, hoverOf: 'b' }), el('h3', { hoverOf: 'b' }),
  ]
  const groups = groupLayers({ ...emptyDesign('x'), elements })
  expect(groups.map((g) => g.members.map((m) => m.id))).toEqual([['a', 'b'], ['h1'], ['h2'], ['h3']])
  expect([0, 1, 2, 7, 8].map((tick) => frameAt(elements[3], tick))).toEqual([0, 0, 1, 3, 0])
  expect(frameAt(elements[0], 6)).toBe(0)
})

describe('見本', () => {
  it('アイコンは 16×16 で、色の指定漏れがない', () => {
    for (const { rows, colors } of Object.values(ICONS)) {
      expect(rows.map((r) => r.length)).toEqual(Array(16).fill(16))
      expect([...rows.join('')].filter((c) => c !== '.' && !(c in colors))).toEqual([])
    }
  })
  it('要素がキャンバスに収まり、参照先がそろっている', () => {
    const d = sampleDesign('a')
    const ids = new Set(d.elements.map((e) => e.id))
    expect(ids.size).toBe(d.elements.length)
    for (const e of d.elements) {
      expect(e).toEqual(normalize(e))
      expect(e.x >= 0 && e.y >= 0 && e.x + e.w <= d.width && e.y + e.h <= d.height).toBe(true)
      if (e.hoverOf) expect(ids.has(e.hoverOf)).toBe(true)
      if (e.src) expect(d.images[e.src]).toBeDefined()
    }
    expect(placeOnScreen(d, { w: 480, h: 270 })).toMatchObject({ scrolls: false, tooWide: false })
  })
})

describe('一覧', () => {
  const grid = { key: 'item', columns: 2, rows: 2, dx: 50, dy: 45 }
  const elements = [
    el('bg'), el('card', { list: 'item' }), el('mark', { list: 'item' }), el('glow', { list: 'item', hoverOf: 'card' }),
    el('next', { type: 'hotspot', action: { type: 'next', value: 'item', close: false } }),
  ]
  const design = { ...emptyDesign('x'), lists: [grid], elements }

  it('枠の画像を、一覧の外の画像と混ぜず、要素に結び付ける', () => {
    expect(groupLayers(design).map((g) => [g.element, g.hover, g.members.map((m) => m.id)])).toEqual([
      [undefined, undefined, ['bg']], ['card', undefined, ['card', 'mark']], ['glow', 'card', ['glow']],
    ])
  })
  it('枠の数だけ並べ、ホバー元も同じ枠を指す', () => {
    const all = expand(design).elements
    expect(all).toHaveLength(2 + 3 * 4)
    expect(all.find((e) => e.id === 'glow~3')).toMatchObject({ x: 50, y: 45, hoverOf: 'card~3' })
    expect(isOutside(design, grid)).toBe(false)
    expect(isOutside({ ...design, lists: [{ ...grid, dx: 300 }] }, grid)).toBe(true)
  })
  it('名前の変更と削除を、使っている要素に反映する', () => {
    const renamed = withLists(design, [{ ...grid, key: 'gem' }])
    expect(renamed.elements.map((e) => e.list)).toEqual([undefined, 'gem', 'gem', 'gem', undefined])
    expect(renamed.elements[4].action?.value).toBe('gem')
    expect(withLists(design, []).elements.some((e) => e.list)).toBe(false)
  })
})
