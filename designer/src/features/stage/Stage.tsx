import { useMemo, useState } from 'react'
import { placeOnScreen, ROW, SCREENS, snapLiveY } from '../../model/geometry'
import { hitTest, isClickable, isTrigger } from '../../model/layers'
import { cellId, expand } from '../../model/lists'
import type { Design, DesignElement } from '../../model/types'
import { select, selectedElement, useEditor } from '../../store/editor'
import { useView } from '../../store/view'
import { DesignCanvas } from './DesignCanvas'
import { HANDLES } from './drag'
import { NativeWidgets } from './NativeWidgets'
import classes from './Stage.module.css'
import { useDrag } from './useDrag'
import { t } from '../../i18n'

const Baselines = ({ design, zoom }: { design: Design; zoom: number }) =>
  Array.from({ length: Math.floor((design.height - 8) / ROW) }, (_, i) => (
    <div key={i} className={classes.baseline} style={{ top: snapLiveY(4 + i * ROW) * zoom }} />
  ))

/** ゲーム画面に見立てた編集領域。 */
export function Stage({ design }: { design: Design }) {
  const { screen, zoom, showHits } = useView()
  const selected = useEditor(selectedElement)
  const [pointed, setPointed] = useState<string | null>(null)
  const { guides, handlers } = useDrag(design, zoom)
  const size = SCREENS[screen]
  const place = placeOnScreen(design, size)
  const px = (n: number) => n * zoom
  const box = (e: DesignElement) => ({ left: px(e.x), top: px(e.y), width: px(e.w), height: px(e.h) })
  // ホバー表示を編集している間は、カーソルの位置に関係なくその組を出しておく
  const editing = selected?.hoverOf ?? (selected && isTrigger(design, selected.id) ? selected.id : null)
  const trigger = design.elements.find((e) => e.id === editing)
  // 一覧は、最初の枠を編集し、全部の枠を描く
  const hover = trigger ? cellId(design, trigger) : pointed
  const shown = useMemo(() => expand(design), [design])

  return (
    <div className={classes.stage} onPointerDown={() => select(null)}>
      <div className={classes.screen} style={{ width: px(size.w), height: px(size.h) }}>
        <div className={classes.unavailable} style={{ height: px(place.header) }}>
          {t.titleArea}
        </div>
        <div
          className={classes.viewport}
          style={{ top: px(place.header), height: px(place.bottom - place.header), overflowY: place.scrolls ? 'auto' : 'hidden' }}
        >
          <div
            className={classes.canvas}
            style={{ left: px(place.x), top: px(place.y - place.header), width: px(design.width), height: px(design.height) }}
            onPointerMove={(event) => {
              const area = event.currentTarget.getBoundingClientRect()
              const hit = hitTest(shown, (event.clientX - area.left) / zoom, (event.clientY - area.top) / zoom)
              setPointed(hit?.id ?? null)
            }}
            onPointerLeave={() => setPointed(null)}
          >
            <DesignCanvas design={shown} zoom={zoom} hover={hover} />
            {design.elements
              .filter((e) => !e.hoverOf || e.hoverOf === editing)
              .map((e) => (
                <div
                  key={e.id}
                  className={classes.target}
                  data-selected={e.id === selected?.id || undefined}
                  data-locked={e.locked || undefined}
                  data-hit={(showHits && isClickable(e)) || undefined}
                  data-type={e.type}
                  style={box(e)}
                  {...handlers(e, 'move')}
                />
              ))}
            {selected && !selected.locked && (
              <div className={classes.handles} style={box(selected)}>
                {HANDLES.map((h) => (
                  <i key={h} className={classes.handle} data-handle={h} {...handlers(selected, h)} />
                ))}
              </div>
            )}
            {selected?.type === 'live' && <Baselines design={design} zoom={zoom} />}
            {guides.x !== null && <div className={classes.guideX} style={{ left: px(guides.x) }} />}
            {guides.y !== null && <div className={classes.guideY} style={{ top: px(guides.y) }} />}
            <NativeWidgets design={design} zoom={zoom} />
          </div>
        </div>
      </div>
    </div>
  )
}
