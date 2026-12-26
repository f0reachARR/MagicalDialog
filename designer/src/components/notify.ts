import { notifications } from '@mantine/notifications'
import { t } from '../i18n'

export const notifyDone = (message: string) => notifications.show({ message, color: 'teal', autoClose: 2500 })

export const notifyError = (error: unknown) =>
  notifications.show({
    title: t.failed,
    message: error instanceof Error ? error.message : String(error),
    color: 'red',
    autoClose: 8000,
  })

/**
 * 失敗を通知に変える。イベントハンドラーから非同期処理を呼ぶときに使う。
 * task が false を返したら、完了とはみなさない。
 */
export async function attempt(task: () => Promise<unknown>, done?: string) {
  try {
    const result = await task()
    if (done && result !== false) notifyDone(done)
  } catch (error) {
    notifyError(error)
  }
}
