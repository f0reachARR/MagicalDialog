import { Textarea } from '@mantine/core'
import { CheckField, ColorField, Hint, SegmentField } from '../../components/fields'
import { Section } from '../../components/Section'
import type { Design } from '../../model/types'
import { ALIGN, type FieldProps } from './shared'
import { t } from '../../i18n'

export function LiveFields({ design, element: e, set }: FieldProps & { design: Design }) {
  const covered = design.elements.indexOf(e) < design.elements.findLastIndex((o) => o.type !== 'live' && !o.hoverOf)
  return (
    <Section title={t.liveText}>
      <Textarea label={t.content} autosize minRows={2} value={e.text ?? ''} onChange={(ev) => set('text')(ev.currentTarget.value)} />
      <Hint>
        {t.liveHint}
      </Hint>
      <ColorField label={t.color} value={e.color ?? '#ffffff'} onChange={set('color')} />
      <SegmentField label={t.align} value={e.align ?? 'left'} options={ALIGN} onChange={set('align')} />
      <CheckField label={t.shadow} value={e.shadow !== false} onChange={set('shadow')} />
      <Hint>{t.liveRowHint}</Hint>
      {covered && <Hint warn>{t.liveOnTopHint}</Hint>}
    </Section>
  )
}
