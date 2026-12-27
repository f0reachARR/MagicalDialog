import { useEffect, useRef } from 'react'
import { notifyError } from '../../components/notify'
import { bakedElements, figures, frameAt, isAnimated } from '../../model/layers'
import type { Design } from '../../model/types'
import { prepare } from '../../render/assets'
import { drawFigures, drawLive, surface } from '../../render/draw'

const TICK_MS = 50

/** ゲーム内と同じ順（画像、立体、動的テキスト、ホバー表示）に重ねたプレビュー。 */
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
      const base = surface(design, bakedElements(design))
      const above = hover ? bakedElements(design, hover) : []
      const moving = above.filter(isAnimated)
      let cover = surface(design, above)
      // ゲーム側と同じく、焼き込み解像度の画像を最近傍で拡大縮小する
      const stamp = (image: HTMLCanvasElement) => {
        ctx.imageSmoothingEnabled = false
        ctx.drawImage(image, 0, 0, canvas.width, canvas.height)
      }
      const paint = (tick: number) => {
        ctx.setTransform(1, 0, 0, 1, 0, 0)
        ctx.clearRect(0, 0, canvas.width, canvas.height)
        stamp(base)
        ctx.scale(k, k)
        drawFigures(ctx, design, undefined, tick)
        drawLive(ctx, design)
        if (!hover) return
        ctx.setTransform(1, 0, 0, 1, 0, 0)
        stamp(cover)
        ctx.scale(k, k)
        drawFigures(ctx, design, hover, tick)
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
