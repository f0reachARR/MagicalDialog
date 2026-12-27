import { useEffect, useRef } from 'react'
import { notifyError } from '../../components/notify'
import { bakedElements, frameAt, isAnimated } from '../../model/layers'
import type { Design } from '../../model/types'
import { prepare } from '../../render/assets'
import { drawLive, surface } from '../../render/draw'

const TICK_MS = 50

/** ゲーム内と同じ順（画像、動的テキスト、ホバー表示）に重ねたプレビュー。 */
export function DesignCanvas({ design, zoom, hover }: { design: Design; zoom: number; hover: string | null }) {
  const ref = useRef<HTMLCanvasElement>(null)
  const dpr = window.devicePixelRatio || 1

  useEffect(() => {
    let stale = false
    let timer = 0
    const draw = () => {
      const canvas = ref.current
      if (stale || !canvas) return
      const k = zoom * dpr
      canvas.width = Math.round(design.width * k)
      canvas.height = Math.round(design.height * k)
      const ctx = canvas.getContext('2d')!
      // ゲーム側と同じく、焼き込み解像度の画像を最近傍で拡大縮小する
      const stamp = (hoverOf?: string, tick = 0) => {
        ctx.imageSmoothingEnabled = false
        ctx.drawImage(surface(design, bakedElements(design, hoverOf), tick), 0, 0, canvas.width, canvas.height)
      }
      stamp()
      ctx.save()
      ctx.scale(k, k)
      drawLive(ctx, design)
      ctx.restore()
      if (!hover) return
      const moving = bakedElements(design, hover).filter(isAnimated)
      if (!moving.length) return stamp(hover)
      const still = document.createElement('canvas')
      still.width = canvas.width
      still.height = canvas.height
      still.getContext('2d')!.drawImage(canvas, 0, 0)
      let shown = ''
      const animate = () => {
        // ゲームと同じく、カーソルを乗せた時刻に関係なく進む
        const tick = Math.floor(performance.now() / TICK_MS)
        const frames = moving.map((e) => frameAt(e, tick)).join()
        if (frames === shown) return
        shown = frames
        ctx.clearRect(0, 0, canvas.width, canvas.height)
        ctx.drawImage(still, 0, 0)
        stamp(hover, tick)
      }
      animate()
      clearInterval(timer)
      timer = window.setInterval(animate, TICK_MS)
    }
    draw()
    prepare(design).then(draw, (e) => !stale && notifyError(e))
    return () => {
      stale = true
      clearInterval(timer)
    }
  }, [design, zoom, dpr, hover])

  return <canvas ref={ref} style={{ width: design.width * zoom, height: design.height * zoom }} />
}
