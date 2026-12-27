import { Autocomplete, TextInput } from '@mantine/core'
import { Hint } from '../../components/fields'
import { Section } from '../../components/Section'
import { useWorkspace } from '../../store/workspace'
import type { FieldProps } from './shared'
import { t } from '../../i18n'

export function PictureFields({ element: e, set }: FieldProps) {
  const sets = useWorkspace((s) => s.meta.pictureSets)
  return (
    <Section title={t.picture}>
      <Autocomplete size="xs" label={t.pictureSet} value={e.set ?? ''} data={sets} onChange={set('set')} />
      <TextInput label={t.pictureName} value={e.picture ?? ''} onChange={(ev) => set('picture')(ev.currentTarget.value)} />
      <Hint>{t.pictureHint}</Hint>
    </Section>
  )
}
