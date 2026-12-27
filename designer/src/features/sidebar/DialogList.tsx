import { Button, NavLink, SimpleGrid } from '@mantine/core'
import { attempt } from '../../components/notify'
import { Section } from '../../components/Section'
import { useEditor } from '../../store/editor'
import { open, useWorkspace } from '../../store/workspace'
import { confirmLeave, openCreateModal, openRemoveModal } from './dialogModals'
import { t } from '../../i18n'

export function DialogList() {
  const dialogs = useWorkspace((s) => s.dialogs)
  const current = useEditor((s) => s.design?.id)
  const summary = dialogs.find((d) => d.id === current)
  // 他のプラグインが渡したままのものは、消せない
  const original = !!summary?.provided && summary.modified === 0
  const isNew = current !== undefined && !summary
  return (
    <Section title={t.dialogs}>
      <div>
        {isNew && <NavLink active component="button" label={current} description={t.unsaved} />}
        {dialogs.map((d) => (
          <NavLink
            key={d.id}
            component="button"
            active={d.id === current}
            label={d.id}
            description={!d.loaded ? t.loadError : d.provided && !d.modified ? t.fromPlugin : d.title}
            onClick={() => d.id !== current && confirmLeave(() => void attempt(() => open(d.id)))}
          />
        ))}
      </div>
      <SimpleGrid cols={2} spacing={4} verticalSpacing={4}>
        <Button variant="default" onClick={() => openCreateModal('sample')}>{t.createFromSample}</Button>
        <Button variant="default" onClick={() => openCreateModal('empty')}>{t.createEmpty}</Button>
        <Button variant="default" disabled={!current} onClick={() => openCreateModal('copy')}>{t.duplicate}</Button>
        <Button variant="default" c="red" disabled={!current || original} onClick={() => current && openRemoveModal(current, !!summary?.provided)}>
          {t.remove}
        </Button>
      </SimpleGrid>
    </Section>
  )
}
