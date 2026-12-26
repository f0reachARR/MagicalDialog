import { SimpleGrid, Textarea, TextInput } from '@mantine/core'
import { CheckField, NumberField, SelectField } from '../../components/fields'
import type { DialogInput } from '../../model/types'

/** 標準の入力欄 1 つの設定。 */
export function InputFields({ input: v, onChange }: { input: DialogInput; onChange: (patch: Partial<DialogInput>) => void }) {
  return (
    <>
      <SelectField
        label="種類"
        value={v.type}
        options={[['text', '文字'], ['boolean', 'チェック'], ['number', '数値スライダー'], ['option', '選択肢']]}
        onChange={(type) => onChange({ type, initial: '' })}
      />
      <TextInput label="キー" value={v.key} onChange={(e) => onChange({ key: e.currentTarget.value })} />
      <TextInput label="ラベル" value={v.label} onChange={(e) => onChange({ label: e.currentTarget.value })} />
      {v.type !== 'boolean' && (
        <NumberField label="幅" value={v.width} min={1} max={1024} onChange={(width) => onChange({ width })} />
      )}
      {v.type === 'text' && (
        <>
          <TextInput label="初期値" value={v.initial} onChange={(e) => onChange({ initial: e.currentTarget.value })} />
          <SimpleGrid cols={2} spacing="xs">
            <NumberField label="最大文字数" value={v.maxLength} min={1} max={10000} onChange={(maxLength) => onChange({ maxLength })} />
            <NumberField label="行数" value={v.lines} min={1} max={50} onChange={(lines) => onChange({ lines })} />
          </SimpleGrid>
        </>
      )}
      {v.type === 'boolean' && (
        <CheckField label="初期状態でオン" value={v.initial === 'true'} onChange={(on) => onChange({ initial: String(on) })} />
      )}
      {v.type === 'number' && (
        <SimpleGrid cols={2} spacing="xs">
          <NumberField label="最小" value={v.min} onChange={(min) => onChange({ min })} />
          <NumberField label="最大" value={v.max} onChange={(max) => onChange({ max })} />
          <NumberField label="刻み" value={v.step} min={0} step={0.1} onChange={(step) => onChange({ step })} />
        </SimpleGrid>
      )}
      {v.type === 'option' && (
        <Textarea
          label="選択肢（1 行に 1 つ）"
          autosize
          value={v.options.join('\n')}
          onChange={(e) => onChange({ options: e.currentTarget.value.split('\n') })}
        />
      )}
    </>
  )
}
