import { useEffect, useRef, useState, type PointerEvent } from 'react'
import { inputHeight, normalize, placeOnScreen, ROW, snapLiveY } from './geometry'
import { drawLive, flatten, prepare } from './render'
import type { Design, DesignElement } from './types'

const HANDLES = ['nw', 'n', 'ne', 'e', 'se', 's', 'sw', 'w'] as const
type Handle = (typeof HANDLES)[number]
const SNAP = 3

interface Drag {
  mode: 'move' | Handle
  startX: number
  startY: number
  origin: DesignElement
  key: string
}

interface Props {
  design: Design
  selected: string | null
  screen: { w: number; h: number }
  zoom: number
  showHits: boolean
  onSelect: (id: string | null) => void
  onChange: (e: DesignElement, key: string) => void
  onError: (message: string) => void
}

/** 他の要素とキャンバスの端・中央に寄せる。吸着した位置は案内線として返す。 */
function snapAxis(edges: number[], targets: number[]): { delta: number; line: number | null } {
  let best = { delta: 0, line: null as number | null, distance: SNAP + 1 }
  for (const edge of edges) {
    for (const target of targets) {
      const distance = Math.abs(target - edge)
      if (distance < best.distance) best = { delta: target - edge, line: target, distance }
    }
  }
  return best
}

export function Stage(props: Props) {
  const { design, screen, zoom, selected } = props
  const canvasRef = useRef<HTMLCanvasElement>(null)
  const drag = useRef<Drag | null>(null)
  const [guides, setGuides] = useState<{ x: number | null; y: number | null }>({ x: null, y: null })
  const place = placeOnScreen(design, screen)
  const dpr = window.devicePixelRatio || 1

  const { onError } = props
  useEffect(() => {
    let stale = false
    const draw = () => {
      const canvas = canvasRef.current
      if (stale || !canvas) return
      const k = zoom * dpr
      canvas.width = Math.round(design.width * k)
      canvas.height = Math.round(design.height * k)
      const ctx = canvas.getContext('2d')!
      // ゲーム側と同じく、焼き込み解像度の画像を最近傍で拡大縮小する
      ctx.imageSmoothingEnabled = false
      ctx.drawImage(flatten(design), 0, 0, canvas.width, canvas.height)
      ctx.scale(k, k)
      drawLive(ctx, design)
    }
    draw()
    prepare(design).then(draw, (e: Error) => !stale && onError(e.message))
    return () => {
      stale = true
    }
  }, [design, zoom, dpr, onError])

  const start = (event: PointerEvent, element: DesignElement, mode: Drag['mode']) => {
    if (event.button !== 0) return
    event.stopPropagation()
    props.onSelect(element.id)
    if (element.locked) return
    event.currentTarget.setPointerCapture(event.pointerId)
    drag.current = { mode, startX: event.clientX, startY: event.clientY, origin: element, key: `drag${event.timeStamp}` }
  }

  const move = (event: PointerEvent) => {
    const d = drag.current
    if (!d) return
    const dx = (event.clientX - d.startX) / zoom
    const dy = (event.clientY - d.startY) / zoom
    if (Math.abs(dx) < 0.5 && Math.abs(dy) < 0.5) return
    const o = d.origin
    let { x, y, w, h } = o
    if (d.mode === 'move') {
      x += dx
      y += dy
    } else {
      if (d.mode.includes('e')) w += dx
      if (d.mode.includes('s')) h += dy
      if (d.mode.includes('w')) {
        x += Math.min(dx, o.w - 1)
        w -= Math.min(dx, o.w - 1)
      }
      if (d.mode.includes('n')) {
        y += Math.min(dy, o.h - 1)
        h -= Math.min(dy, o.h - 1)
      }
    }
    const next = { x: null as number | null, y: null as number | null }
    if (!event.altKey) {
      const others = design.elements.filter((e) => e.id !== o.id)
      const tx = [0, design.width / 2, design.width, ...others.flatMap((e) => [e.x, e.x + e.w])]
      const ty = [0, design.height / 2, design.height, ...others.flatMap((e) => [e.y, e.y + e.h])]
      if (d.mode === 'move') {
        const sx = snapAxis([x, x + w / 2, x + w], tx)
        const sy = snapAxis([y, y + h / 2, y + h], ty)
        x += sx.delta
        next.x = sx.line
        if (o.type !== 'live') {
          y += sy.delta
          next.y = sy.line
        }
      } else {
        if (d.mode.includes('e')) {
          const s = snapAxis([x + w], tx)
          w += s.delta
          next.x = s.line
        }
        if (d.mode.includes('w')) {
          const s = snapAxis([x], tx)
          x += s.delta
          w -= s.delta
          next.x = s.line
        }
        if (o.type !== 'live' && d.mode.includes('s')) {
          const s = snapAxis([y + h], ty)
          h += s.delta
          next.y = s.line
        }
        if (o.type !== 'live' && d.mode.includes('n')) {
          const s = snapAxis([y], ty)
          y += s.delta
          h -= s.delta
          next.y = s.line
        }
      }
    }
    setGuides(next)
    props.onChange(normalize({ ...o, x, y, w, h }), d.key)
  }

  const end = () => {
    drag.current = null
    setGuides({ x: null, y: null })
  }

  const px = (n: number) => n * zoom
  let below = design.height
  const current = design.elements.find((e) => e.id === selected)
  return (
    <div className="stage" onPointerDown={() => props.onSelect(null)}>
      <div className="screen" style={{ width: px(screen.w), height: px(screen.h) }}>
        <div className="unavailable" style={{ height: px(place.header) }}>
          タイトル領域（使えません）
        </div>
        <div
          className="viewport"
          style={{ top: px(place.header), height: px(place.bottom - place.header), overflowY: place.scrolls ? 'auto' : 'hidden' }}
        >
          <div
            className="canvas"
            style={{
              left: px(place.x),
              top: px(place.y - place.header),
              width: px(design.width),
              height: px(design.height),
            }}
          >
            <canvas ref={canvasRef} style={{ width: px(design.width), height: px(design.height) }} />
            {design.elements.map((e) => (
              <div
                key={e.id}
                className={`target ${e.id === selected ? 'selected' : ''} ${e.locked ? 'locked' : ''} ${
                  props.showHits && (e.action ?? { type: 'none' }).type !== 'none' ? 'hit' : ''
                } ${e.type === 'hotspot' ? 'hotspot' : ''}`}
                style={{ left: px(e.x), top: px(e.y), width: px(e.w), height: px(e.h) }}
                onPointerDown={(event) => start(event, e, 'move')}
                onPointerMove={move}
                onPointerUp={end}
                onPointerCancel={end}
              />
            ))}
            {current && !current.locked && (
              <div
                className="handles"
                style={{ left: px(current.x), top: px(current.y), width: px(current.w), height: px(current.h) }}
              >
                {HANDLES.map((h) => (
                  <i
                    key={h}
                    className={`handle ${h}`}
                    onPointerDown={(event) => start(event, current, h)}
                    onPointerMove={move}
                    onPointerUp={end}
                    onPointerCancel={end}
                  />
                ))}
              </div>
            )}
            {current?.type === 'live' &&
              Array.from({ length: Math.floor((design.height - 8) / ROW) }, (_, i) => (
                <div key={i} className="baseline" style={{ top: px(snapLiveY(4 + i * ROW)) }} />
              ))}
            {guides.x !== null && <div className="guide x" style={{ left: px(guides.x) }} />}
            {guides.y !== null && <div className="guide y" style={{ top: px(guides.y) }} />}
            {design.inputs.map((input) => {
              const top = below + 10
              const height = inputHeight(input)
              below = top + height
              return (
                <div
                  key={input.key}
                  className="native"
                  style={{
                    top: px(top), height: px(height), width: px(input.width),
                    left: px((design.width - input.width) / 2), fontSize: px(8),
                  }}
                >
                  {input.label || input.key}
                </div>
              )
            })}
            {design.buttons.length > 0 && (
              <div
                className="native-buttons"
                style={{
                  top: px(below + 10), gap: px(2), fontSize: px(8),
                  gridTemplateColumns: `repeat(${Math.min(design.buttonColumns, design.buttons.length)}, auto)`,
                }}
              >
                {design.buttons.map((b, i) => (
                  <div key={i} className="native button" style={{ width: px(b.width), height: px(20) }}>
                    {b.label.replace(/<[^>]*>/g, '')}
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  )
}
