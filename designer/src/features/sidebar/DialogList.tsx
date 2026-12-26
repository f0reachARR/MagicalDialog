import { Button, NavLink, SimpleGrid } from '@mantine/core'
import { attempt } from '../../components/notify'
import { Section } from '../../components/Section'
import { useEditor } from '../../store/editor'
import { open, useWorkspace } from '../../store/workspace'
import { confirmLeave, openCreateModal, openRemoveModal } from './dialogModals'

export function DialogList() {
  const dialogs = useWorkspace((s) => s.dialogs)
  const current = useEditor((s) => s.design?.id)
  const isNew = current !== undefined && !dialogs.some((d) => d.id === current)
  return (
    <Section title="ダイアログ">
      <div>
        {isNew && <NavLink active component="button" label={current} description="未保存" />}
        {dialogs.map((d) => (
          <NavLink
            key={d.id}
            component="button"
            active={d.id === current}
            label={d.id}
            description={d.loaded ? d.title : '読み込みエラー'}
            onClick={() => d.id !== current && confirmLeave(() => void attempt(() => open(d.id)))}
          />
        ))}
      </div>
      <SimpleGrid cols={2} spacing={4} verticalSpacing={4}>
        <Button variant="default" onClick={() => openCreateModal('sample')}>見本から作成</Button>
        <Button variant="default" onClick={() => openCreateModal('empty')}>空で作成</Button>
        <Button variant="default" disabled={!current} onClick={() => openCreateModal('copy')}>複製</Button>
        <Button variant="default" c="red" disabled={!current} onClick={() => current && openRemoveModal(current)}>
          削除
        </Button>
      </SimpleGrid>
    </Section>
  )
}
