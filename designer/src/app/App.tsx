import { AppShell, Button, Center, Stack, Text } from '@mantine/core'
import { useEffect } from 'react'
import { attempt } from '../components/notify'
import { Inspector } from '../features/inspector/Inspector'
import { openCreateModal } from '../features/sidebar/dialogModals'
import { Sidebar } from '../features/sidebar/Sidebar'
import { Stage } from '../features/stage/Stage'
import { ViewBar } from '../features/stage/ViewBar'
import { importImage } from '../features/toolbar/assets'
import { Toolbar } from '../features/toolbar/Toolbar'
import { isDirty, useEditor } from '../store/editor'
import { start } from '../store/workspace'
import { useShortcuts } from './useShortcuts'
import { t } from '../i18n'

export function App() {
  const design = useEditor((s) => s.design)
  const dirty = useEditor(isDirty)
  useShortcuts()

  useEffect(() => {
    void attempt(start)
  }, [])

  useEffect(() => {
    const guard = (e: BeforeUnloadEvent) => dirty && e.preventDefault()
    window.addEventListener('beforeunload', guard)
    return () => window.removeEventListener('beforeunload', guard)
  }, [dirty])

  return (
    <AppShell
      header={{ height: 52 }}
      navbar={{ width: 250, breakpoint: 'sm' }}
      aside={{ width: 300, breakpoint: 'sm' }}
      onDragOver={(e) => e.preventDefault()}
      onDrop={(e) => {
        e.preventDefault()
        const file = e.dataTransfer.files[0]
        if (design && file) void attempt(() => importImage(file))
      }}
    >
      <AppShell.Header>
        <Toolbar />
      </AppShell.Header>
      <AppShell.Navbar style={{ overflowY: 'auto' }}>
        <Sidebar />
      </AppShell.Navbar>
      <AppShell.Main h="100dvh" style={{ display: 'flex', flexDirection: 'column' }}>
        {design ? (
          <>
            <Stage design={design} />
            <ViewBar design={design} />
          </>
        ) : (
          <Center flex={1}>
            <Stack align="center">
              <Text>{t.nothingToEdit}</Text>
              <Button onClick={() => openCreateModal('sample')}>{t.createFromSample}</Button>
            </Stack>
          </Center>
        )}
      </AppShell.Main>
      <AppShell.Aside style={{ overflowY: 'auto' }}>
        <Inspector />
      </AppShell.Aside>
    </AppShell>
  )
}
