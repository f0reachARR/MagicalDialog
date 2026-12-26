import { readDataUrl } from '../../components/files'
import { newId } from '../../model/presets'
import { fontName } from '../../render/assets'
import { addElement, update } from '../../store/editor'
import { t } from '../../i18n'

const MAX_INITIAL = 128
const PIXEL_ART = 64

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
  const ratio = Math.min(1, MAX_INITIAL / Math.max(bitmap.width, bitmap.height))
  addElement(
    {
      id: newId(), type: 'image', name: file.name, src: key, fit: 'contain', pixelated: bitmap.width <= PIXEL_ART,
      x: 20, y: 20, w: bitmap.width * ratio, h: bitmap.height * ratio,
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
