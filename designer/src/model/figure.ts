import type { Design, DesignElement } from './types'

export const TURN_TICKS = 48
export const MAX_FIGURES = 32

/** スキンの立体が占める枠。縦横比 8:5 で要素の中央に置き、キャンバスの中に収める。FigureSprite.java と揃える。 */
export function figureFrame(d: Design, e: DesignElement) {
  const steps = Math.max(1, Math.min(
    Math.floor(Math.min(e.h, d.height) / 8), Math.floor(Math.min(e.w, d.width) / 5)))
  const [w, h] = [steps * 5, steps * 8]
  const inside = (v: number, max: number) => Math.min(max, Math.max(0, v))
  return {
    x: inside(e.x + Math.floor((e.w - w) / 2), d.width - w),
    y: inside(e.y + Math.floor((e.h - h) / 2), d.height - h),
    w, h,
  }
}
