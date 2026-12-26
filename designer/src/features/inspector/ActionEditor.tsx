import { Autocomplete, TextInput } from '@mantine/core'
import { CheckField, SelectField, type Options } from '../../components/fields'
import type { Action, ActionType } from '../../model/types'
import { useWorkspace } from '../../store/workspace'
import { t } from '../../i18n'

const ACTIONS: Options<ActionType> = [
  ['none', t.actionNone],
  ['command', t.actionCommand],
  ['open', t.actionOpen],
  ['close', t.actionClose],
  ['url', t.actionUrl],
  ['copy', t.actionCopy],
  ['event', t.actionEvent],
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

export function ActionEditor({ value, onChange }: { value: Action; onChange: (action: Action) => void }) {
  const allowConsole = useWorkspace((s) => s.meta.consoleActions)
  const dialogs = useWorkspace((s) => s.dialogs)
  const field = VALUES[value.type]
  const setValue = (next: string) => onChange({ ...value, value: next })
  return (
    <>
      <SelectField
        label={t.action}
        value={value.type}
        options={ACTIONS.filter(([type]) => type !== 'console' || allowConsole || value.type === 'console')}
        onChange={(type) => onChange({ type, value: '', close: type === 'command' || type === 'close' })}
      />
      {field && value.type === 'open' && (
        <Autocomplete size="xs" {...field} value={value.value} data={dialogs.map((d) => d.id)} onChange={setValue} />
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
