import { create } from 'zustand'
import { normalize } from '../model/geometry'
import { newId } from '../model/presets'
import type { Design, DesignElement } from '../model/types'
import { fontName } from '../render/assets'

const HISTORY = 100
/** 同じ項目の変更がこの間隔で続くうちは、取り消しの 1 手にまとめる。 */
const MERGE_MS = 1000

interface EditorState {
  design: Design | null
  /** 最後に保存した内容。design と同じ参照なら変更なし */
  saved: Design | null
  selected: string | null
  past: Design[]
  future: Design[]
}

export const useEditor = create<EditorState>()(() => ({
  design: null, saved: null, selected: null, past: [], future: [],
}))

const { getState: get, setState: set } = useEditor
let last = { key: '', time: 0 }
/** 別のダイアログにも貼れるよう、画像とフォントの中身も持つ。 */
let clipboard: { element: DesignElement; image?: string; font?: string } | null = null

export const isDirty = (s: EditorState) => s.design !== s.saved
export const selectedElement = (s: EditorState) => s.design?.elements.find((e) => e.id === s.selected)

/** 編集対象を入れ替える。saved が false なら未保存として扱う。 */
export function load(design: Design | null, saved: boolean) {
  last.key = ''
  set({ design, saved: saved ? design : null, selected: null, past: [], future: [] })
}

/** 保存している間に別のダイアログへ移っていたら、何もしない。 */
export const markSaved = (saved: Design) => set((s) => (s.design?.id === saved.id ? { saved } : s))
export const select = (selected: string | null) => set({ selected })

/** 取り消し可能な変更。key が同じ変更が続く間は 1 手にまとめる。 */
export function update(fn: (d: Design) => Design, key = '') {
  const now = Date.now()
  const merge = key !== '' && last.key === key && now - last.time < MERGE_MS
  last = { key, time: now }
  set((s) => {
    if (!s.design) return s
    const design = fn(s.design)
    if (design === s.design) return s
    return { design, future: [], past: merge ? s.past : [...s.past.slice(1 - HISTORY), s.design] }
  })
}

export function undo() {
  last.key = ''
  set((s) =>
    s.design && s.past.length
      ? { design: s.past.at(-1)!, past: s.past.slice(0, -1), future: [s.design, ...s.future] }
      : s,
  )
}

export function redo() {
  last.key = ''
  set((s) =>
    s.design && s.future.length
      ? { design: s.future[0], past: [...s.past, s.design], future: s.future.slice(1) }
      : s,
  )
}

export const patchDesign = (patch: Partial<Design>, key: string) => update((d) => ({ ...d, ...patch }), key)

export const patchElement = (id: string, patch: Partial<DesignElement>, key: string) =>
  update((d) => ({ ...d, elements: d.elements.map((e) => (e.id === id ? { ...e, ...patch } : e)) }), key)

/** ホバー表示は、ホバー元と同じ一覧に入れる必要がある。 */
export const setList = (id: string, list: string | undefined) =>
  update((d) => ({ ...d, elements: d.elements.map((e) => (e.id === id || e.hoverOf === id ? { ...e, list } : e)) }))

export function setHoverOf(id: string, hoverOf: string | undefined) {
  const target = get().design?.elements.find((e) => e.id === hoverOf)
  patchElement(id, { hoverOf, ...(target && { list: target.list }) }, '')
}

export function addElement(e: DesignElement, rest: Partial<Pick<Design, 'images' | 'fonts'>> = {}) {
  update((d) => ({ ...d, elements: [...d.elements, normalize(e)], images: { ...d.images, ...rest.images }, fonts: { ...d.fonts, ...rest.fonts } }))
  select(e.id)
}

/** ホバー元を消すと、その要素のホバー表示も一緒に消える。 */
export function removeElement(id: string) {
  update((d) => ({ ...d, elements: d.elements.filter((e) => e.id !== id && e.hoverOf !== id) }))
  select(null)
}

/** 重なり順を変える。delta が正なら手前へ。 */
export const reorder = (id: string, delta: number) =>
  update((d) => {
    const from = d.elements.findIndex((e) => e.id === id)
    const to = from + delta
    if (to < 0 || to >= d.elements.length) return d
    const elements = [...d.elements]
    elements.splice(to, 0, ...elements.splice(from, 1))
    return { ...d, elements }
  })

export function copy(element: DesignElement) {
  const { design } = get()
  clipboard = { element, image: design?.images[element.src ?? ''], font: design?.fonts[element.font ?? ''] }
}

export function paste() {
  const { design } = get()
  if (!clipboard || !design) return
  const { element, image, font } = clipboard
  // 貼り付け先に、同じ名前で中身の違うフォントがあるかもしれない
  const name = font && element.font ? fontName(element.font, font, design.fonts) : element.font
  // 別のダイアログに貼り付けた場合、ホバー元や一覧が存在しないことがある
  const target = design.elements.find((e) => e.id === element.hoverOf)
  const list = target ? target.list : element.list
  addElement(
    {
      ...element,
      hoverOf: target?.id,
      list: design.lists?.some((l) => l.key === list) ? list : undefined,
      font: name, id: newId(), x: element.x + 6, y: element.y + 6, locked: false,
    },
    { images: image && element.src ? { [element.src]: image } : {}, fonts: font && name ? { [name]: font } : {} },
  )
}

export function duplicate(element: DesignElement) {
  copy(element)
  paste()
}
