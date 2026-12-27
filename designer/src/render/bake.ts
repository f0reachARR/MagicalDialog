import { DEFAULT_FRAME_TICKS, groupLayers, isAnimated } from '../model/layers'
import type { Design, Layer } from '../model/types'
import { decoded, prepare } from './assets'
import { surface } from './draw'
import { toSkin } from './skins'

/** 描画が残っている範囲を GUI ピクセル単位で求める。空なら null。 */
function bounds(canvas: HTMLCanvasElement, scale: number) {
  const { width, height } = canvas
  const data = canvas.getContext('2d')!.getImageData(0, 0, width, height).data
  let x0 = width
  let y0 = height
  let x1 = -1
  let y1 = -1
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      // 不透明度 0.1 未満はゲーム側で描かれない
      if (data[(y * width + x) * 4 + 3] < 26) continue
      if (x < x0) x0 = x
      if (x > x1) x1 = x
      if (y < y0) y0 = y
      if (y > y1) y1 = y
    }
  }
  if (x1 < 0) return null
  const x = Math.floor(x0 / scale)
  const y = Math.floor(y0 / scale)
  return { x, y, w: Math.ceil((x1 + 1) / scale) - x, h: Math.ceil((y1 + 1) / scale) - y }
}

type Box = NonNullable<ReturnType<typeof bounds>>

const union = (a: Box | null, b: Box | null): Box | null => {
  if (!a || !b) return a ?? b
  const x = Math.min(a.x, b.x)
  const y = Math.min(a.y, b.y)
  return { x, y, w: Math.max(a.x + a.w, b.x + b.w) - x, h: Math.max(a.y + a.h, b.y + b.h) - y }
}

/** 要素を画像に焼き込む。使っていない画像とフォントは取り除く。 */
export async function bake(d: Design): Promise<{ design: Design; baked: Record<string, string> }> {
  await prepare(d)
  const layers: Layer[] = []
  const baked: Record<string, string> = {}
  for (const group of groupLayers(d)) {
    const [first] = group.members
    const frames = isAnimated(first) ? first.frames! : 1
    const frameTicks = first.frameTicks ?? DEFAULT_FRAME_TICKS
    const draw = (i: number) => surface(d, group.members, i * frameTicks)
    let box: Box | null = null
    for (let i = 0; i < frames; i++) box = union(box, bounds(draw(i), d.scale))
    if (!box) continue
    const out = document.createElement('canvas')
    out.width = box.w * d.scale
    out.height = box.h * d.scale * frames
    const ctx = out.getContext('2d')!
    const [w, h] = [out.width, box.h * d.scale]
    // 動く画像は、どのコマも同じ範囲で切り抜いて縦に並べる
    for (let i = 0; i < frames; i++) ctx.drawImage(draw(i), box.x * d.scale, box.y * d.scale, w, h, 0, i * h, w, h)
    const key = `l${layers.length}`
    baked[key] = out.toDataURL('image/png')
    layers.push({
      key,
      ...box,
      ...(group.element && { element: group.element }),
      ...(group.hover && { hover: group.hover }),
      ...(frames > 1 && { frames, frameTicks }),
    })
  }
  // 同じ画像を使う立体が複数あっても、スキンは 1 枚だけ渡す
  const skins = new Map<string, string>()
  const elements = d.elements.map(({ skin: _, ...e }) => {
    if (e.type !== 'figure' || !e.src) return e
    let key = skins.get(e.src)
    const skin = toSkin(decoded.get(d.images[e.src]))
    if (!key && skin) {
      key = `s${skins.size}`
      skins.set(e.src, key)
      baked[key] = skin.canvas.toDataURL('image/png')
    }
    return { ...e, skin: key }
  })
  const usedImages = new Set(d.elements.map((e) => e.src))
  const usedFonts = new Set(d.elements.map((e) => e.font))
  const keep = (all: Record<string, string>, used: Set<string | undefined>) =>
    Object.fromEntries(Object.entries(all).filter(([key]) => used.has(key)))
  return {
    design: { ...d, elements, layers, images: keep(d.images, usedImages), fonts: keep(d.fonts, usedFonts) },
    baked,
  }
}
