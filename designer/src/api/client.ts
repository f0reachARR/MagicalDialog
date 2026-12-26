import type { Design, DialogSummary, Meta } from '../model/types'

function readToken(): string {
  const match = location.hash.match(/token=([\w-]+)/)
  if (match) {
    sessionStorage.setItem('token', match[1])
    // 画面共有やブックマークで漏れないよう、アドレス欄から消す
    history.replaceState(null, '', location.pathname)
  }
  return sessionStorage.getItem('token') ?? ''
}

const token = readToken()

async function call<T>(method: string, path: string, body?: unknown): Promise<T> {
  let res: Response
  try {
    res = await fetch(`api/${path}`, {
      method,
      headers: { Authorization: `Bearer ${token}` },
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
