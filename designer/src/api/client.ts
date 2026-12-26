import type { Design, DialogSummary, Meta } from '../model/types'
import { language, t } from '../i18n'

/** 発行し直したリンクを開いたタブから、編集中のタブへ渡す。 */
const tabs = new BroadcastChannel('token')

const storeToken = (token: string) => sessionStorage.setItem('token', token)

function readHash() {
  const match = location.hash.match(/token=([\w-]+)/)
  if (!match) return
  storeToken(match[1])
  tabs.postMessage(match[1])
  // 画面共有やブックマークで漏れないよう、アドレス欄から消す
  history.replaceState(null, '', location.pathname)
}

readHash()
// 同じタブで新しいリンクを開いても、# の後ろだけの違いではページが読み込み直されない
window.addEventListener('hashchange', readHash)
tabs.onmessage = (event: MessageEvent<string>) => storeToken(event.data)

/** サーバーが受け取る上限。超えると応答の前に切断されることがあるので、送る前に確かめる。 */
const MAX_BODY = 48 * 1024 * 1024

/** 編集を始めた後に、別の画面から同じダイアログが変更されていた。 */
export class ConflictError extends Error {}

async function send(method: string, path: string, body?: unknown, version?: string): Promise<Response> {
  const text = body === undefined ? undefined : new Blob([JSON.stringify(body)])
  if (text && text.size > MAX_BODY) {
    throw new Error(t.tooLarge(Math.ceil(text.size / 1024 / 1024)))
  }
  let res: Response
  try {
    res = await fetch(`api/${path}`, {
      method,
      headers: {
        'Accept-Language': language,
        Authorization: `Bearer ${sessionStorage.getItem('token') ?? ''}`,
        ...(version !== undefined && { 'Dialog-Version': version }),
      },
      body: text,
    })
  } catch {
    throw new Error(t.noConnection)
  }
  if (res.ok) return res
  const message = (await res.json().catch(() => null))?.error ?? t.serverError(res.status)
  throw res.status === 409 ? new ConflictError(message) : new Error(message)
}

const call = async <T>(method: string, path: string, body?: unknown, version?: string): Promise<T> =>
  (await send(method, path, body, version)).json()

export const api = {
  meta: () => call<Meta>('GET', 'meta'),
  list: () => call<DialogSummary[]>('GET', 'dialogs'),
  load: async (id: string) => {
    const res = await send('GET', `dialogs/${id}`)
    return { design: (await res.json()) as Design, version: res.headers.get('Dialog-Version') ?? '' }
  },
  /** version は読み込んだときの値。新規なら空、確かめずに上書きするなら * */
  save: (design: Design, baked: Record<string, string>, version: string) =>
    call<{ version: string }>('PUT', `dialogs/${design.id}`, { design, baked }, version),
  remove: (id: string) => call('DELETE', `dialogs/${id}`),
  show: (id: string, player: string) => call('POST', `dialogs/${id}/show`, { player }),
}
