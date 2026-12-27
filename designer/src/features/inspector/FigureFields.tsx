import { Button, TextInput } from '@mantine/core'
import { CheckField, Hint, SelectField } from '../../components/fields'
import { FilePicker } from '../../components/FilePicker'
import { Section } from '../../components/Section'
import { MAX_FIGURES } from '../../model/figure'
import { patchElement } from '../../store/editor'
import { useWorkspace } from '../../store/workspace'
import { importSkin } from '../toolbar/assets'
import type { FieldProps } from './shared'
import { t } from '../../i18n'

type Source = 'viewer' | 'player' | 'file'

export function FigureFields({ design, element: e, set }: FieldProps) {
  const enabled = useWorkspace((s) => s.meta.hoverEffects)
  const source: Source = e.src ? 'file' : e.player === undefined ? 'viewer' : 'player'
  const figures = design.elements.filter((o) => o.type === 'figure').length
  const pick = (
    <FilePicker accept="image/png" onPick={(file) => importSkin(file, e.id)}>
      {(props) => <Button variant="default" {...props}>{e.src ? t.replaceSkin : t.useSkinFile}</Button>}
    </FilePicker>
  )
  return (
    <Section title={t.figure}>
      <SelectField<Source>
        label={t.skinSource}
        value={source}
        options={[
          ['viewer', t.skinViewer],
          ['player', t.skinPlayer],
          // 画像は下のボタンで選ぶので、選ぶまでは候補に出さない
          ...(source === 'file' ? [['file', t.skinFile] as const] : []),
        ]}
        onChange={(next) => {
          if (next !== source) patchElement(e.id, { src: undefined, player: next === 'player' ? '{player}' : undefined }, '')
        }}
      />
      {source === 'player' && (
        <TextInput label={t.playerName} value={e.player} onChange={(ev) => set('player')(ev.currentTarget.value)} />
      )}
      {pick}
      <CheckField label={t.spin} value={!!e.spin} onChange={(v) => set('spin')(v || undefined)} />
      {!enabled && <Hint warn>{t.hoverDisabled}</Hint>}
      <Hint>{t.figureHint}</Hint>
      {source === 'player' && <Hint warn>{t.figurePlayerBedrock}</Hint>}
      {figures > MAX_FIGURES && <Hint warn>{t.tooManyFigures(MAX_FIGURES)}</Hint>}
    </Section>
  )
}
