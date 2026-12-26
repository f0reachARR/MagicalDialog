import { Button, FileButton } from '@mantine/core'
import { CheckField, SelectField } from '../../components/fields'
import { attempt } from '../../components/notify'
import { Section } from '../../components/Section'
import { importImage } from '../toolbar/assets'
import type { FieldProps } from './shared'

export const ImageFields = ({ element: e, set }: FieldProps) => (
  <Section title="画像">
    <FileButton accept="image/*" onChange={(file) => file && attempt(() => importImage(file, e.id))}>
      {(props) => <Button variant="default" {...props}>画像を差し替える</Button>}
    </FileButton>
    <SelectField
      label="収め方"
      value={e.fit ?? 'contain'}
      options={[['contain', '全体を収める'], ['cover', '枠を埋める'], ['stretch', '引き伸ばす']]}
      onChange={set('fit')}
    />
    <CheckField label="ドット絵として拡大" value={!!e.pixelated} onChange={set('pixelated')} />
  </Section>
)
