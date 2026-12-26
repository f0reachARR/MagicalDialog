import { normalize } from '../../model/geometry'
import type { Design, DesignElement } from '../../model/types'

export const HANDLES = ['nw', 'n', 'ne', 'e', 'se', 's', 'sw', 'w'] as const
export type DragMode = 'move' | (typeof HANDLES)[number]

/** 吸着した位置に出す案内線。 */
export interface Guides {
  x: number | null
  y: number | null
}

export const NO_GUIDES: Guides = { x: null, y: null }
const SNAP = 3

/** 最も近い目標に寄せる。 */
function snapAxis(edges: number[], targets: number[]): { delta: number; line: number | null } {
  let best = { delta: 0, line: null as number | null, distance: SNAP + 1 }
  for (const edge of edges) {
    for (const target of targets) {
      const distance = Math.abs(target - edge)
      if (distance < best.distance) best = { delta: target - edge, line: target, distance }
    }
  }
  return best
}

/** ドラッグ開始時の要素と移動量から、新しい位置と大きさを求める。 */
export function applyDrag(design: Design, origin: DesignElement, mode: DragMode, dx: number, dy: number, snap: boolean) {
  let { x, y, w, h } = origin
  const [n, s, e_, w_] = ['n', 's', 'e', 'w'].map((side) => mode !== 'move' && mode.includes(side))
  if (mode === 'move') {
    x += dx
    y += dy
  }
  if (e_) w += dx
  if (s) h += dy
  if (w_) {
    const d = Math.min(dx, origin.w - 1)
    x += d
    w -= d
  }
  if (n) {
    const d = Math.min(dy, origin.h - 1)
    y += d
    h -= d
  }

  const guides = { ...NO_GUIDES }
  if (snap) {
    const others = design.elements.filter((e) => e.id !== origin.id)
    const tx = [0, design.width / 2, design.width, ...others.flatMap((e) => [e.x, e.x + e.w])]
    const ty = [0, design.height / 2, design.height, ...others.flatMap((e) => [e.y, e.y + e.h])]
    if (mode === 'move' || e_ || w_) {
      const { delta, line } = snapAxis(mode === 'move' ? [x, x + w / 2, x + w] : [w_ ? x : x + w], tx)
      guides.x = line
      if (e_) w += delta
      else x += delta
      if (w_) w -= delta
    }
    // 動的テキストの縦位置は行に揃えるので、寄せない
    if (origin.type !== 'live' && (mode === 'move' || n || s)) {
      const { delta, line } = snapAxis(mode === 'move' ? [y, y + h / 2, y + h] : [n ? y : y + h], ty)
      guides.y = line
      if (s) h += delta
      else y += delta
      if (n) h -= delta
    }
  }
  return { element: normalize({ ...origin, x, y, w, h }), guides }
}
