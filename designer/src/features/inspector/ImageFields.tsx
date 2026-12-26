import { Button } from '@mantine/core'
import { CheckField, SelectField } from '../../components/fields'
import { FilePicker } from '../../components/FilePicker'
import { Section } from '../../components/Section'
import { importImage } from '../toolbar/assets'
import type { FieldProps } from './shared'
import { t } from '../../i18n'

export const ImageFields = ({ element: e, set }: FieldProps) => (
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
