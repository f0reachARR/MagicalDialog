import { readDataUrl } from '../../components/files'
import { newId } from '../../model/presets'
import type { DesignElement } from '../../model/types'
import { decoded, fontName } from '../../render/assets'
import { isSkinSize } from '../../render/skins'
import { addElement, update } from '../../store/editor'
import { t } from '../../i18n'

const MAX_INITIAL = 128
const PIXEL_ART = 64
const MAX_SIZE = 2048

const fitted = (w: number, h: number) => {
  const ratio = Math.min(1, MAX_INITIAL / Math.max(w, h))
  return { w: Math.max(1, Math.round(w * ratio)), h: Math.max(1, Math.round(h * ratio)) }
}

/** コマ数を変えたときの枠の大きさ。手で大きさを決めた要素は、幅を保って高さだけ合わせる。 */
export function resizeForFrames(e: DesignElement, url: string | undefined, frames: number) {
  const image = url && decoded.get(url)
  if (!image) return {}
  const auto = fitted(image.width, image.height / (e.frames ?? 1))
  if (e.w === auto.w && e.h === auto.h) return fitted(image.width, image.height / frames)
  const h = Math.round((e.w * image.height) / frames / image.width)
  return { h: Math.min(MAX_SIZE, Math.max(1, h)) }
}

/** 差し替え後も同じコマ割りでよいか。1 コマの比率が前と違えば、別の並びの画像とみなす。 */
function sameFrames(old: HTMLImageElement | undefined, next: ImageBitmap, frames: number) {
  if (!old || next.height % frames) return false
  const ratio = (image: { width: number; height: number }) => image.height / frames / image.width
  return Math.abs(ratio(next) / ratio(old) - 1) < 0.02
}

/** 画像を取り込む。replace を指定すると、その要素の絵柄だけを差し替える。 */
export async function importImage(file: File, replace?: string) {
  const bitmap = await createImageBitmap(file).catch(() => {
    throw new Error(t.notAnImage(file.name))
  })
  const url = await readDataUrl(file)
  const key = newId()
  if (replace) {
    update((d) => ({
      ...d,
      images: { ...d.images, [key]: url },
      elements: d.elements.map((e) => {
        if (e.id !== replace) return e
        const keep = sameFrames(decoded.get(d.images[e.src ?? '']), bitmap, e.frames ?? 1)
        return { ...e, src: key, frames: keep ? e.frames : undefined }
      }),
    }))
    return
  }
  addElement(
    {
      id: newId(), type: 'image', name: file.name, src: key, fit: 'contain', pixelated: bitmap.width <= PIXEL_ART,
      x: 20, y: 20, ...fitted(bitmap.width, bitmap.height),
    },
    { images: { [key]: url } },
  )
}

/** スキンの画像を取り込み、指定した要素に使う。 */
export async function importSkin(file: File, element: string) {
  const bitmap = await createImageBitmap(file).catch(() => {
    throw new Error(t.notAnImage(file.name))
  })
  const url = await readDataUrl(file)
  // 中身はそのままサーバーに渡すので、拡張子だけが PNG のものも断る
  if (!isSkinSize(bitmap) || !url.includes(';base64,iVBORw0KGgo')) throw new Error(t.notASkin(file.name))
  const key = newId()
  update((d) => ({
    ...d,
    images: { ...d.images, [key]: url },
    elements: d.elements.map((e) => (e.id === element ? { ...e, src: key, player: undefined } : e)),
  }))
}

/** フォントを取り込み、指定した要素に使う。 */
export async function importFont(file: File, element: string) {
  const base = file.name.replace(/\.[^.]+$/, '').replace(/["\\]/g, '')
  const url = await readDataUrl(file)
  await new FontFace(base, `url(${url})`).load().catch(() => {
    throw new Error(t.notAFont(file.name))
  })
  update((d) => {
    const name = fontName(base, url, d.fonts)
    return {
      ...d,
      fonts: { ...d.fonts, [name]: url },
      elements: d.elements.map((e) => (e.id === element ? { ...e, font: name } : e)),
    }
  })
}
