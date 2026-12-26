import type { Design, DesignElement } from '../model/types'
import { t } from '../i18n'

export const BUILTIN_FONTS = [
  { family: 'DotGothic16', label: t.fontPixel },
  { family: 'Noto Sans JP Variable', label: 'Noto Sans JP' },
  { family: 'RocknRoll One', label: 'RocknRoll One' },
]

/** 内蔵や取り込み済みの別のフォントと重ならない名前。同じファイルなら使い回す。 */
export function fontName(base: string, url: string, fonts: Record<string, string>): string {
  const taken = (name: string) => BUILTIN_FONTS.some((f) => f.family === name) || (name in fonts && fonts[name] !== url)
  let name = base
  for (let i = 2; taken(name); i++) name = `${base} (${i})`
  return name
}

const images = new Map<string, Promise<HTMLImageElement>>()
/** 読み込み済みの画像。描画は同期で行うため、間に合わなかったものは描かない。 */
export const decoded = new Map<string, HTMLImageElement>()
const fonts = new Map<string, { url: string; face: FontFace }>()

function loadImage(url: string): Promise<HTMLImageElement> {
  let promise = images.get(url)
  if (!promise) {
    promise = new Promise((resolve, reject) => {
      const img = new Image()
      img.onload = () => {
        decoded.set(url, img)
        resolve(img)
      }
      img.onerror = () => reject(new Error(t.imageUnreadable))
      img.src = url
    })
    images.set(url, promise)
  }
  return promise
}

export const fontSpec = (e: DesignElement) =>
  `${e.bold ? 700 : 400} ${e.size ?? 10}px "${e.font ?? BUILTIN_FONTS[0].family}", "Noto Sans JP Variable", sans-serif`

/** 描画に使う画像と、文字に必要なフォントの部分集合を読み込む。 */
export async function prepare(d: Design): Promise<void> {
  for (const [name, url] of Object.entries(d.fonts)) {
    const old = fonts.get(name)
    if (old?.url === url) continue
    const face = await new FontFace(name, `url(${url})`).load()
    // 別のダイアログが同じ名前で違うフォントを使っていることがある
    if (old) document.fonts.delete(old.face)
    document.fonts.add(face)
    fonts.set(name, { url, face })
  }
  await Promise.all(
    d.elements.flatMap((e): Promise<unknown>[] => {
      if (e.type === 'image' && e.src && d.images[e.src]) return [loadImage(d.images[e.src])]
      if (e.type === 'box' && e.text) return [document.fonts.load(fontSpec(e), e.text)]
      if (e.type === 'live' && e.text) return [document.fonts.load('8px "DotGothic16"', e.text)]
      return []
    }),
  )
}

