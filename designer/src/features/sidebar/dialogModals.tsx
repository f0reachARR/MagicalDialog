import { Button, Stack, Text, TextInput } from '@mantine/core'
import { modals } from '@mantine/modals'
import { useState, type FormEvent } from 'react'
import { attempt } from '../../components/notify'
import { isDirty, useEditor } from '../../store/editor'
import { createDialog, remove, useWorkspace, type Source } from '../../store/workspace'

const ID = /^[a-z0-9_-]{1,64}$/
const TITLES: Record<Source, string> = { sample: '見本から作成', empty: '空で作成', copy: '複製' }

/** 未保存の変更があれば確認してから進む。 */
export function confirmLeave(next: () => void) {
  if (!isDirty(useEditor.getState())) return next()
  modals.openConfirmModal({
    title: '変更が保存されていません',
    children: <Text size="sm">このまま進むと、保存していない変更は失われます。</Text>,
    labels: { confirm: '破棄して進む', cancel: '編集に戻る' },
    confirmProps: { color: 'red' },
    onConfirm: next,
  })
}

function CreateForm({ source, onDone }: { source: Source; onDone: () => void }) {
  const [id, setId] = useState(source === 'sample' ? 'menu' : '')
  const [error, setError] = useState<string | null>(null)
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (!ID.test(id)) return setError('英小文字・数字・_・- を使い、1〜64 文字にしてください')
    if (useWorkspace.getState().dialogs.some((d) => d.id === id)) return setError(`${id} はすでに存在します`)
    createDialog(id, source)
    onDone()
  }
  return (
    <form onSubmit={submit}>
      <Stack>
        <TextInput
          data-autofocus
          label="ダイアログの ID"
          description="コマンドで開くときに使います"
          value={id}
          error={error}
          onChange={(e) => {
            setId(e.currentTarget.value.trim())
            setError(null)
          }}
        />
        <Button type="submit" size="sm">
          作成
        </Button>
      </Stack>
    </form>
  )
}

export function openCreateModal(source: Source) {
  const open = () => {
    const modalId = modals.open({
      title: TITLES[source],
      children: <CreateForm source={source} onDone={() => modals.close(modalId)} />,
    })
  }
  // 複製は今の編集内容を引き継ぐので、失われるものがない
  if (source === 'copy') open()
  else confirmLeave(open)
}

export function openRemoveModal(id: string) {
  modals.openConfirmModal({
    title: `${id} を削除しますか？`,
    children: <Text size="sm">この操作は取り消せません。</Text>,
    labels: { confirm: '削除', cancel: 'キャンセル' },
    confirmProps: { color: 'red' },
    onConfirm: () => void attempt(remove, `${id} を削除しました`),
  })
}
