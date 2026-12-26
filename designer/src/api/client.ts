import type { Design, DialogSummary, Meta } from '../model/types'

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

async function call<T>(method: string, path: string, body?: unknown): Promise<T> {
  let res: Response
  try {
    res = await fetch(`api/${path}`, {
      method,
      headers: { Authorization: `Bearer ${sessionStorage.getItem('token') ?? ''}` },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new Error('サーバーに接続できません。Minecraft サーバーが起動しているか確認してください')
  }
  const json = await res.json().catch(() => null)
  if (!res.ok) throw new Error(json?.error ?? `サーバーがエラーを返しました（${res.status}）`)
  return json as T
}

export const api = {
  meta: () => call<Meta>('GET', 'meta'),
  list: () => call<DialogSummary[]>('GET', 'dialogs'),
  load: (id: string) => call<Design>('GET', `dialogs/${id}`),
  save: (design: Design, baked: Record<string, string>) => call('PUT', `dialogs/${design.id}`, { design, baked }),
  remove: (id: string) => call('DELETE', `dialogs/${id}`),
  show: (id: string, player: string) => call('POST', `dialogs/${id}/show`, { player }),
}
