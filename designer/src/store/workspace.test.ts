import { beforeEach, describe, expect, it, vi } from 'vitest'
import { t } from '../i18n'
import { emptyDesign } from '../model/presets'
import type { Design } from '../model/types'
import { fontName } from '../render/assets'

const server = vi.hoisted(() => ({
  meta: vi.fn(), list: vi.fn(), load: vi.fn(), save: vi.fn(), remove: vi.fn(), show: vi.fn(),
}))
vi.mock('../api/client', () => ({ api: server }))
const stored = (id: string, version = 'v1') => ({ design: emptyDesign(id), version })
vi.mock('../render/bake', () => ({ bake: async (design: Design) => ({ design, baked: {} }) }))

import { addElement, copy, isDirty, load, paste, patchDesign, useEditor } from './editor'
import { allowOverwrite, createDialog, open, remove, save } from './workspace'

function deferred<T = void>() {
  let resolve!: (value: T) => void
  const promise = new Promise<T>((r) => (resolve = r))
  return { promise, resolve }
}
const current = () => useEditor.getState().design
const dirty = () => isDirty(useEditor.getState())
const settle = () => new Promise((r) => setTimeout(r))

beforeEach(() => {
  vi.resetAllMocks()
  server.meta.mockResolvedValue({ consoleActions: false, hoverEffects: true, players: [], pictureSets: [] })
  server.list.mockResolvedValue([])
  server.save.mockResolvedValue({ version: 'v2' })
  load(emptyDesign('a'), true)
})

describe('open', () => {
  it('後から選んだほうを開く', async () => {
    const slow = deferred<ReturnType<typeof stored>>()
    server.load.mockImplementation((id) => (id === 'slow' ? slow.promise : Promise.resolve(stored(id))))
    const first = open('slow')
    await open('fast')
    slow.resolve(stored('slow'))
    await first
    expect(current()?.id).toBe('fast')
  })
  it('読み込み中の編集を上書きしない', async () => {
    const slow = deferred<ReturnType<typeof stored>>()
    server.load.mockReturnValue(slow.promise)
    const opened = open('b')
    patchDesign({ title: '編集' }, 'title')
    slow.resolve(stored('b'))
    await expect(opened).rejects.toThrow(t.openInterrupted('b'))
    expect(current()).toMatchObject({ id: 'a', title: '編集' })
  })
  it('読み込み中に作ったダイアログを上書きしない', async () => {
    const slow = deferred<ReturnType<typeof stored>>()
    server.load.mockReturnValue(slow.promise)
    const opened = open('b')
    createDialog('new', 'empty')
    slow.resolve(stored('b'))
    await opened
    expect(current()?.id).toBe('new')
  })
})

describe('save', () => {
  it('保存中の編集も、続けて頼まれた保存で送る', async () => {
    const slow = deferred<{ version: string }>()
    server.save.mockReturnValueOnce(slow.promise)
    patchDesign({ title: '1' }, '')
    const first = save()
    await settle()
    patchDesign({ title: '2' }, '')
    const second = save()
    slow.resolve({ version: 'v2' })
    await Promise.all([first, second])
    expect(server.save.mock.calls.map(([d]) => d.title)).toEqual(['1', '2'])
    expect(dirty()).toBe(false)
  })
  it('続けて頼まれた保存の失敗を隠さない', async () => {
    const slow = deferred<{ version: string }>()
    server.save.mockReturnValueOnce(slow.promise).mockRejectedValue(new Error('期限切れ'))
    const first = save()
    await settle()
    patchDesign({ title: '2' }, '')
    const second = save()
    slow.resolve({ version: 'v2' })
    await first
    await expect(second).rejects.toThrow('期限切れ')
    expect(dirty()).toBe(true)
  })
  it('保存中に移った先のダイアログを変更ありにしない', async () => {
    const slow = deferred<{ version: string }>()
    server.save.mockReturnValue(slow.promise)
    server.load.mockResolvedValue(stored('b'))
    const saved = save()
    await settle()
    await open('b')
    slow.resolve({ version: 'v2' })
    await saved
    expect(current()?.id).toBe('b')
    expect(dirty()).toBe(false)
  })
  it('保存が終わってから削除する', async () => {
    const slow = deferred<{ version: string }>()
    const order: string[] = []
    server.save.mockImplementation(() => slow.promise.then((saved) => (order.push('save'), saved)))
    server.remove.mockImplementation(async () => void order.push('remove'))
    server.list.mockResolvedValueOnce([{ id: 'a' }]).mockResolvedValueOnce([{ id: 'a' }]).mockResolvedValue([])
    const saved = save()
    await settle()
    const removed = remove()
    await settle()
    slow.resolve({ version: 'v2' })
    await Promise.all([saved, removed])
    expect(order).toEqual(['save', 'remove'])
    expect(current()).toBeNull()
  })
})

describe('別の画面での変更', () => {
  it('読み込んだ版を添えて保存し、続けて保存できる', async () => {
    server.load.mockResolvedValue(stored('b'))
    await open('b')
    await save()
    await save()
    expect(server.save.mock.calls.map((c) => c[2])).toEqual(['v1', 'v2'])
  })
  it('新規なら空、上書きを選んだら * を送る', async () => {
    createDialog('new', 'empty')
    server.save.mockRejectedValueOnce(new Error('conflict'))
    await expect(save()).rejects.toThrow('conflict')
    allowOverwrite()
    await save()
    expect(server.save.mock.calls.map((c) => c[2])).toEqual(['', '*'])
  })
  it('エラーの要素を名前で示す', async () => {
    addElement({ id: 'e15sh3ok', type: 'box', name: 'ロビー', x: 0, y: 0, w: 10, h: 10 })
    server.save.mockRejectedValueOnce(new Error('動作の内容が空です: e15sh3ok'))
    await expect(save()).rejects.toThrow(`動作の内容が空です: ${t.quoted('ロビー')}`)
  })
})

describe('paste', () => {
  it('別のダイアログに、画像とフォントも持っていく', () => {
    load({ ...emptyDesign('a'), images: { i: 'image' }, fonts: { My: 'mine' } }, true)
    copy({ id: 'e', type: 'box', name: 'e', x: 0, y: 0, w: 10, h: 10, src: 'i', font: 'My', hoverOf: 'gone' })
    load({ ...emptyDesign('b'), fonts: { My: 'other' } }, true)
    paste()
    expect(current()).toMatchObject({ images: { i: 'image' }, fonts: { My: 'other', 'My (2)': 'mine' } })
    expect(current()?.elements[0]).toMatchObject({ src: 'i', font: 'My (2)', hoverOf: undefined })
  })
})

describe('fontName', () => {
  it('内蔵や別のフォントと重ならない名前にする', () => {
    expect(fontName('DotGothic16', 'u', {})).toBe('DotGothic16 (2)')
    expect(fontName('My', 'u', { My: 'u' })).toBe('My')
    expect(fontName('My', 'u', { My: 'v', 'My (2)': 'w' })).toBe('My (3)')
  })
})
