import { Button } from '@mantine/core'
import { CheckField, Hint, NumberField, SelectField } from '../../components/fields'
import { FilePicker } from '../../components/FilePicker'
import { Section } from '../../components/Section'
import { DEFAULT_FRAME_TICKS, isTooLarge, MAX_FRAMES } from '../../model/layers'
import { patchElement } from '../../store/editor'
import { importImage, resizeForFrames } from '../toolbar/assets'
import type { FieldProps } from './shared'
import { t } from '../../i18n'

/** どれも 1 コマが整数ティックになり、統合版でも同じ速さになる。 */
const SPEEDS = [20, 10, 5, 4, 2, 1]
const TICKS_PER_SECOND = 20

function AnimationFields({ design, element: e, set }: FieldProps) {
  const frames = e.frames ?? 1
  const ticks = e.frameTicks ?? DEFAULT_FRAME_TICKS
  // 手で書いたデザインには、一覧にない速さもある
  const speeds = [...new Set([...SPEEDS.map((fps) => TICKS_PER_SECOND / fps), ticks])].sort((a, b) => a - b)
  return (
    <Section title={t.animation}>
      <NumberField
        label={t.frames}
        value={frames}
        min={1}
        max={MAX_FRAMES}
        snap={Math.round}
        // 縦に並んだ全体の比率だった枠を、1 コマの比率に直す
        onChange={(n) => patchElement(e.id, { frames: n, ...resizeForFrames(e, design.images[e.src ?? ''], n) }, `${e.id}.frames`)}
      />
      {frames > 1 && (
        <SelectField
          label={t.framesPerSecond}
          value={String(ticks)}
          options={speeds.map((n) => [String(n), String(Math.round((TICKS_PER_SECOND / n) * 100) / 100)])}
          onChange={(v) => set('frameTicks')(Number(v))}
        />
      )}
      <Hint>{t.framesHint}</Hint>
      {isTooLarge(design, e) && <Hint warn>{t.framesTooLarge}</Hint>}
      {frames > 1 && !e.hoverOf && <Hint warn>{t.framesNeedHover}</Hint>}
    </Section>
  )
}

const PictureFields = ({ element: e, set }: FieldProps) => (
  <Section title={t.image}>
    <FilePicker accept="image/*" onPick={(file) => importImage(file, e.id)}>
      {(props) => <Button variant="default" {...props}>{t.replaceImage}</Button>}
    </FilePicker>
    <SelectField
      label={t.fit}
      value={e.fit ?? 'contain'}
      options={[['contain', t.fitContain], ['cover', t.fitCover], ['stretch', t.fitStretch]]}
      onChange={set('fit')}
    />
    <CheckField label={t.pixelated} value={!!e.pixelated} onChange={set('pixelated')} />
  </Section>
)

export const ImageFields = (props: FieldProps) => (
  <>
    <PictureFields {...props} />
    <AnimationFields {...props} />
  </>
)
