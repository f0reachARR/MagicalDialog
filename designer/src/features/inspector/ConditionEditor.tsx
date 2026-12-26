import { TextInput } from '@mantine/core'
import { SelectField, type Options } from '../../components/fields'
import type { Condition } from '../../model/types'
import { t } from '../../i18n'

const CONDITIONS: Options<Condition['type'] | 'always'> = [
  ['always', t.conditionAlways],
  ['permission', t.conditionPermission],
  ['equals', t.conditionEquals],
  ['notEquals', t.conditionNotEquals],
]

export function ConditionEditor({ value, onChange }: { value?: Condition; onChange: (value?: Condition) => void }) {
  return (
    <>
      <SelectField
        label={t.condition}
        value={value?.type ?? 'always'}
        options={CONDITIONS}
        onChange={(type) =>
          onChange(type === 'always' ? undefined : { type, left: value?.left ?? '', right: value?.right ?? '' })
        }
      />
      {value && (
        <TextInput
          label={value.type === 'permission' ? t.permission : t.leftValue}
          placeholder={value.type === 'permission' ? 'group.vip' : '{arg:tab}'}
          value={value.left}
          onChange={(e) => onChange({ ...value, left: e.currentTarget.value })}
        />
      )}
      {value && value.type !== 'permission' && (
        <TextInput label={t.rightValue} value={value.right} onChange={(e) => onChange({ ...value, right: e.currentTarget.value })} />
      )}
    </>
  )
}
