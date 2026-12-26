import { SimpleGrid, Textarea, TextInput } from '@mantine/core'
import { CheckField, NumberField, SelectField } from '../../components/fields'
import type { DialogInput } from '../../model/types'
import { t } from '../../i18n'

/** 標準の入力欄 1 つの設定。 */
export function InputFields({ input: v, onChange }: { input: DialogInput; onChange: (patch: Partial<DialogInput>) => void }) {
  return (
    <>
      <SelectField
        label={t.type}
        value={v.type}
        options={[['text', t.inputText], ['boolean', t.inputBoolean], ['number', t.inputNumber], ['option', t.inputOption]]}
        onChange={(type) => onChange({ type, initial: '' })}
      />
      <TextInput label={t.key} value={v.key} onChange={(e) => onChange({ key: e.currentTarget.value })} />
      <TextInput label={t.label} value={v.label} onChange={(e) => onChange({ label: e.currentTarget.value })} />
      {v.type !== 'boolean' && (
        <NumberField label={t.width} value={v.width} min={1} max={1024} onChange={(width) => onChange({ width })} />
      )}
      {v.type === 'text' && (
        <>
          <TextInput label={t.initialValue} value={v.initial} onChange={(e) => onChange({ initial: e.currentTarget.value })} />
          <SimpleGrid cols={2} spacing="xs">
            <NumberField label={t.maxLength} value={v.maxLength} min={1} max={10000} onChange={(maxLength) => onChange({ maxLength })} />
            <NumberField label={t.lines} value={v.lines} min={1} max={50} onChange={(lines) => onChange({ lines })} />
          </SimpleGrid>
        </>
      )}
      {v.type === 'boolean' && (
        <CheckField label={t.initiallyOn} value={v.initial === 'true'} onChange={(on) => onChange({ initial: String(on) })} />
      )}
      {v.type === 'number' && (
        <SimpleGrid cols={2} spacing="xs">
          <NumberField label={t.min} value={v.min} onChange={(min) => onChange({ min })} />
          <NumberField label={t.max} value={v.max} onChange={(max) => onChange({ max })} />
          <NumberField label={t.step} value={v.step} min={0} step={0.1} onChange={(step) => onChange({ step })} />
        </SimpleGrid>
      )}
      {v.type === 'option' && (
        <Textarea
          label={t.optionLines}
          autosize
          value={v.options.join('\n')}
          onChange={(e) => onChange({ options: e.currentTarget.value.split('\n') })}
        />
      )}
    </>
  )
}
