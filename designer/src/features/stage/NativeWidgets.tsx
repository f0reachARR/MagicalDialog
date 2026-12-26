import { inputHeight } from '../../model/geometry'
import type { Design } from '../../model/types'
import classes from './Stage.module.css'

const SPACING = 10

/** キャンバスの下に並ぶ、バニラの入力欄とボタンの見本。 */
export function NativeWidgets({ design, zoom }: { design: Design; zoom: number }) {
  const px = (n: number) => n * zoom
  let below = design.height
  const inputs = design.inputs.map((input, i) => {
    const top = below + SPACING
    const height = inputHeight(input)
    below = top + height
    return (
      <div
        key={i}
        className={classes.native}
        style={{
          top: px(top), height: px(height), width: px(input.width),
          left: px((design.width - input.width) / 2), fontSize: px(8),
        }}
      >
        {input.label || input.key}
      </div>
    )
  })
  return (
    <>
      {inputs}
      {design.buttons.length > 0 && (
        <div
          className={classes.nativeButtons}
          style={{
            top: px(below + SPACING), gap: px(2), fontSize: px(8),
            gridTemplateColumns: `repeat(${Math.min(design.buttonColumns, design.buttons.length)}, auto)`,
          }}
        >
          {design.buttons.map((b, i) => (
            <div key={i} className={classes.nativeButton} style={{ width: px(b.width), height: px(20) }}>
              {b.label.replace(/<[^>]*>/g, '')}
            </div>
          ))}
        </div>
      )}
    </>
  )
}
