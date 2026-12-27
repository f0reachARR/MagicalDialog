import { Box, Button, SimpleGrid, Textarea, TextInput } from '@mantine/core'
import { NumberField, SelectField } from '../../components/fields'
import { Section } from '../../components/Section'
import { normalize } from '../../model/geometry'
import { canBeHovered, canBeHoverOnly, isBaked } from '../../model/layers'
import { noAction } from '../../model/presets'
import type { Design, DesignElement } from '../../model/types'
import { patchElement, removeElement, setHoverOf, setList } from '../../store/editor'
import { ActionEditor } from './ActionEditor'
import { BoxFields } from './BoxFields'
import { ConditionEditor } from './ConditionEditor'
import { FigureFields } from './FigureFields'
import { HoverEditor } from './HoverEditor'
import { ImageFields } from './ImageFields'
import { LiveFields } from './LiveFields'
import { PictureFields } from './PictureFields'
import type { SetField } from './shared'
import { t } from '../../i18n'

const ALWAYS = ''

/** いつ表示するか。ホバー元として使われている要素は、自身をホバー表示にできない。 */
function TimingFields({ design, element, set }: { design: Design; element: DesignElement; set: SetField }) {
  const isTrigger = design.elements.some((e) => e.hoverOf === element.id)
  const triggers = design.elements.filter((e) => e.id !== element.id && canBeHovered(e))
  return (
    <Section title={t.whenShown}>
      {canBeHoverOnly(element) && !isTrigger && (
        <SelectField
          label={t.onlyOnHover}
          value={element.hoverOf ?? ALWAYS}
          options={[[ALWAYS, t.hoverNever], ...triggers.map((e) => [e.id, e.name || e.type] as const)]}
          onChange={(id) => setHoverOf(element.id, id || undefined)}
        />
      )}
      {!!design.lists?.length && !element.hoverOf && (
        <SelectField
          label={t.repeatInList}
          value={element.list ?? ALWAYS}
          options={[[ALWAYS, t.noList], ...design.lists.map((l) => [l.key, l.key] as const)]}
          onChange={(list) => setList(element.id, list || undefined)}
        />
      )}
      <ConditionEditor value={element.when} onChange={set('when')} />
    </Section>
  )
}

export function ElementInspector({ design, element: e }: { design: Design; element: DesignElement }) {
  const set: SetField = (key) => (value) => patchElement(e.id, { [key]: value }, `${e.id}.${key}`)
  const geometry = (key: 'x' | 'y' | 'w' | 'h') => ({
    value: e[key],
    snap: (value: number) => normalize({ ...e, [key]: value })[key],
    onChange: (value: number) => patchElement(e.id, normalize({ ...e, [key]: value }), `${e.id}.${key}`),
  })
  const rowStep = e.type === 'live' ? 9 : 1
  return (
    <>
      <Section title={t.element}>
        <TextInput label={t.name} value={e.name} onChange={(ev) => set('name')(ev.currentTarget.value)} />
        <SimpleGrid cols={2} spacing="xs">
          <NumberField label="X" {...geometry('x')} />
          <NumberField label="Y" step={rowStep} {...geometry('y')} />
          <NumberField label={t.width} min={1} max={2048} {...geometry('w')} />
          <NumberField label={t.height} min={1} max={2048} step={rowStep} {...geometry('h')} />
        </SimpleGrid>
        {isBaked(e) && (
          <NumberField
            label={t.opacity}
            value={Math.round((e.opacity ?? 1) * 100)}
            min={0}
            max={100}
            onChange={(v) => set('opacity')(v / 100)}
          />
        )}
      </Section>

      {e.type === 'live' && <LiveFields design={design} element={e} set={set} />}
      {e.type === 'box' && <BoxFields design={design} element={e} set={set} />}
      {e.type === 'figure' && <FigureFields design={design} element={e} set={set} />}
      {e.type === 'picture' && <PictureFields design={design} element={e} set={set} />}
      {e.type === 'image' && <ImageFields design={design} element={e} set={set} />}

      {canBeHovered(e) && (
        <>
          <Section title={t.click}>
            <ActionEditor value={e.action ?? noAction()} onChange={set('action')} />
            <Textarea label={t.tooltip} autosize value={e.tooltip ?? ''} onChange={(ev) => set('tooltip')(ev.currentTarget.value)} />
          </Section>
          <HoverEditor design={design} element={e} />
        </>
      )}
      <TimingFields design={design} element={e} set={set} />
      <Box p="sm">
        <Button fullWidth variant="light" color="red" onClick={() => removeElement(e.id)}>{t.removeElement}</Button>
      </Box>
    </>
  )
}
