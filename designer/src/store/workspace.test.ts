import { beforeEach, describe, expect, it, vi } from 'vitest'
import { fontName } from '../features/toolbar/assets'
import { emptyDesign } from '../model/presets'
import type { Design } from '../model/types'

const server = vi.hoisted(() => ({
  meta: vi.fn(), list: vi.fn(), load: vi.fn(), save: vi.fn(), remove: vi.fn(), show: vi.fn(),
}))
vi.mock('../api/client', () => ({ api: server }))
vi.mock('../render/bake', () => ({ bake: async (design: Design) => ({ design, baked: {} }) }))

import { isDirty, load, patchDesign, useEditor } from './editor'
import { createDialog, open, remove, save } from './workspace'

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
  server.meta.mockResolvedValue({ consoleActions: false, hoverEffects: true, players: [] })
  server.list.mockResolvedValue([])
  load(emptyDesign('a'), true)
})

describe('open', () => {
  it('後から選んだほうを開く', async () => {
    const slow = deferred<Design>()
    server.load.mockImplementation((id) => (id === 'slow' ? slow.promise : Promise.resolve(emptyDesign(id))))
    const first = open('slow')
    await open('fast')
    slow.resolve(emptyDesign('slow'))
    await first
    expect(current()?.id).toBe('fast')
  })
  it('読み込み中の編集を上書きしない', async () => {
    const slow = deferred<Design>()
    server.load.mockReturnValue(slow.promise)
    const opened = open('b')
    patchDesign({ title: '編集' }, 'title')
    slow.resolve(emptyDesign('b'))
    await expect(opened).rejects.toThrow('中止')
    expect(current()).toMatchObject({ id: 'a', title: '編集' })
  })
  it('読み込み中に作ったダイアログを上書きしない', async () => {
    const slow = deferred<Design>()
    server.load.mockReturnValue(slow.promise)
    const opened = open('b')
    createDialog('new', 'empty')
    slow.resolve(emptyDesign('b'))
    await opened
    expect(current()?.id).toBe('new')
  })
})

describe('save', () => {
  it('保存中の編集も、続けて頼まれた保存で送る', async () => {
    const slow = deferred()
    server.save.mockReturnValueOnce(slow.promise).mockResolvedValue(undefined)
    patchDesign({ title: '1' }, '')
    const first = save()
    await settle()
    patchDesign({ title: '2' }, '')
    const second = save()
    slow.resolve()
    await Promise.all([first, second])
    expect(server.save.mock.calls.map(([d]) => d.title)).toEqual(['1', '2'])
    expect(dirty()).toBe(false)
  })
  it('続けて頼まれた保存の失敗を隠さない', async () => {
    const slow = deferred()
    server.save.mockReturnValueOnce(slow.promise).mockRejectedValue(new Error('期限切れ'))
    const first = save()
    await settle()
    patchDesign({ title: '2' }, '')
    const second = save()
    slow.resolve()
    await first
    await expect(second).rejects.toThrow('期限切れ')
    expect(dirty()).toBe(true)
  })
  it('保存中に移った先のダイアログを変更ありにしない', async () => {
    const slow = deferred()
    server.save.mockReturnValue(slow.promise)
    server.load.mockResolvedValue(emptyDesign('b'))
    const saved = save()
    await settle()
    await open('b')
    slow.resolve()
    await saved
    expect(current()?.id).toBe('b')
    expect(dirty()).toBe(false)
  })
  it('保存が終わってから削除する', async () => {
    const slow = deferred()
    const order: string[] = []
    server.save.mockImplementation(() => slow.promise.then(() => void order.push('save')))
    server.remove.mockImplementation(async () => void order.push('remove'))
    server.list.mockResolvedValueOnce([{ id: 'a' }]).mockResolvedValueOnce([{ id: 'a' }]).mockResolvedValue([])
    const saved = save()
    await settle()
    const removed = remove()
    await settle()
    slow.resolve()
    await Promise.all([saved, removed])
    expect(order).toEqual(['save', 'remove'])
    expect(current()).toBeNull()
  })
})

describe('fontName', () => {
  it('内蔵や別のフォントと重ならない名前にする', () => {
    expect(fontName('DotGothic16', 'u', {})).toBe('DotGothic16 (2)')
    expect(fontName('My', 'u', { My: 'u' })).toBe('My')
    expect(fontName('My', 'u', { My: 'v', 'My (2)': 'w' })).toBe('My (3)')
  })
})
