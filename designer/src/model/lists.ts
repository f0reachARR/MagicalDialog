import type { Design, DesignElement, Grid } from './types'

/** サーバーが受け付ける枠の数。DesignValidator と揃える。 */
export const MAX_CELLS = 64

export const listOf = (d: Design, e: DesignElement): Grid | undefined => d.lists?.find((l) => l.key === e.list)

/** 要素を描く場所のずれ。一覧の外なら 1 か所だけ。 */
export function offsets(d: Design, e: DesignElement): { x: number; y: number }[] {
  const list = listOf(d, e)
  if (!list) return [{ x: 0, y: 0 }]
  return Array.from({ length: list.columns * list.rows }, (_, i) => ({
    x: (i % list.columns) * list.dx,
    y: Math.floor(i / list.columns) * list.dy,
  }))
}

/** 一覧の枠の中での ID。 */
export const cellId = (d: Design, e: DesignElement, index = 0) => (listOf(d, e) ? `${e.id}~${index}` : e.id)

/** 一覧の枠をすべて並べたデザイン。見本を描くときに使う。 */
export const expand = (d: Design): Design =>
  d.lists?.length
    ? {
        ...d,
        elements: d.elements.flatMap((e) =>
          offsets(d, e).map(({ x, y }, i) => ({
            ...e, id: cellId(d, e, i), x: e.x + x, y: e.y + y,
            hoverOf: e.hoverOf && listOf(d, e) ? `${e.hoverOf}~${i}` : e.hoverOf,
          })),
        ),
      }
    : d

/** キャンバスからはみ出す枠があるか。はみ出すと保存できない。 */
export const isOutside = (d: Design, list: Grid) =>
  d.elements.some((e) => {
    if (e.list !== list.key || (e.type !== 'box' && e.type !== 'image' && e.type !== 'picture')) return false
    const last = offsets(d, e).at(-1)!
    return e.x + e.w + last.x > d.width || e.y + e.h + last.y > d.height
  })

/** 一覧の追加、削除、名前の変更を、使っている要素にも反映する。 */
export function withLists(d: Design, lists: Grid[]): Design {
  const old = d.lists ?? []
  const renamed = new Map(old.length === lists.length ? old.map((l, i) => [l.key, lists[i].key]) : lists.map((l) => [l.key, l.key]))
  return {
    ...d,
    lists,
    elements: d.elements.map((e) => {
      const turns = e.action?.type === 'next' || e.action?.type === 'previous'
      return {
        ...e,
        ...(e.list !== undefined && { list: renamed.get(e.list) }),
        ...(turns && { action: { ...e.action!, value: renamed.get(e.action!.value) ?? e.action!.value } }),
      }
    }),
  }
}
