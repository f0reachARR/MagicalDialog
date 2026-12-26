import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { api } from './api'
import { normalize, placeOnScreen, SCREENS } from './geometry'
import { DialogInspector, ElementInspector } from './Inspector'
import { emptyDesign, newId, PRESETS, sampleDesign } from './presets'
import { bake } from './render'
import { Stage } from './Stage'
import type { Design, DesignElement, DialogSummary, Meta } from './types'
import { useHistory } from './useHistory'

const ID = /^[a-z0-9_-]{1,64}$/

const readDataUrl = (file: Blob) =>
  new Promise<string>((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(reader.result as string)
    reader.onerror = () => reject(new Error('ファイルを読み込めません'))
    reader.readAsDataURL(file)
  })

function pickFile(accept: string): Promise<File | null> {
  return new Promise((resolve) => {
    const input = document.createElement('input')
    input.type = 'file'
    input.accept = accept
    input.onchange = () => resolve(input.files?.[0] ?? null)
    input.oncancel = () => resolve(null)
    input.click()
  })
}

export function App() {
  const history = useHistory<Design | null>(null)
  const design = history.value
  const { update: updateHistory, reset, undo, redo } = history
  const [saved, setSaved] = useState<Design | null>(null)
  const [dialogs, setDialogs] = useState<DialogSummary[]>([])
  const [meta, setMeta] = useState<Meta>({ consoleActions: false, players: [] })
  const [selected, setSelected] = useState<string | null>(null)
  const [screen, setScreen] = useState(2)
  const [zoom, setZoom] = useState(2)
  const [showHits, setShowHits] = useState(false)
  const [player, setPlayer] = useState('')
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState<{ text: string; error: boolean } | null>(null)
  const clipboard = useRef<DesignElement | null>(null)

  const dirty = design !== saved
  const element = design?.elements.find((e) => e.id === selected)
  const fail = useCallback((e: unknown) => setNotice({ text: e instanceof Error ? e.message : String(e), error: true }), [])
  const onError = useCallback((text: string) => setNotice({ text, error: true }), [])

  const refresh = useCallback(async () => {
    const [list, info] = await Promise.all([api.list(), api.meta()])
    setDialogs(list)
    setMeta(info)
    setPlayer((p) => (info.players.includes(p) ? p : (info.players[0] ?? '')))
    return list
  }, [])

  const update = useCallback(
    (fn: (d: Design) => Design, key?: string) => updateHistory((d) => (d ? fn(d) : d), key),
    [updateHistory],
  )
  const patchElement = useCallback(
    (id: string, patch: Partial<DesignElement>, key: string) =>
      update((d) => ({ ...d, elements: d.elements.map((e) => (e.id === id ? { ...e, ...patch } : e)) }), key),
    [update],
  )

  const open = useCallback(
    async (id: string) => {
      const loaded = await api.load(id)
      const value: Design = { ...emptyDesign(id), ...loaded }
      reset(value)
      setSaved(value)
      setSelected(null)
      setNotice(null)
    },
    [reset],
  )

  useEffect(() => {
    refresh()
      .then((list) => (list.length ? open(list[0].id) : undefined))
      .catch(fail)
  }, [refresh, open, fail])

  useEffect(() => {
    const guard = (e: BeforeUnloadEvent) => dirty && e.preventDefault()
    window.addEventListener('beforeunload', guard)
    return () => window.removeEventListener('beforeunload', guard)
  }, [dirty])

  const confirmLeave = () => !dirty || confirm('保存していない変更を破棄しますか？')

  const create = (source: 'empty' | 'sample' | 'copy') => {
    if (source !== 'copy' && !confirmLeave()) return
    const id = prompt('ダイアログの ID（英小文字・数字・_・-）', source === 'sample' ? 'menu' : '')?.trim()
    if (!id) return
    if (!ID.test(id)) return onError('ID に使えるのは英小文字・数字・_・- で、64 文字以内です')
    if (dialogs.some((d) => d.id === id)) return onError(`${id} はすでに存在します`)
    reset(source === 'copy' && design ? { ...design, id } : source === 'sample' ? sampleDesign(id) : emptyDesign(id))
    setSaved(null)
    setSelected(null)
    setNotice(null)
  }

  const save = useCallback(async () => {
    if (!design) return false
    setBusy(true)
    try {
      const result = await bake(design)
      await api.save(result.design, result.baked)
      setSaved(design)
      await refresh()
      setNotice({ text: '保存しました', error: false })
      return true
    } catch (e) {
      fail(e)
      return false
    } finally {
      setBusy(false)
    }
  }, [design, refresh, fail])

  const show = async () => {
    if (!design || (dirty && !(await save()))) return
    try {
      await api.show(design.id, player)
      setNotice({ text: `${player} の画面に表示しました`, error: false })
    } catch (e) {
      fail(e)
    }
  }

  const remove = async () => {
    if (!design || !confirm(`${design.id} を削除しますか？ この操作は取り消せません。`)) return
    try {
      if (dialogs.some((d) => d.id === design.id)) await api.remove(design.id)
      const list = await refresh()
      if (list.length) await open(list[0].id)
      else {
        reset(null)
        setSaved(null)
      }
    } catch (e) {
      fail(e)
    }
  }

  const add = useCallback(
    (e: DesignElement) => {
      update((d) => ({ ...d, elements: [...d.elements, normalize(e)] }))
      setSelected(e.id)
    },
    [update],
  )

  const importImage = useCallback(
    async (file: File, replace?: string) => {
      try {
        const url = await readDataUrl(file)
        const bitmap = await createImageBitmap(file)
        const key = newId()
        if (replace) {
          update((d) => ({
            ...d,
            images: { ...d.images, [key]: url },
            elements: d.elements.map((e) => (e.id === replace ? { ...e, src: key } : e)),
          }))
          return
        }
        const ratio = Math.min(1, 128 / Math.max(bitmap.width, bitmap.height))
        const e: DesignElement = {
          id: newId(), type: 'image', name: file.name, src: key, fit: 'contain', pixelated: bitmap.width <= 64,
          x: 20, y: 20, w: Math.max(1, Math.round(bitmap.width * ratio)), h: Math.max(1, Math.round(bitmap.height * ratio)),
        }
        update((d) => ({ ...d, images: { ...d.images, [key]: url }, elements: [...d.elements, e] }))
        setSelected(e.id)
      } catch {
        onError(`${file.name} は画像として読み込めません`)
      }
    },
    [update, onError],
  )

  const pickImage = async (replace?: string) => {
    const file = await pickFile('image/*')
    if (file) await importImage(file, replace)
  }

  const pickFont = async () => {
    const file = await pickFile('.ttf,.otf,.woff,.woff2')
    if (!file || !element) return
    const name = file.name.replace(/\.[^.]+$/, '').replace(/["\\]/g, '')
    const url = await readDataUrl(file)
    update((d) => ({
      ...d,
      fonts: { ...d.fonts, [name]: url },
      elements: d.elements.map((e) => (e.id === element.id ? { ...e, font: name } : e)),
    }))
  }

  const reorder = (id: string, delta: number) =>
    update((d) => {
      const from = d.elements.findIndex((e) => e.id === id)
      const to = from + delta
      if (to < 0 || to >= d.elements.length) return d
      const elements = [...d.elements]
      elements.splice(to, 0, ...elements.splice(from, 1))
      return { ...d, elements }
    })

  const removeElement = useCallback(
    (id: string) => {
      update((d) => ({ ...d, elements: d.elements.filter((e) => e.id !== id) }))
      setSelected(null)
    },
    [update],
  )

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      const mod = event.ctrlKey || event.metaKey
      const key = event.key.toLowerCase()
      if (mod && key === 's') {
        event.preventDefault()
        if (!busy) void save()
        return
      }
      if ((event.target as HTMLElement).closest('input:not([type=checkbox]):not([type=range]), textarea, select')) return
      const paste = (e: DesignElement) => add({ ...e, id: newId(), x: e.x + 6, y: e.y + 6, locked: false })
      if (mod && key === 'z') event.shiftKey ? redo() : undo()
      else if (mod && key === 'y') redo()
      else if (mod && key === 'v' && clipboard.current) paste(clipboard.current)
      else if (!element) return
      else if (mod && key === 'c') clipboard.current = element
      else if (mod && key === 'd') paste(element)
      else if (key === 'delete' || key === 'backspace') removeElement(element.id)
      else if (key === 'escape') setSelected(null)
      else if (key.startsWith('arrow') && !element.locked) {
        const step = element.type === 'live' ? 9 : event.shiftKey ? 10 : 1
        const dx = key === 'arrowleft' ? -1 : key === 'arrowright' ? 1 : 0
        const dy = key === 'arrowup' ? -1 : key === 'arrowdown' ? 1 : 0
        patchElement(
          element.id,
          { x: element.x + dx * (event.shiftKey ? 10 : 1), y: element.y + dy * step },
          `${element.id}.nudge`,
        )
      } else return
      event.preventDefault()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [element, busy, save, undo, redo, add, removeElement, patchElement])

  const size = SCREENS[screen]
  const place = useMemo(() => (design ? placeOnScreen(design, size) : null), [design, size])
  const ids = dialogs.map((d) => d.id)

  return (
    <div
      className="app"
      onDragOver={(e) => e.preventDefault()}
      onDrop={(e) => {
        e.preventDefault()
        if (design && e.dataTransfer.files[0]) void importImage(e.dataTransfer.files[0])
      }}
    >
      <header className="topbar">
        <h1>MagicalDialog</h1>
        <div className="tools" role="toolbar" aria-label="要素の追加">
          {PRESETS.map((p) => (
            <button key={p.key} type="button" disabled={!design} onClick={() => add(p.make())}>
              {p.label}
            </button>
          ))}
          <button type="button" disabled={!design} onClick={() => pickImage()}>画像</button>
        </div>
        <div className="tools">
          <button type="button" disabled={!history.canUndo} onClick={undo}>元に戻す</button>
          <button type="button" disabled={!history.canRedo} onClick={redo}>やり直す</button>
        </div>
        <div className="tools end">
          <select aria-label="表示先のプレイヤー" value={player} onFocus={() => refresh().catch(fail)} onChange={(e) => setPlayer(e.target.value)}>
            {meta.players.length === 0 && <option value="">オンラインの人がいません</option>}
            {meta.players.map((p) => (
              <option key={p}>{p}</option>
            ))}
          </select>
          <button type="button" disabled={!design || !player || busy} onClick={show}>ゲームで見る</button>
          <button type="button" className="primary" disabled={!design || busy || !dirty} onClick={save}>
            {busy ? '保存中…' : dirty ? '保存' : '保存済み'}
          </button>
        </div>
      </header>

      <aside className="left">
        <section className="section">
          <h3>ダイアログ</h3>
          <ul className="list">
            {design && !ids.includes(design.id) && (
              <li className="active"><button type="button">{design.id}<small>未保存</small></button></li>
            )}
            {dialogs.map((d) => (
              <li key={d.id} className={design?.id === d.id ? 'active' : ''}>
                <button type="button" onClick={() => design?.id !== d.id && confirmLeave() && open(d.id).catch(fail)}>
                  {d.id}
                  <small>{d.loaded ? d.title : '読み込みエラー'}</small>
                </button>
              </li>
            ))}
          </ul>
          <div className="buttons">
            <button type="button" onClick={() => create('sample')}>見本から作成</button>
            <button type="button" onClick={() => create('empty')}>空で作成</button>
            <button type="button" disabled={!design} onClick={() => create('copy')}>複製</button>
            <button type="button" className="danger" disabled={!design} onClick={remove}>削除</button>
          </div>
        </section>
        {design && (
          <section className="section grow">
            <h3>レイヤー（上が手前）</h3>
            <ul className="list">
              {design.elements.toReversed().map((e) => (
                <li key={e.id} className={e.id === selected ? 'active' : ''}>
                  <button type="button" onClick={() => setSelected(e.id)}>
                    {e.name || e.type}
                    <small>{[e.when && '条件', e.action && e.action.type !== 'none' && 'クリック'].filter(Boolean).join('・')}</small>
                  </button>
                  <button type="button" className="icon" aria-label="固定" aria-pressed={!!e.locked} title="固定" onClick={() => patchElement(e.id, { locked: !e.locked }, '')}>
                    {e.locked ? '■' : '□'}
                  </button>
                  <button type="button" className="icon" aria-label="手前へ" title="手前へ" onClick={() => reorder(e.id, 1)}>↑</button>
                  <button type="button" className="icon" aria-label="奥へ" title="奥へ" onClick={() => reorder(e.id, -1)}>↓</button>
                </li>
              ))}
            </ul>
          </section>
        )}
      </aside>

      <main>
        {notice && (
          <div className={`notice ${notice.error ? 'error' : ''}`} role={notice.error ? 'alert' : 'status'}>
            {notice.text}
            <button type="button" className="link" onClick={() => setNotice(null)}>閉じる</button>
          </div>
        )}
        {design && place ? (
          <>
            <Stage
              design={design}
              selected={selected}
              screen={size}
              zoom={zoom}
              showHits={showHits}
              onSelect={setSelected}
              onChange={(e, key) => patchElement(e.id, e, key)}
              onError={onError}
            />
            <footer className="viewbar">
              <label>
                画面{' '}
                <select value={screen} onChange={(e) => setScreen(Number(e.target.value))}>
                  {SCREENS.map((s, i) => (
                    <option key={s.label} value={i}>{s.label}</option>
                  ))}
                </select>
              </label>
              <label>
                拡大{' '}
                <select value={zoom} onChange={(e) => setZoom(Number(e.target.value))}>
                  {[1, 1.5, 2, 3, 4].map((z) => (
                    <option key={z} value={z}>{z * 100}%</option>
                  ))}
                </select>
              </label>
              <label className="check">
                <input type="checkbox" checked={showHits} onChange={(e) => setShowHits(e.target.checked)} />
                クリック領域を表示
              </label>
              {place.tooWide && <strong>この画面では左右がはみ出します</strong>}
              {place.scrolls && <strong>この画面では縦スクロールになります</strong>}
            </footer>
          </>
        ) : (
          <div className="blank">
            <p>編集するダイアログがありません。</p>
            <button type="button" className="primary" onClick={() => create('sample')}>見本から作成</button>
          </div>
        )}
      </main>

      <aside className="right">
        {design && element && (
          <>
            <ElementInspector
              design={design}
              element={element}
              dialogs={ids}
              console={meta.consoleActions}
              onChange={(patch, key) => patchElement(element.id, patch, key)}
              onPickImage={() => pickImage(element.id)}
              onPickFont={() => pickFont().catch(fail)}
            />
            <button type="button" className="danger wide" onClick={() => removeElement(element.id)}>要素を削除</button>
          </>
        )}
        {design && !element && (
          <DialogInspector
            design={design}
            dialogs={ids}
            console={meta.consoleActions}
            onChange={(patch, key) => update((d) => ({ ...d, ...patch }), key)}
          />
        )}
      </aside>
    </div>
  )
}
