import { useRef, useState, type PointerEvent } from 'react'
import type { Design, DesignElement } from '../../model/types'
import { patchElement, select } from '../../store/editor'
import { applyDrag, NO_GUIDES, type DragMode } from './drag'

interface Drag {
  mode: DragMode
  startX: number
  startY: number
  origin: DesignElement
  /** 1 回のドラッグを、取り消しの 1 手にまとめるための目印 */
  key: string
}

export function useDrag(design: Design, zoom: number) {
  const drag = useRef<Drag | null>(null)
  const [guides, setGuides] = useState(NO_GUIDES)

  const start = (event: PointerEvent, element: DesignElement, mode: DragMode) => {
    if (event.button !== 0) return
    event.stopPropagation()
    select(element.id)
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
    const { element, guides: next } = applyDrag(design, d.origin, d.mode, dx, dy, !event.altKey)
    setGuides(next)
    patchElement(element.id, { x: element.x, y: element.y, w: element.w, h: element.h }, d.key)
  }

  const end = () => {
    drag.current = null
    setGuides(NO_GUIDES)
  }

  const handlers = (element: DesignElement, mode: DragMode) => ({
    onPointerDown: (event: PointerEvent) => start(event, element, mode),
    onPointerMove: move,
    onPointerUp: end,
    onPointerCancel: end,
  })

  return { guides, handlers }
}
