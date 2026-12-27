import { Button, Stack, Text, TextInput } from '@mantine/core'
import { modals } from '@mantine/modals'
import { useState, type FormEvent } from 'react'
import { attempt } from '../../components/notify'
import { isDirty, useEditor } from '../../store/editor'
import { createDialog, remove, useWorkspace, type Source } from '../../store/workspace'
import { t } from '../../i18n'

const ID = /^[a-z0-9_-]{1,64}$/
const TITLES: Record<Source, string> = { sample: t.createFromSample, empty: t.createEmpty, copy: t.duplicate }

/** 未保存の変更があれば確認してから進む。 */
export function confirmLeave(next: () => void) {
  if (!isDirty(useEditor.getState())) return next()
  modals.openConfirmModal({
    title: t.unsavedChanges,
    children: <Text size="sm">{t.unsavedWarning}</Text>,
    labels: { confirm: t.discard, cancel: t.backToEditing },
    confirmProps: { color: 'red' },
    onConfirm: next,
  })
}

function CreateForm({ source, onDone }: { source: Source; onDone: () => void }) {
  const [id, setId] = useState(source === 'sample' ? 'menu' : '')
  const [error, setError] = useState<string | null>(null)
  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (!ID.test(id)) return setError(t.badId)
    if (useWorkspace.getState().dialogs.some((d) => d.id === id)) return setError(t.alreadyExists(id))
    createDialog(id, source)
    onDone()
  }
  return (
    <form onSubmit={submit}>
      <Stack>
        <TextInput
          data-autofocus
          label={t.dialogId}
          description={t.dialogIdHint}
          value={id}
          error={error}
          onChange={(e) => {
            setId(e.currentTarget.value.trim())
            setError(null)
          }}
        />
        <Button type="submit" size="sm">
          {t.create}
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

export function openRemoveModal(id: string, provided: boolean) {
  modals.openConfirmModal({
    title: t.removeQuestion(id),
    children: <Text size="sm">{t.cannotUndo}{provided && ` ${t.backToOriginal}`}</Text>,
    labels: { confirm: t.remove, cancel: t.cancel },
    confirmProps: { color: 'red' },
    onConfirm: () => void attempt(remove, t.removed(id)),
  })
}
