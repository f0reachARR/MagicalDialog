import { Autocomplete, Textarea, TextInput } from '@mantine/core'
import { CheckField, SelectField, type Options } from '../../components/fields'
import type { Action, ActionType } from '../../model/types'
import { useEditor } from '../../store/editor'
import { useWorkspace } from '../../store/workspace'
import { t } from '../../i18n'
import { useState } from 'react'

const ACTIONS: Options<ActionType> = [
  ['none', t.actionNone],
  ['command', t.actionCommand],
  ['open', t.actionOpen],
  ['close', t.actionClose],
  ['url', t.actionUrl],
  ['copy', t.actionCopy],
  ['event', t.actionEvent],
  ['next', t.actionNext],
  ['previous', t.actionPrevious],
  ['console', t.actionConsole],
]

const VALUES: Partial<Record<ActionType, { label: string; placeholder: string }>> = {
  command: { label: t.command, placeholder: 'warp shop' },
  console: { label: t.command, placeholder: 'give {player} diamond' },
  open: { label: t.dialog, placeholder: 'shop' },
  url: { label: 'URL', placeholder: 'https://example.com' },
  copy: { label: t.copyText, placeholder: 'play.example.com' },
  event: { label: t.eventName, placeholder: 'buy_sword' },
}

const CLOSABLE: ActionType[] = ['command', 'console', 'event']

const format = (args: Record<string, string> = {}) =>
  Object.entries(args).map(([name, value]) => `${name}=${value}`).join('\n')

const parse = (text: string) =>
  Object.fromEntries(text.split('\n').flatMap((line) => {
    const at = line.indexOf('=')
    return at > 0 ? [[line.slice(0, at).trim(), line.slice(at + 1).trim()]] : []
  }))

/** 書きかけの行は親へ伝えず、欄にだけ残す。 */
function ArgsField({ value, onChange }: { value: Action['args']; onChange: (args: Record<string, string>) => void }) {
  const current = format(value)
  const [draft, setDraft] = useState<{ text: string; value: string } | null>(null)
  return (
    <Textarea
      size="xs"
      label={t.args}
      description={t.argsHint}
      placeholder={'item=sword\nprice=50'}
      autosize
      minRows={2}
      value={draft?.value === current ? draft.text : current}
      onChange={(e) => {
        const text = e.currentTarget.value
        const args = parse(text)
        setDraft({ text, value: format(args) })
        if (format(args) !== current) onChange(args)
      }}
      onBlur={() => setDraft(null)}
    />
  )
}

export function ActionEditor({ value, onChange }: { value: Action; onChange: (action: Action) => void }) {
  const allowConsole = useWorkspace((s) => s.meta.consoleActions)
  const dialogs = useWorkspace((s) => s.dialogs)
  const lists = useEditor((s) => s.design?.lists) ?? []
  const turns = value.type === 'next' || value.type === 'previous'
  const field = VALUES[value.type]
  const setValue = (next: string) => onChange({ ...value, value: next })
  return (
    <>
      <SelectField
        label={t.action}
        value={value.type}
        options={ACTIONS.filter(([type]) =>
          type === 'console' ? allowConsole || value.type === type
          : type === 'next' || type === 'previous' ? lists.length > 0 || value.type === type : true)}
        onChange={(type) => onChange({ type, value: type === 'next' || type === 'previous' ? (lists[0]?.key ?? '') : '', close: type === 'command' || type === 'close' })}
      />
      {turns && (
        <SelectField label={t.list} value={value.value} options={lists.map((l) => [l.key, l.key] as const)} onChange={setValue} />
      )}
      {field && value.type === 'open' && (
        <>
          <Autocomplete size="xs" {...field} value={value.value} data={dialogs.map((d) => d.id)} onChange={setValue} />
          <ArgsField value={value.args} onChange={(args) => onChange({ ...value, args })} />
        </>
      )}
      {field && value.type !== 'open' && (
        <TextInput {...field} value={value.value} onChange={(e) => setValue(e.currentTarget.value)} />
      )}
      {CLOSABLE.includes(value.type) && (
        <CheckField label={t.closeOnRun} value={value.close} onChange={(close) => onChange({ ...value, close })} />
      )}
    </>
  )
}
