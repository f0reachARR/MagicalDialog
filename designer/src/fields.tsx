import { useEffect, useId, useState, type ReactNode } from 'react'

export function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="section">
      <h3>{title}</h3>
      {children}
    </section>
  )
}

export function Row({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="row">
      <span>{label}</span>
      {children}
    </label>
  )
}

/** 入力途中の値で確定しないよう、範囲外や空欄の間は親へ伝えない。 */
export function NumberField(props: {
  label: string
  value: number
  min?: number
  max?: number
  step?: number
  onChange: (value: number) => void
}) {
  const [text, setText] = useState(String(props.value))
  useEffect(() => setText(String(props.value)), [props.value])
  const { min = -Infinity, max = Infinity } = props
  return (
    <Row label={props.label}>
      <input
        type="number"
        value={text}
        min={props.min}
        max={props.max}
        step={props.step ?? 1}
        onChange={(e) => {
          setText(e.target.value)
          const n = e.target.valueAsNumber
          if (Number.isFinite(n) && n >= min && n <= max) props.onChange(n)
        }}
        onBlur={() => setText(String(props.value))}
      />
    </Row>
  )
}

export function TextField(props: {
  label: string
  value: string
  placeholder?: string
  multiline?: boolean
  list?: string[]
  onChange: (value: string) => void
}) {
  const id = useId()
  return (
    <Row label={props.label}>
      {props.multiline ? (
        <textarea
          rows={3}
          value={props.value}
          placeholder={props.placeholder}
          onChange={(e) => props.onChange(e.target.value)}
        />
      ) : (
        <input
          value={props.value}
          placeholder={props.placeholder}
          list={props.list && id}
          onChange={(e) => props.onChange(e.target.value)}
        />
      )}
      {props.list && (
        <datalist id={id}>
          {props.list.map((v) => (
            <option key={v} value={v} />
          ))}
        </datalist>
      )}
    </Row>
  )
}

export function SelectField<T extends string>(props: {
  label: string
  value: T
  options: readonly (readonly [T, string])[]
  onChange: (value: T) => void
}) {
  return (
    <Row label={props.label}>
      <select value={props.value} onChange={(e) => props.onChange(e.target.value as T)}>
        {props.options.map(([value, label]) => (
          <option key={value} value={value}>
            {label}
          </option>
        ))}
      </select>
    </Row>
  )
}

export function CheckField(props: { label: string; value: boolean; onChange: (value: boolean) => void }) {
  return (
    <label className="check">
      <input type="checkbox" checked={props.value} onChange={(e) => props.onChange(e.target.checked)} />
      {props.label}
    </label>
  )
}

/** alpha を true にすると #rrggbbaa、optional を true にすると「なし」を選べる。 */
export function ColorField(props: {
  label: string
  value: string | null
  fallback: string
  alpha?: boolean
  optional?: boolean
  onChange: (value: string | null) => void
}) {
  const color = props.value ?? props.fallback
  const rgb = color.slice(0, 7)
  const alpha = color.length > 7 ? parseInt(color.slice(7, 9), 16) : 255
  const emit = (nextRgb: string, nextAlpha: number) =>
    props.onChange(nextAlpha < 255 ? nextRgb + nextAlpha.toString(16).padStart(2, '0') : nextRgb)
  return (
    <div className="row" role="group" aria-label={props.label}>
      <span>{props.label}</span>
      <div className="color">
        {props.optional && (
          <input
            type="checkbox"
            aria-label={`${props.label}を使う`}
            checked={props.value !== null}
            onChange={(e) => props.onChange(e.target.checked ? props.fallback : null)}
          />
        )}
        <input
          type="color"
          aria-label={`${props.label}の色`}
          value={rgb}
          disabled={props.value === null}
          onChange={(e) => emit(e.target.value, alpha)}
        />
        {props.alpha && (
          <input
            type="range"
            aria-label={`${props.label}の不透明度`}
            title={`不透明度 ${Math.round(alpha / 2.55)}%`}
            min={0}
            max={255}
            value={alpha}
            disabled={props.value === null}
            onChange={(e) => emit(rgb, e.target.valueAsNumber)}
          />
        )}
      </div>
    </div>
  )
}
