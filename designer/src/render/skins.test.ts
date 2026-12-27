import { expect, test } from 'vitest'
import { figureFrame } from '../model/figure'
import type { Design, DesignElement } from '../model/types'
import { arrange } from './skins'

/** 位置が分かる色で塗る */
function paint(height: number) {
  const pixels = new Uint8Array(64 * height * 4)
  for (let i = 0; i < 64 * height; i++) pixels.set([i % 64, Math.floor(i / 64), 0, 255], i * 4)
  return pixels
}
const at = (pixels: Uint8Array, x: number, y: number) => [...pixels.slice((y * 64 + x) * 4, (y * 64 + x) * 4 + 4)]

test('古い配置のスキンを、ゲームと同じ規則で直す', () => {
  const source = paint(32)
  const { pixels, slim } = arrange(source, 32)
  expect(slim).toBe(false)
  expect(at(pixels, 36, 57)).toEqual([47, 25, 0, 255])
  expect(at(pixels, 40, 8)[3]).toBe(0)
  source[(20 * 64 + 60) * 4 + 3] = 0
  expect(at(arrange(source, 32).pixels, 40, 8)).toEqual([40, 8, 0, 255])
})

test('細い腕を見分ける', () => {
  const source = paint(64)
  expect(arrange(source, 64).slim).toBe(false)
  for (let y = 20; y < 32; y++) for (const x of [54, 55]) source[(y * 64 + x) * 4 + 3] = 0
  expect(arrange(source, 64).slim).toBe(true)
})

test('立体の枠はキャンバスからはみ出さない', () => {
  const frame = (x: number, y: number, w: number, h: number) =>
    figureFrame({ width: 400, height: 188 } as Design, { x, y, w, h } as DesignElement)
  expect(frame(41, 41, 71, 114)).toEqual({ x: 41, y: 42, w: 70, h: 112 })
  expect(frame(-90, -100, 100, 160)).toEqual({ x: 0, y: 0, w: 100, h: 160 })
  expect(frame(399, 0, 2048, 2048)).toEqual({ x: 285, y: 4, w: 115, h: 184 })
})
