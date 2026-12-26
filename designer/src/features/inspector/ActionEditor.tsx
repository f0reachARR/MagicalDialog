import { Autocomplete, TextInput } from '@mantine/core'
import { CheckField, SelectField, type Options } from '../../components/fields'
import type { Action, ActionType } from '../../model/types'
import { useWorkspace } from '../../store/workspace'

const ACTIONS: Options<ActionType> = [
  ['none', 'なし'],
  ['command', 'プレイヤーがコマンドを実行'],
  ['open', '別のダイアログを開く'],
  ['close', '閉じる'],
  ['url', 'URL を開く'],
  ['copy', 'クリップボードにコピー'],
  ['event', 'プラグインにイベントを送る'],
  ['console', 'コンソールで実行'],
]

const VALUES: Partial<Record<ActionType, { label: string; placeholder: string }>> = {
  command: { label: 'コマンド', placeholder: 'warp shop' },
  console: { label: 'コマンド', placeholder: 'give {player} diamond' },
  open: { label: 'ダイアログ', placeholder: 'shop' },
  url: { label: 'URL', placeholder: 'https://example.com' },
  copy: { label: 'コピーする文字', placeholder: 'play.example.com' },
  event: { label: 'イベント名', placeholder: 'buy_sword' },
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
        label="動作"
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
        <CheckField label="実行時に閉じる" value={value.close} onChange={(close) => onChange({ ...value, close })} />
      )}
    </>
  )
}
