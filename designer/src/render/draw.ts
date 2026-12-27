import { PADDING, ROW } from '../model/geometry'
import { figureFrame } from '../model/figure'
import { frameAt } from '../model/layers'
import { layoutLive } from '../model/metrics'
import type { Design, DesignElement } from '../model/types'
import { decoded, fontSpec } from './assets'
import { drawFigure } from './figure'
import { isSkinSize } from './skins'

type Ctx = CanvasRenderingContext2D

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
  const lines = wrap(ctx, e.text, Math.max(1, e.w - inset * 2))
  // ドット文字がにじまないよう、書き始めを画像の画素に揃える
  const scale = ctx.getTransform().a
  const snap = (v: number) => Math.round(v * scale) / scale
  const free = (line: string) => e.w - inset * 2 - ctx.measureText(line).width
  const start = { left: 0, center: 0.5, right: 1 }[e.align ?? 'center']
  const height = lines.length * lineHeight
  const top =
    e.valign === 'top' ? e.y + inset : e.valign === 'bottom' ? e.y + e.h - inset - height : e.y + (e.h - height) / 2
  lines.forEach((line, i) => {
    const x = snap(e.x + inset + free(line) * start)
    const y = snap(top + i * lineHeight + lineHeight / 2 + size * 0.36)
    if (e.shadow) {
      const offset = snap(size / 16)
      ctx.fillStyle = 'rgba(0,0,0,.55)'
      ctx.fillText(line, x + offset, y + offset)
    }
    ctx.fillStyle = e.color ?? '#ffffff'
    ctx.fillText(line, x, y)
  })
}

/** 枠のすぐ内側に、1px の明るい線（左上）と暗い線（右下）を引く。 */
function drawBevel(ctx: Ctx, e: DesignElement, inset: number) {
  const x = e.x + inset
  const y = e.y + inset
  const w = e.w - inset * 2
  const h = e.h - inset * 2
  ctx.fillStyle = 'rgba(255,255,255,.28)'
  ctx.fillRect(x, y, w, 1)
  ctx.fillRect(x, y + 1, 1, h - 2)
  ctx.fillStyle = 'rgba(0,0,0,.35)'
  ctx.fillRect(x, y + h - 1, w, 1)
  ctx.fillRect(x + w - 1, y + 1, 1, h - 2)
}

function drawElement(ctx: Ctx, d: Design, e: DesignElement, tick: number) {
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
    if (e.bevel) drawBevel(ctx, e, sw)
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
      const source = img.height / (e.frames ?? 1)
      let { w, h } = e
      if (e.fit !== 'stretch') {
        const ratio = (e.fit === 'cover' ? Math.max : Math.min)(e.w / img.width, e.h / source)
        w = img.width * ratio
        h = source * ratio
      }
      const x = e.x + (e.w - w) / 2
      const y = e.y + (e.h - h) / 2
      ctx.drawImage(img, 0, frameAt(e, tick) * source, img.width, source, x, y, w, h)
    }
  }
  ctx.restore()
}

/** 渡した要素だけを、焼き込みと同じ解像度で描く。tick は動く画像の時刻。 */
export function surface(d: Design, elements: DesignElement[], tick = 0): HTMLCanvasElement {
  const canvas = document.createElement('canvas')
  canvas.width = d.width * d.scale
  canvas.height = d.height * d.scale
  const ctx = canvas.getContext('2d', { willReadFrequently: true })!
  ctx.scale(d.scale, d.scale)
  for (const e of elements) drawElement(ctx, d, e, tick)
  return canvas
}

/** 開くときに決まる画像の、仮の絵。 */
export function drawPicture(ctx: Ctx, e: DesignElement) {
  ctx.save()
  ctx.fillStyle = 'rgba(255,43,214,.3)'
  ctx.fillRect(e.x, e.y, e.w, e.h)
  ctx.strokeStyle = '#ff2bd6'
  ctx.lineWidth = 1
  ctx.strokeRect(e.x + 0.5, e.y + 0.5, e.w - 1, e.h - 1)
  ctx.beginPath()
  ctx.moveTo(e.x, e.y)
  ctx.lineTo(e.x + e.w, e.y + e.h)
  ctx.moveTo(e.x + e.w, e.y)
  ctx.lineTo(e.x, e.y + e.h)
  ctx.stroke()
  ctx.restore()
}

/** スキンの立体。ゲームの中で描かれるので、画像には焼き込まない。 */
export function drawSkin(ctx: Ctx, d: Design, e: DesignElement, tick: number) {
  const image = e.src ? decoded.get(d.images[e.src]) : null
  if (image === null || (image && isSkinSize(image))) drawFigure(ctx, figureFrame(d, e), image, !!e.spin, tick)
}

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
