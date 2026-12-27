import type { Design, DesignElement } from './types'

/** 画像に焼き込む種類か。 */
export const isBaked = (e: DesignElement) => e.type === 'box' || e.type === 'image'

export const isClickable = (e: DesignElement) => !!e.action && e.action.type !== 'none'

/** ホバー中だけ表示できる種類か。 */
export const canBeHoverOnly = (e: DesignElement) => isBaked(e) || e.type === 'figure'

/** 開くときに絵が決まる画像。焼き込んだ画像より手前に描かれる。 */
export const pictures = (d: Design) => d.elements.filter((e) => e.type === 'picture')

/** ホバー元になれるか。ホバー表示の中にさらにホバーを作ることはできない。 */
export const canBeHovered = (e: DesignElement) => e.type !== 'live' && !e.hoverOf

/** スキンの立体。どの画像よりも手前に描かれる。 */
export const figures = (d: Design, hoverOf?: string) =>
  d.elements.filter((e) => e.type === 'figure' && e.hoverOf === hoverOf)

/** 焼き込む要素のうち、常に表示するものと、hoverOf の要素にカーソルが乗っている間の要素を取り出す。 */
export const bakedElements = (d: Design, hoverOf?: string) =>
  d.elements.filter((e) => isBaked(e) && e.hoverOf === hoverOf)

export const isTrigger = (d: Design, id: string) => d.elements.some((e) => e.hoverOf === id)

/** その点でカーソルに反応する要素。ゲーム内と同じく、何も起きない要素は素通しする。 */
export const hitTest = (d: Design, x: number, y: number) =>
  d.elements.findLast(
    (e) =>
      canBeHovered(e) &&
      (isClickable(e) || !!e.tooltip?.trim() || isTrigger(d, e.id)) &&
      x >= e.x && x < e.x + e.w && y >= e.y && y < e.y + e.h,
  )

export const DEFAULT_FRAME_TICKS = 2
export const MAX_FRAMES = 64

/** サーバーが受け付ける大きさを超える動く画像か。上限は DesignValidator と揃える。 */
export function isTooLarge(d: Design, e: DesignElement) {
  const [w, h] = [Math.min(e.w, d.width) * d.scale, Math.min(e.h, d.height) * d.scale * (e.frames ?? 1)]
  return isAnimated(e) && (h > 32767 || w * h > 2 * 4096 * 2048)
}

/** コマ送りで動く画像か。クライアントの都合で、動かせるのはホバー表示だけ。 */
export const isAnimated = (e: DesignElement) => e.type === 'image' && !!e.hoverOf && (e.frames ?? 1) > 1

/** その時刻に見せるコマの番号。 */
export const frameAt = (e: DesignElement, tick: number) =>
  isAnimated(e) ? Math.floor(tick / (e.frameTicks ?? DEFAULT_FRAME_TICKS)) % e.frames! : 0

export interface LayerGroup {
  element?: string
  hover?: string
  members: DesignElement[]
}

/** 表示条件のない要素が続く間は 1 枚にまとめ、条件付きの要素と動く画像は 1 枚ずつに分ける。ホバー元と一覧ごとにも分ける。 */
export function groupLayers(d: Design): LayerGroup[] {
  const triggers = new Set(d.elements.flatMap((e) => (e.hoverOf ? [e.hoverOf] : [])))
  return [undefined, ...triggers].flatMap((hover) => {
    const groups: LayerGroup[] = []
    for (const e of bakedElements(d, hover)) {
      const last = groups.at(-1)
      if (e.when) groups.push({ element: e.id, hover, members: [e] })
      else if (last && !last.members[0].when && last.members[0].list === e.list && !isAnimated(last.members[0]) && !isAnimated(e)) last.members.push(e)
      // 一覧の画像は、どの枠のものか分かるように、いつも要素を指す
      else groups.push({ ...(e.list && { element: e.id }), hover, members: [e] })
    }
    return groups
  })
}
