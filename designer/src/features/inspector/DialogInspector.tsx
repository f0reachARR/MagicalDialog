import { SimpleGrid, TextInput } from '@mantine/core'
import { CheckField, Hint, NumberField, SegmentField } from '../../components/fields'
import { Section } from '../../components/Section'
import { snapHeight, snapWidth } from '../../model/geometry'
import { newButton, newInput } from '../../model/presets'
import type { Design } from '../../model/types'
import { patchDesign } from '../../store/editor'
import { useWorkspace } from '../../store/workspace'
import { ActionEditor } from './ActionEditor'
import { InputFields } from './InputFields'
import { ItemList } from './ItemList'
import { ListFields } from './ListFields'
import { t } from '../../i18n'

const BEDROCK_NOTE = t.bedrockNote

export function DialogInspector({ design: d }: { design: Design }) {
  const bedrock = useWorkspace((s) => s.meta.bedrock)
  return (
    <>
      <Section title={t.dialog}>
        <TextInput label={t.title} value={d.title} onChange={(e) => patchDesign({ title: e.currentTarget.value }, 'title')} />
        <SimpleGrid cols={2} spacing="xs">
          <NumberField label={t.width} value={d.width} min={40} max={1024} step={2} snap={snapWidth} onChange={(width) => patchDesign({ width }, 'width')} />
          <NumberField label={t.height} value={d.height} min={26} max={512} step={9} snap={snapHeight} onChange={(height) => patchDesign({ height }, 'height')} />
        </SimpleGrid>
        <Hint>{t.sizeHint}</Hint>
        <SegmentField
          label={t.resolution}
          value={String(d.scale)}
          options={[['1', t.scale1], ['2', t.scale2], ['3', t.scale3], ['4', t.scale4]]}
          onChange={(v) => patchDesign({ scale: Number(v) }, 'scale')}
        />
        <Hint>{t.resolutionHint}</Hint>
        <CheckField label={t.closeOnEscape} value={d.closeOnEscape} onChange={(closeOnEscape) => patchDesign({ closeOnEscape }, 'esc')} />
      </Section>

      <ListFields design={d} />

      <Section title={t.standardInputs}>
        {bedrock && d.inputs.length > 0 && <Hint warn>{BEDROCK_NOTE}</Hint>}
        <Hint>{t.inputsHint}</Hint>
        <ItemList
          items={d.inputs}
          title={(v) => v.label || v.key}
          addLabel={t.addInput}
          create={() => newInput(d.inputs.length + 1)}
          onChange={(inputs, key) => patchDesign({ inputs }, key && `input${key}`)}
        >
          {(input, patch) => <InputFields input={input} onChange={patch} />}
        </ItemList>
      </Section>

      <Section title={t.standardButtons}>
        <Hint>{t.standardButtonsHint}</Hint>
        {bedrock && <Hint warn={d.buttons.length > 0}>{BEDROCK_NOTE}</Hint>}
        {d.buttons.length > 0 && (
          <NumberField label={t.columns} value={d.buttonColumns} min={1} max={8} onChange={(buttonColumns) => patchDesign({ buttonColumns }, 'columns')} />
        )}
        <ItemList
          items={d.buttons}
          title={(v) => v.label || t.button}
          addLabel={t.addButton}
          create={newButton}
          onChange={(buttons, key) => patchDesign({ buttons }, key && `button${key}`)}
        >
          {(button, patch) => (
            <>
              <TextInput label={t.label} value={button.label} onChange={(e) => patch({ label: e.currentTarget.value })} />
              <NumberField label={t.width} value={button.width} min={1} max={1024} onChange={(width) => patch({ width })} />
              <ActionEditor value={button.action} onChange={(action) => patch({ action })} />
            </>
          )}
        </ItemList>
      </Section>
    </>
  )
}
