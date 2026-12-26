import { Checkbox, ColorInput, Group, NumberInput, SegmentedControl, Select, Text } from '@mantine/core'
import { useEffect, useState, type ReactNode } from 'react'
import { t } from '../i18n'

export type Options<T extends string> = readonly (readonly [T, string])[]

const toData = <T extends string>(options: Options<T>) => options.map(([value, label]) => ({ value, label }))

export const Hint = ({ warn, children }: { warn?: boolean; children: ReactNode }) => (
  <Text size="xs" c={warn ? 'orange.8' : 'dimmed'} style={{ overflowWrap: 'anywhere' }}>
    {children}
  </Text>
)

interface NumberFieldProps {
  label: string
  value: number
  min?: number
  max?: number
  step?: number
  /** 使える値への丸め方 */
  snap?: (value: number) => number
  onChange: (value: number) => void
}

/**
 * 範囲外や空欄の間は親へ伝えない。
 * 丸めた値は入力を終えるまで欄に出さない。途中で書き換えると、続きを打ったときに別の数になる。
 */
export function NumberField({
  label, value, min = -Infinity, max = Infinity, step, snap = (v) => v, onChange,
}: NumberFieldProps) {
  // value は、この入力から決まるはずの値。取り消しなどで外から変わったら食い違うので、入力中の文字を捨てる
  const [draft, setDraft] = useState<{ text: number | string; value: number } | null>(null)
  return (
    <NumberInput
      size="xs"
      label={label}
      value={draft?.value === value ? draft.text : value}
      min={min}
      max={max}
      step={step}
      clampBehavior="none"
      onChange={(next) => {
        const result = typeof next === 'number' && next >= min && next <= max ? snap(next) : value
        setDraft({ text: next, value: result })
        if (result !== value) onChange(result)
      }}
      onBlur={() => setDraft(null)}
    />
  )
}

interface ChoiceProps<T extends string> {
  label: string
  value: T
  options: Options<T>
  onChange: (value: T) => void
}

export const SelectField = <T extends string>({ label, value, options, onChange }: ChoiceProps<T>) => (
  <Select label={label} value={value} data={toData(options)} onChange={(v) => v !== null && onChange(v as T)} />
)

/** 選択肢が 2〜3 個で、並べて見せたいとき。 */
export const SegmentField = <T extends string>({ label, value, options, onChange }: ChoiceProps<T>) => (
  <div>
    <Text size="xs" fw={500} mb={2}>
      {label}
    </Text>
    <SegmentedControl
      fullWidth
      size="xs"
      aria-label={label}
      value={value}
      data={toData(options)}
      onChange={(v) => onChange(v as T)}
    />
  </div>
)

export const CheckField = (props: { label: string; value: boolean; onChange: (value: boolean) => void }) => (
  <Checkbox size="xs" label={props.label} checked={props.value} onChange={(e) => props.onChange(e.currentTarget.checked)} />
)

interface ColorFieldProps<T extends string | null> {
  label: string
  value: T
  /** true なら不透明度も選べる（#rrggbbaa） */
  alpha?: boolean
  onChange: (value: string) => void
}

/** 書きかけの色コードは親へ伝えない。 */
export function ColorField({ label, value, alpha, onChange }: ColorFieldProps<string>) {
  const [text, setText] = useState(value)
  useEffect(() => setText(value), [value])
  const valid = alpha ? /^#[0-9a-f]{6}([0-9a-f]{2})?$/i : /^#[0-9a-f]{6}$/i
  return (
    <ColorInput
      size="xs"
      label={label}
      value={text}
      format={alpha ? 'hexa' : 'hex'}
      onChange={(next) => {
        setText(next)
        if (valid.test(next) && next !== value) onChange(next)
      }}
      onBlur={() => setText(value)}
    />
  )
}

/** 「なし」を選べる色。 */
export function OptionalColorField(props: ColorFieldProps<string | null> & { fallback: string; onClear: () => void }) {
  const { label, value, fallback, onClear, onChange } = props
  return (
    <Group gap="xs" align="center" wrap="nowrap">
      <Checkbox
        size="xs"
        aria-label={t.useColor(label)}
        checked={value !== null}
        onChange={(e) => (e.currentTarget.checked ? onChange(fallback) : onClear())}
      />
      <div style={{ flex: 1, minWidth: 0 }}>
        {value === null ? (
          <Text size="xs" c="dimmed">
            {t.noColor(label)}
          </Text>
        ) : (
          <ColorField {...props} value={value} />
        )}
      </div>
    </Group>
  )
}
