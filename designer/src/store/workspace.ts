import { create } from 'zustand'
import { api } from '../api/client'
import { emptyDesign } from '../model/presets'
import { sampleDesign } from '../model/sample'
import type { Design, DialogSummary, Meta } from '../model/types'
import { bake } from '../render/bake'
import { isDirty, load, markSaved, useEditor } from './editor'
import { t } from '../i18n'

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
  meta: { consoleActions: false, hoverEffects: true, bedrock: false, players: [], pictureSets: [] },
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

/** 編集を始めたときにサーバーにあった版。別の画面での変更を、知らずに上書きしないために送る。 */
const versions = new Map<string, string>()

/** 次の保存では、別の画面での変更を上書きする。 */
export function allowOverwrite() {
  const { design } = useEditor.getState()
  if (design) versions.set(design.id, '*')
}

/** 最後に始めた読み込み。後から始めたものや新規作成があれば、古い結果は捨てる。 */
let opening = 0

export async function open(id: string) {
  const ticket = ++opening
  const before = useEditor.getState().design
  const { design: loaded, version } = await api.load(id)
  if (ticket !== opening) return
  if (useEditor.getState().design !== before) {
    throw new Error(t.openInterrupted(id))
  }
  versions.set(id, version)
  load({ ...emptyDesign(id), ...loaded, id }, true)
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
  opening++
  const { design } = useEditor.getState()
  const make: Record<Source, () => Design> = {
    sample: () => sampleDesign(id),
    empty: () => emptyDesign(id),
    copy: () => (design ? { ...design, id } : emptyDesign(id)),
  }
  versions.delete(id)
  load(make[source](), false)
}

let saving: Promise<void> | null = null

/** 終わった時点で、呼んだときの内容が保存されている。 */
export async function save(): Promise<void> {
  if (saving) {
    // 進行中の保存には、始まった後の編集が入っていない
    await saving.catch(() => {})
    return isDirty(useEditor.getState()) ? save() : undefined
  }
  const { design } = useEditor.getState()
  if (!design) return
  set({ busy: true })
  saving = write(design).finally(() => {
    saving = null
    set({ busy: false })
  })
  await saving
  await refresh()
}

async function write(design: Design) {
  const result = await bake(design)
  try {
    const { version } = await api.save(result.design, result.baked, versions.get(design.id) ?? '')
    versions.set(design.id, version)
  } catch (error) {
    throw error instanceof Error ? withNames(error, design) : error
  }
  markSaved(design)
}

/** サーバーは要素を ID で示すので、画面に出ている名前に直す。 */
function withNames(error: Error, design: Design): Error {
  for (const e of design.elements) error.message = error.message.replace(`: ${e.id}`, `: ${t.quoted(e.name || e.type)}`)
  return error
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
  // 保存が後から終わると、消したものが戻ってしまう
  await saving?.catch(() => {})
  await refresh()
  if (get().dialogs.some((d) => d.id === design.id)) await api.remove(design.id)
  await refresh()
  await openFirst()
}
