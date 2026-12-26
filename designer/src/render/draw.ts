import { PADDING, ROW } from './geometry'
import { layoutLive } from './metrics'
import type { Design, DesignElement, Layer } from './types'

export const BUILTIN_FONTS = [
  { family: 'DotGothic16', label: 'DotGothic16（ドット）' },
  { family: 'Noto Sans JP Variable', label: 'Noto Sans JP' },
  { family: 'RocknRoll One', label: 'RocknRoll One' },
]

type Ctx = CanvasRenderingContext2D

const images = new Map<string, Promise<HTMLImageElement>>()
const decoded = new Map<string, HTMLImageElement>()
const fonts = new Map<string, string>()

function loadImage(url: string): Promise<HTMLImageElement> {
  let promise = images.get(url)
  if (!promise) {
    promise = new Promise((resolve, reject) => {
      const img = new Image()
      img.onload = () => {
        decoded.set(url, img)
        resolve(img)
      }
      img.onerror = () => reject(new Error('画像を読み込めません'))
      img.src = url
    })
    images.set(url, promise)
  }
  return promise
}

const fontSpec = (e: DesignElement) =>
  `${e.bold ? 700 : 400} ${e.size ?? 10}px "${e.font ?? BUILTIN_FONTS[0].family}", "Noto Sans JP Variable", sans-serif`

/** 描画に使う画像と、文字に必要なフォントの部分集合を読み込む。 */
export async function prepare(d: Design): Promise<void> {
  for (const [name, url] of Object.entries(d.fonts)) {
    if (fonts.get(name) === url) continue
    const face = await new FontFace(name, `url(${url})`).load()
    document.fonts.add(face)
    fonts.set(name, url)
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

function roundRect(ctx: Ctx, x: number, y: number, w: number, h: number, r: number) {
  ctx.beginPath()
  ctx.roundRect(x, y, w, h, Math.max(0, Math.min(r, w / 2, h / 2)))
}

function wrap(ctx: Ctx, text: string, width: number): string[] {
  const out: string[] = []
  for (const paragraph of text.split('\n')) {
    let line = ''
    for (const part of paragraph.match(/[\x21-\x7e]+|[^\x21-\x7e]/gu) ?? []) {
      if (line && ctx.measureText(line + part).width > width) {
        out.push(line.trimEnd())
        line = part.trimStart()
      } else {
        line += part
      }
    }
    out.push(line)
  }
  return out
}

function drawText(ctx: Ctx, e: DesignElement) {
  if (!e.text) return
  const size = e.size ?? 10
  const lineHeight = size * 1.25
  const inset = (e.strokeWidth ?? 0) + (e.fill || e.stroke ? 3 : 0)
  ctx.font = fontSpec(e)
  ctx.textBaseline = 'alphabetic'
  ctx.textAlign = e.align ?? 'center'
  const lines = wrap(ctx, e.text, Math.max(1, e.w - inset * 2))
  const x = e.align === 'left' ? e.x + inset : e.align === 'right' ? e.x + e.w - inset : e.x + e.w / 2
  const height = lines.length * lineHeight
  const top =
    e.valign === 'top' ? e.y + inset : e.valign === 'bottom' ? e.y + e.h - inset - height : e.y + (e.h - height) / 2
  lines.forEach((line, i) => {
    const y = top + i * lineHeight + lineHeight / 2 + size * 0.36
    if (e.shadow) {
      const offset = Math.max(1, size / 12)
      ctx.fillStyle = 'rgba(0,0,0,.55)'
      ctx.fillText(line, x + offset, y + offset)
    }
    ctx.fillStyle = e.color ?? '#ffffff'
    ctx.fillText(line, x, y)
  })
}

function drawElement(ctx: Ctx, d: Design, e: DesignElement) {
  ctx.save()
  ctx.globalAlpha = e.opacity ?? 1
  if (e.type === 'box') {
    const sw = e.stroke ? (e.strokeWidth ?? 1) : 0
    if (e.fill) {
      roundRect(ctx, e.x, e.y, e.w, e.h, e.radius ?? 0)
      if (e.fill2) {
        const gradient = ctx.createLinearGradient(0, e.y, 0, e.y + e.h)
        gradient.addColorStop(0, e.fill)
        gradient.addColorStop(1, e.fill2)
        ctx.fillStyle = gradient
      } else {
        ctx.fillStyle = e.fill
      }
      ctx.fill()
    }
    if (e.stroke && sw > 0) {
      roundRect(ctx, e.x + sw / 2, e.y + sw / 2, e.w - sw, e.h - sw, (e.radius ?? 0) - sw / 2)
      ctx.lineWidth = sw
      ctx.strokeStyle = e.stroke
      ctx.stroke()
    }
    ctx.beginPath()
    ctx.rect(e.x, e.y, e.w, e.h)
    ctx.clip()
    drawText(ctx, e)
  } else if (e.type === 'image' && e.src) {
    const img = decoded.get(d.images[e.src])
    if (img) {
      ctx.beginPath()
      ctx.rect(e.x, e.y, e.w, e.h)
      ctx.clip()
      ctx.imageSmoothingEnabled = !e.pixelated
      ctx.imageSmoothingQuality = 'high'
      let { w, h } = e
      if (e.fit !== 'stretch') {
        const ratio = (e.fit === 'cover' ? Math.max : Math.min)(e.w / img.width, e.h / img.height)
        w = img.width * ratio
        h = img.height * ratio
      }
      ctx.drawImage(img, e.x + (e.w - w) / 2, e.y + (e.h - h) / 2, w, h)
    }
  }
  ctx.restore()
}

const isBaked = (e: DesignElement) => e.type === 'box' || e.type === 'image'

function surface(d: Design, elements: DesignElement[]): HTMLCanvasElement {
  const canvas = document.createElement('canvas')
  canvas.width = d.width * d.scale
  canvas.height = d.height * d.scale
  const ctx = canvas.getContext('2d', { willReadFrequently: true })!
  ctx.scale(d.scale, d.scale)
  for (const e of elements) drawElement(ctx, d, e)
  return canvas
}

export const flatten = (d: Design) => surface(d, d.elements.filter(isBaked))

/** 動的テキストの見本。文字の形は近似だが、送り幅と折り返しはゲーム内と一致する。 */
export function drawLive(ctx: Ctx, d: Design) {
  for (const e of d.elements) {
    if (e.type !== 'live') continue
    const left = Math.max(PADDING, e.x)
    const right = Math.min(d.width - PADDING, e.x + e.w)
    if (right <= left) continue
    ctx.font = '8px "DotGothic16"'
    ctx.textBaseline = 'alphabetic'
    ctx.textAlign = 'center'
    layoutLive(e.text ?? '', right - left, Math.max(1, Math.floor(e.h / ROW))).forEach((line, i) => {
      const y = e.y + i * ROW + 7
      if (y > d.height) return
      const free = right - left - line.reduce((sum, c) => sum + c.width, 0)
      let x = left + (e.align === 'center' ? Math.floor(free / 2) : e.align === 'right' ? Math.floor(free) : 0)
      for (const { char, width } of line) {
        const cx = x + (width - 1) / 2
        if (e.shadow !== false) {
          ctx.fillStyle = 'rgba(0,0,0,.6)'
          ctx.fillText(char, cx + 0.7, y + 0.7)
        }
        ctx.fillStyle = e.color ?? '#ffffff'
        ctx.fillText(char, cx, y)
        x += width
      }
    })
  }
}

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

/** 表示条件のない要素が続く間は 1 枚にまとめ、条件付きの要素は 1 枚ずつに分ける。 */
export function groupLayers(elements: DesignElement[]): { element?: string; members: DesignElement[] }[] {
  const groups: { element?: string; members: DesignElement[] }[] = []
  for (const e of elements.filter(isBaked)) {
    const last = groups.at(-1)
    if (e.when) groups.push({ element: e.id, members: [e] })
    else if (last && !last.element) last.members.push(e)
    else groups.push({ members: [e] })
  }
  return groups
}

export async function bake(d: Design): Promise<{ design: Design; baked: Record<string, string> }> {
  await prepare(d)
  const layers: Layer[] = []
  const baked: Record<string, string> = {}
  for (const group of groupLayers(d.elements)) {
    const canvas = surface(d, group.members)
    const box = bounds(canvas, d.scale)
    if (!box) continue
    const out = document.createElement('canvas')
    out.width = box.w * d.scale
    out.height = box.h * d.scale
    out.getContext('2d')!.drawImage(canvas, -box.x * d.scale, -box.y * d.scale)
    const key = `l${layers.length}`
    baked[key] = out.toDataURL('image/png')
    layers.push({ key, ...box, ...(group.element ? { element: group.element } : {}) })
  }
  const usedImages = new Set(d.elements.map((e) => e.src))
  const usedFonts = new Set(d.elements.map((e) => e.font))
  const keep = (all: Record<string, string>, used: Set<string | undefined>) =>
    Object.fromEntries(Object.entries(all).filter(([key]) => used.has(key)))
  return {
    design: { ...d, layers, images: keep(d.images, usedImages), fonts: keep(d.fonts, usedFonts) },
    baked,
  }
}
