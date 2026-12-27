import type { Design, DesignElement } from './types'

export const TURN_TICKS = 48
export const MAX_FIGURES = 32

/** スキンの立体が占める枠。クライアントに送れる刻みに丸める。FigureSprite.java と揃える。 */
export function figureFrame(d: Design, e: DesignElement) {
  const clamp = (v: number, min: number, max: number) => Math.min(max, Math.max(min, v))
  const steps = clamp(Math.min(Math.floor(e.h / 16), Math.floor(e.w / 10)), 1, 15)
  const fromCenter = clamp(Math.round((e.x + e.w / 2 - d.width / 2) / 4), -128, 127)
  const top = clamp(Math.round((e.y + (e.h - steps * 16) / 2) / 4), 0, 127)
  return { x: d.width / 2 + fromCenter * 4 - steps * 5, y: top * 4, w: steps * 10, h: steps * 16 }
}
