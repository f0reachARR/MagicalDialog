import { useEffect, useRef } from 'react'
import { notifyError } from '../../components/notify'
import { bakedElements, figures, frameAt, isAnimated, pictures } from '../../model/layers'
import type { Design } from '../../model/types'
import { prepare } from '../../render/assets'
import { drawLive, drawPicture, drawSkin, surface } from '../../render/draw'

const TICK_MS = 50

type Ctx = CanvasRenderingContext2D

interface Step {
  /** 時間で変わるか */
  moves: boolean
  draw(ctx: Ctx, tick: number): void
}

/** ゲーム側と同じく、焼き込み解像度の画像を最近傍で拡大縮小する。 */
function stamp(ctx: Ctx, image: HTMLCanvasElement) {
  ctx.setTransform(1, 0, 0, 1, 0, 0)
  ctx.imageSmoothingEnabled = false
  ctx.drawImage(image, 0, 0, ctx.canvas.width, ctx.canvas.height)
}

/** 続けて描く動かない部分を 1 枚にまとめ、毎回描き直さずに済ませる。 */
function settle({ width, height }: HTMLCanvasElement, scale: number, steps: Step[]): Step[] {
  const result: Step[] = []
  let still: Ctx | null = null
  for (const step of steps) {
    if (step.moves) {
      still = null
      result.push(step)
      continue
    }
    if (!still) {
      const canvas = document.createElement('canvas')
      canvas.width = width
      canvas.height = height
      still = canvas.getContext('2d')!
      result.push({ moves: false, draw: (ctx) => stamp(ctx, canvas) })
    }
    still.setTransform(scale, 0, 0, scale, 0, 0)
    step.draw(still, 0)
  }
  return result
}

/** ゲーム内と同じ順（画像、開くときに決まる画像、立体、動的テキスト、ホバー表示）に重ねたプレビュー。 */
export function DesignCanvas({ design, zoom, hover }: { design: Design; zoom: number; hover: string | null }) {
  const ref = useRef<HTMLCanvasElement>(null)
  const dpr = window.devicePixelRatio || 1

  useEffect(() => {
    let stale = false
    let request = 0
    const draw = () => {
      const canvas = ref.current
      if (stale || !canvas) return
      const k = zoom * dpr
      canvas.width = Math.round(design.width * k)
      canvas.height = Math.round(design.height * k)
      const ctx = canvas.getContext('2d')!
      const above = hover ? bakedElements(design, hover) : []
      const moving = above.filter(isAnimated)
      let cover = surface(design, above)
      const skins = (hoverOf?: string): Step[] =>
        figures(design, hoverOf).map((e) => ({ moves: !!e.spin, draw: (to, tick) => drawSkin(to, design, e, tick) }))
      const steps = settle(canvas, k, [
        { moves: false, draw: (to) => stamp(to, surface(design, bakedElements(design))) },
        { moves: false, draw: (to) => pictures(design).forEach((e) => drawPicture(to, e)) },
        ...skins(),
        { moves: false, draw: (to) => drawLive(to, design) },
        ...(hover ? [{ moves: moving.length > 0, draw: (to: Ctx) => stamp(to, cover) }, ...skins(hover)] : []),
      ])
      const paint = (tick: number) => {
        ctx.setTransform(1, 0, 0, 1, 0, 0)
        ctx.clearRect(0, 0, canvas.width, canvas.height)
        for (const step of steps) {
          ctx.setTransform(k, 0, 0, k, 0, 0)
          step.draw(ctx, tick)
        }
      }
      cancelAnimationFrame(request)
      const spinning = [...figures(design), ...(hover ? figures(design, hover) : [])].some((e) => e.spin)
      if (!spinning && !moving.length) return paint(0)
      let shown = ''
      const animate = () => {
        request = requestAnimationFrame(animate)
        // ゲームと同じく、カーソルを乗せた時刻に関係なく進む
        const tick = performance.now() / TICK_MS
        const frames = moving.map((e) => frameAt(e, Math.floor(tick))).join()
        if (frames !== shown) cover = surface(design, above, Math.floor(tick))
        if (frames !== shown || spinning) paint(tick)
        shown = frames
      }
      animate()
    }
    draw()
    prepare(design).then(draw, (e) => !stale && notifyError(e))
    return () => {
      stale = true
      cancelAnimationFrame(request)
    }
  }, [design, zoom, dpr, hover])

  return <canvas ref={ref} style={{ width: design.width * zoom, height: design.height * zoom }} />
}
