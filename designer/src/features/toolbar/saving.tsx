import { Text } from '@mantine/core'
import { modals } from '@mantine/modals'
import { ConflictError } from '../../api/client'
import { attempt } from '../../components/notify'
import { allowOverwrite } from '../../store/workspace'
import { t } from '../../i18n'

/** 保存を伴う処理。別の人の変更とぶつかったら、上書きしてよいかを尋ねる。 */
export function runSaving(task: () => Promise<unknown>, done: string) {
  void attempt(async () => {
    try {
      await task()
    } catch (error) {
      if (!(error instanceof ConflictError)) throw error
      modals.openConfirmModal({
        title: t.conflict,
        children: <Text size="sm">{t.overwriteWarning(error.message)}</Text>,
        labels: { confirm: t.overwrite, cancel: t.doNotSave },
        confirmProps: { color: 'red' },
        onConfirm: () => {
          allowOverwrite()
          runSaving(task, done)
        },
      })
      return false
    }
  }, done)
}
