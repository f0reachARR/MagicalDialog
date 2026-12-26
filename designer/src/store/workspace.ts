import { create } from 'zustand'
import { api } from '../api/client'
import { emptyDesign } from '../model/presets'
import { sampleDesign } from '../model/sample'
import type { Design, DialogSummary, Meta } from '../model/types'
import { bake } from '../render/bake'
import { isDirty, load, markSaved, useEditor } from './editor'

interface WorkspaceState {
  dialogs: DialogSummary[]
  meta: Meta
  /** 「ゲームで見る」の表示先 */
  player: string | null
  busy: boolean
}

/** サーバーにあるダイアログの一覧と、サーバーとのやり取り。失敗は例外で伝える。 */
export const useWorkspace = create<WorkspaceState>()(() => ({
  dialogs: [],
  meta: { consoleActions: false, hoverEffects: true, players: [] },
  player: null,
  busy: false,
}))

const { getState: get, setState: set } = useWorkspace

export const setPlayer = (player: string | null) => set({ player })

export async function refresh() {
  const [dialogs, meta] = await Promise.all([api.list(), api.meta()])
  set(({ player }) => ({
    dialogs,
    meta,
    player: player && meta.players.includes(player) ? player : (meta.players[0] ?? null),
  }))
}

export async function open(id: string) {
  const loaded = await api.load(id)
  load({ ...emptyDesign(id), ...loaded }, true)
}

async function openFirst() {
  const [first] = get().dialogs
  if (first) await open(first.id)
  else load(null, true)
}

export async function start() {
  await refresh()
  await openFirst()
}

export type Source = 'sample' | 'empty' | 'copy'

export function createDialog(id: string, source: Source) {
  const { design } = useEditor.getState()
  const make: Record<Source, () => Design> = {
    sample: () => sampleDesign(id),
    empty: () => emptyDesign(id),
    copy: () => (design ? { ...design, id } : emptyDesign(id)),
  }
  load(make[source](), false)
}

export async function save() {
  const { design } = useEditor.getState()
  if (!design || get().busy) return
  set({ busy: true })
  try {
    const result = await bake(design)
    await api.save(result.design, result.baked)
    markSaved(design)
    await refresh()
  } finally {
    set({ busy: false })
  }
}

/** 必要なら保存してから、選んだプレイヤーの画面に表示する。 */
export async function showInGame() {
  if (isDirty(useEditor.getState())) await save()
  const { design } = useEditor.getState()
  const { player } = get()
  if (design && player) await api.show(design.id, player)
}

export async function remove() {
  const { design } = useEditor.getState()
  if (!design) return
  if (get().dialogs.some((d) => d.id === design.id)) await api.remove(design.id)
  await refresh()
  await openFirst()
}
