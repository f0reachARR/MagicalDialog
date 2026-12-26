import { Textarea } from '@mantine/core'
import { CheckField, ColorField, Hint, SegmentField } from '../../components/fields'
import { Section } from '../../components/Section'
import type { Design } from '../../model/types'
import { ALIGN, type FieldProps } from './shared'

export function LiveFields({ design, element: e, set }: FieldProps & { design: Design }) {
  const covered = design.elements.indexOf(e) < design.elements.findLastIndex((o) => o.type !== 'live' && !o.hoverOf)
  return (
    <Section title="動的テキスト">
      <Textarea label="内容" autosize minRows={2} value={e.text ?? ''} onChange={(ev) => set('text')(ev.currentTarget.value)} />
      <Hint>
        {'{player} {online} {max} {world} {level} {health} {ping} {x} {y} {z} {arg:名前}、%PlaceholderAPI%、MiniMessage の書式が使えます。'}
      </Hint>
      <ColorField label="色" value={e.color ?? '#ffffff'} onChange={set('color')} />
      <SegmentField label="揃え" value={e.align ?? 'left'} options={ALIGN} onChange={set('align')} />
      <CheckField label="影" value={e.shadow !== false} onChange={set('shadow')} />
      <Hint>ゲーム内のフォントで描くため、縦位置は 9px 刻みです。</Hint>
      {covered && <Hint warn>動的テキストは、重なり順に関係なく画像より手前に描かれます。</Hint>}
    </Section>
  )
}
