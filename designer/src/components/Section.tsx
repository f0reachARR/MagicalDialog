import { Stack, Title } from '@mantine/core'
import type { ReactNode } from 'react'

/** サイドバーの見出し付きのまとまり。 */
export const Section = ({ title, children }: { title: string; children: ReactNode }) => (
  <Stack component="section" gap="xs" p="sm" style={{ borderBottom: '1px solid var(--mantine-color-default-border)' }}>
    <Title order={3} fz="xs" c="dimmed" fw={700} ff="text">
      {title}
    </Title>
    {children}
  </Stack>
)
