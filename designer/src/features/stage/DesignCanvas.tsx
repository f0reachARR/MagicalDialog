import { useEffect, useRef } from 'react'
import { notifyError } from '../../components/notify'
import { bakedElements } from '../../model/layers'
import type { Design } from '../../model/types'
import { prepare } from '../../render/assets'
import { drawLive, surface } from '../../render/draw'

/** ゲーム内と同じ順（画像、動的テキスト、ホバー表示）に重ねたプレビュー。 */
export function DesignCanvas({ design, zoom, hover }: { design: Design; zoom: number; hover: string | null }) {
  const ref = useRef<HTMLCanvasElement>(null)
  const dpr = window.devicePixelRatio || 1

  useEffect(() => {
    let stale = false
    const draw = () => {
      const canvas = ref.current
      if (stale || !canvas) return
      const k = zoom * dpr
      canvas.width = Math.round(design.width * k)
      canvas.height = Math.round(design.height * k)
      const ctx = canvas.getContext('2d')!
      // ゲーム側と同じく、焼き込み解像度の画像を最近傍で拡大縮小する
      const stamp = (hoverOf?: string) => {
        ctx.imageSmoothingEnabled = false
        ctx.drawImage(surface(design, bakedElements(design, hoverOf)), 0, 0, canvas.width, canvas.height)
      }
      stamp()
      ctx.save()
      ctx.scale(k, k)
      drawLive(ctx, design)
      ctx.restore()
      if (hover) stamp(hover)
    }
    draw()
    prepare(design).then(draw, (e) => !stale && notifyError(e))
    return () => {
      stale = true
    }
  }, [design, zoom, dpr, hover])

  return <canvas ref={ref} style={{ width: design.width * zoom, height: design.height * zoom }} />
}
