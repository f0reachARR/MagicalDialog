import { Button, SimpleGrid, Textarea } from '@mantine/core'
import {
  CheckField, ColorField, NumberField, OptionalColorField, SegmentField, SelectField,
} from '../../components/fields'
import { FilePicker } from '../../components/FilePicker'
import { Section } from '../../components/Section'
import type { Design } from '../../model/types'
import { BUILTIN_FONTS } from '../../render/assets'
import { importFont } from '../toolbar/assets'
import { ALIGN, type FieldProps } from './shared'
import { t } from '../../i18n'

export function BoxFields({ design, element: e, set }: FieldProps & { design: Design }) {
  const fonts = [
    ...BUILTIN_FONTS.map((f) => [f.family, f.label] as const),
    // 選択肢が重複すると画面全体が落ちるので、以前に取り込んだ同名のフォントは除く
    ...Object.keys(design.fonts)
      .filter((name) => !BUILTIN_FONTS.some((f) => f.family === name))
      .map((name) => [name, name] as const),
  ]
  return (
    <>
      <Section title={t.text}>
        <Textarea label={t.content} autosize minRows={2} value={e.text ?? ''} onChange={(ev) => set('text')(ev.currentTarget.value)} />
        <SelectField label={t.font} value={e.font ?? fonts[0][0]} options={fonts} onChange={set('font')} />
        <FilePicker accept=".ttf,.otf,.woff,.woff2" onPick={(file) => importFont(file, e.id)}>
          {(props) => <Button variant="subtle" {...props}>{t.addFont}</Button>}
        </FilePicker>
        <SegmentField label={t.align} value={e.align ?? 'center'} options={ALIGN} onChange={set('align')} />
        <SegmentField
          label={t.verticalAlign}
          value={e.valign ?? 'middle'}
          options={[['top', t.top], ['middle', t.middle], ['bottom', t.bottom]]}
          onChange={set('valign')}
        />
        <SimpleGrid cols={2} spacing="xs">
          <NumberField label={t.size} value={e.size ?? 10} min={4} max={200} step={0.5} onChange={set('size')} />
          <ColorField label={t.color} alpha value={e.color ?? '#ffffff'} onChange={set('color')} />
          <CheckField label={t.bold} value={!!e.bold} onChange={set('bold')} />
          <CheckField label={t.shadow} value={!!e.shadow} onChange={set('shadow')} />
        </SimpleGrid>
      </Section>
      <Section title={t.fillAndStroke}>
        <OptionalColorField label={t.fill} alpha value={e.fill ?? null} fallback="#2d3b35" onChange={set('fill')} onClear={() => set('fill')(null)} />
        <OptionalColorField label={t.fillBottom} alpha value={e.fill2 ?? null} fallback="#1a2420" onChange={set('fill2')} onClear={() => set('fill2')(null)} />
        <OptionalColorField label={t.stroke} alpha value={e.stroke ?? null} fallback="#8a9a90" onChange={set('stroke')} onClear={() => set('stroke')(null)} />
        <SimpleGrid cols={2} spacing="xs">
          <NumberField label={t.strokeWidth} value={e.strokeWidth ?? 1} min={0} max={50} step={0.5} onChange={set('strokeWidth')} />
          <NumberField label={t.radius} value={e.radius ?? 0} min={0} max={200} onChange={set('radius')} />
        </SimpleGrid>
        <CheckField label={t.bevel} value={!!e.bevel} onChange={set('bevel')} />
      </Section>
    </>
  )
}
