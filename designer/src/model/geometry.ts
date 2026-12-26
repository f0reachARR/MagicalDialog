import type { Design, DesignElement } from './types'
import { t } from '../i18n'

/** キャンバスの内側の余白と行の高さ。クライアントの FocusableTextWidget で決まっている。 */
export const PADDING = 4
export const ROW = 9
const HEADER = 33
const FOOTER = 5
const SPACING = 10

export const SCREENS = [
  { label: t.screenMin, w: 320, h: 240 },
  { label: t.screen720, w: 427, h: 240 },
  { label: t.screen1080, w: 480, h: 270 },
  { label: t.screen1080small, w: 640, h: 360 },
]

export const snapWidth = (w: number) => Math.min(1024, Math.max(40, Math.round(w / 2) * 2))
export const snapHeight = (h: number) => Math.min(56, Math.max(2, Math.round((h - 8) / ROW))) * ROW + 8
export const snapLiveY = (y: number) => Math.round((y - PADDING) / ROW) * ROW + PADDING

/** 種類ごとの制約に合わせて、位置と大きさを整数にする。 */
export function normalize(e: DesignElement): DesignElement {
  const out = {
    ...e,
    x: Math.round(e.x),
    y: Math.round(e.y),
    w: Math.max(1, Math.round(e.w)),
    h: Math.max(1, Math.round(e.h)),
  }
  if (e.type === 'live') {
    out.y = snapLiveY(e.y)
    out.h = Math.max(1, Math.round(e.h / ROW)) * ROW
  }
  return out
}

/** 標準の入力欄が占める高さ。 */
export function inputHeight(input: Design['inputs'][number]): number {
  const label = input.type === 'text' && input.label.trim() ? 13 : 0
  if (input.type === 'text' && input.lines > 1) return label + Math.min(9 * input.lines + 8, 512)
  return label + (input.type === 'boolean' ? 17 : 20)
}

/** クライアントの DialogScreen と同じ手順で、画面内の位置を求める。 */
export function placeOnScreen(d: Design, screen: { w: number; h: number }) {
  const buttonRows = Math.ceil(d.buttons.length / d.buttonColumns)
  const buttons = buttonRows ? buttonRows * 22 - 2 : 0
  const inputs = d.inputs.map(inputHeight)
  const content = d.height + inputs.reduce((sum, h) => sum + SPACING + h, 0) + SPACING + buttons
  const available = screen.h - HEADER - FOOTER
  const shown = Math.min(content, available)
  const y = Math.min(HEADER + 30, screen.h - FOOTER - shown)
  return {
    x: Math.floor((screen.w - d.width) / 2),
    y,
    header: HEADER,
    bottom: screen.h - FOOTER,
    scrolls: content > available,
    // スクロールバーの分として左右に 10px ずつ確保される
    tooWide: d.width + 20 > screen.w,
  }
}
