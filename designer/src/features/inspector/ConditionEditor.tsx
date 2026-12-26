import { TextInput } from '@mantine/core'
import { SelectField, type Options } from '../../components/fields'
import type { Condition } from '../../model/types'

const CONDITIONS: Options<Condition['type'] | 'always'> = [
  ['always', '条件なし'],
  ['permission', '権限がある'],
  ['equals', '値が等しい'],
  ['notEquals', '値が異なる'],
]

export function ConditionEditor({ value, onChange }: { value?: Condition; onChange: (value?: Condition) => void }) {
  return (
    <>
      <SelectField
        label="条件"
        value={value?.type ?? 'always'}
        options={CONDITIONS}
        onChange={(type) =>
          onChange(type === 'always' ? undefined : { type, left: value?.left ?? '', right: value?.right ?? '' })
        }
      />
      {value && (
        <TextInput
          label={value.type === 'permission' ? '権限' : '左辺'}
          placeholder={value.type === 'permission' ? 'group.vip' : '{arg:tab}'}
          value={value.left}
          onChange={(e) => onChange({ ...value, left: e.currentTarget.value })}
        />
      )}
      {value && value.type !== 'permission' && (
        <TextInput label="右辺" value={value.right} onChange={(e) => onChange({ ...value, right: e.currentTarget.value })} />
      )}
    </>
  )
}
