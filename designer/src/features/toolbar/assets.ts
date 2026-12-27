import { readDataUrl } from '../../components/files'
import { newId } from '../../model/presets'
import { decoded, fontName } from '../../render/assets'
import { addElement, update } from '../../store/editor'
import { t } from '../../i18n'

const MAX_INITIAL = 128
const PIXEL_ART = 64

const fitted = (w: number, h: number) => {
  const ratio = Math.min(1, MAX_INITIAL / Math.max(w, h))
  return { w: Math.max(1, Math.round(w * ratio)), h: Math.max(1, Math.round(h * ratio)) }
}

/** 縦に frames コマ並んだ画像の、1 コマに合う大きさ。まだ読み込めていなければ変えない。 */
export function sizeOf(url: string | undefined, frames: number) {
  const image = url && decoded.get(url)
  return image ? fitted(image.width, image.height / frames) : {}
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
      elements: d.elements.map((e) => (e.id === replace ? { ...e, src: key } : e)),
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
