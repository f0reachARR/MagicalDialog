import { Button, FileButton, SimpleGrid, Textarea } from '@mantine/core'
import {
  CheckField, ColorField, NumberField, OptionalColorField, SegmentField, SelectField,
} from '../../components/fields'
import { attempt } from '../../components/notify'
import { Section } from '../../components/Section'
import type { Design } from '../../model/types'
import { BUILTIN_FONTS } from '../../render/assets'
import { importFont } from '../toolbar/assets'
import { ALIGN, type FieldProps } from './shared'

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
      <Section title="文字">
        <Textarea label="内容" autosize minRows={2} value={e.text ?? ''} onChange={(ev) => set('text')(ev.currentTarget.value)} />
        <SelectField label="フォント" value={e.font ?? fonts[0][0]} options={fonts} onChange={set('font')} />
        <FileButton accept=".ttf,.otf,.woff,.woff2" onChange={(file) => file && attempt(() => importFont(file, e.id))}>
          {(props) => <Button variant="subtle" {...props}>フォントファイルを追加</Button>}
        </FileButton>
        <SegmentField label="揃え" value={e.align ?? 'center'} options={ALIGN} onChange={set('align')} />
        <SegmentField
          label="縦位置"
          value={e.valign ?? 'middle'}
          options={[['top', '上'], ['middle', '中央'], ['bottom', '下']]}
          onChange={set('valign')}
        />
        <SimpleGrid cols={2} spacing="xs">
          <NumberField label="大きさ" value={e.size ?? 10} min={4} max={200} step={0.5} onChange={set('size')} />
          <ColorField label="色" alpha value={e.color ?? '#ffffff'} onChange={set('color')} />
          <CheckField label="太字" value={!!e.bold} onChange={set('bold')} />
          <CheckField label="影" value={!!e.shadow} onChange={set('shadow')} />
        </SimpleGrid>
      </Section>
      <Section title="塗りと枠">
        <OptionalColorField label="塗り" alpha value={e.fill ?? null} fallback="#2d3b35" onChange={set('fill')} onClear={() => set('fill')(null)} />
        <OptionalColorField label="塗り（下端）" alpha value={e.fill2 ?? null} fallback="#1a2420" onChange={set('fill2')} onClear={() => set('fill2')(null)} />
        <OptionalColorField label="枠" alpha value={e.stroke ?? null} fallback="#8a9a90" onChange={set('stroke')} onClear={() => set('stroke')(null)} />
        <SimpleGrid cols={2} spacing="xs">
          <NumberField label="枠の太さ" value={e.strokeWidth ?? 1} min={0} max={50} step={0.5} onChange={set('strokeWidth')} />
          <NumberField label="角丸" value={e.radius ?? 0} min={0} max={200} onChange={set('radius')} />
        </SimpleGrid>
        <CheckField label="縁を立体的にする" value={!!e.bevel} onChange={set('bevel')} />
      </Section>
    </>
  )
}
