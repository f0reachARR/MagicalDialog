import { Button, Card, CloseButton, Group, Stack, Text } from '@mantine/core'
import type { ReactNode } from 'react'
import { t } from '../../i18n'

interface Props<T> {
  items: T[]
  title: (item: T) => string
  addLabel: string
  create: () => T
  /** key は取り消し履歴をまとめる単位。追加と削除では空 */
  onChange: (items: T[], key: string) => void
  children: (item: T, patch: (patch: Partial<T>) => void) => ReactNode
}

/** 入力欄やボタンのような、追加と削除ができる設定の並び。 */
export function ItemList<T>({ items, title, addLabel, create, onChange, children }: Props<T>) {
  return (
    <>
      {items.map((item, i) => (
        <Card key={i} withBorder p="xs">
          <Group justify="space-between" mb={4}>
            <Text size="xs" fw={600} truncate>{title(item)}</Text>
            <CloseButton
              size="sm"
              aria-label={t.removeItem(title(item))}
              onClick={() => onChange(items.filter((_, j) => j !== i), '')}
            />
          </Group>
          <Stack gap="xs">
            {children(item, (patch) =>
              onChange(items.map((v, j) => (i === j ? { ...v, ...patch } : v)), `${i}.${Object.keys(patch)}`),
            )}
          </Stack>
        </Card>
      ))}
      <Button variant="default" onClick={() => onChange([...items, create()], '')}>{addLabel}</Button>
    </>
  )
}
