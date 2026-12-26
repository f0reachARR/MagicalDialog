import { ActionIcon, Button, Group, Select, Title, Tooltip } from '@mantine/core'
import { IconArrowBackUp, IconArrowForwardUp } from '@tabler/icons-react'
import { FilePicker } from '../../components/FilePicker'
import { attempt } from '../../components/notify'
import { PRESETS } from '../../model/presets'
import { addElement, isDirty, redo, undo, useEditor } from '../../store/editor'
import { refresh, save, setPlayer, showInGame, useWorkspace } from '../../store/workspace'
import { importImage } from './assets'
import { runSaving } from './saving'
import { t } from '../../i18n'

function AddButtons({ disabled }: { disabled: boolean }) {
  return (
    <Button.Group aria-label={t.addElements}>
      {PRESETS.map((p) => (
        <Button key={p.key} variant="default" disabled={disabled} onClick={() => addElement(p.make())}>
          {p.label}
        </Button>
      ))}
      <FilePicker accept="image/*" onPick={importImage}>
        {(props) => (
          <Button variant="default" disabled={disabled} {...props}>
            {t.image}
          </Button>
        )}
      </FilePicker>
    </Button.Group>
  )
}

function HistoryButtons() {
  const canUndo = useEditor((s) => s.past.length > 0)
  const canRedo = useEditor((s) => s.future.length > 0)
  return (
    <ActionIcon.Group>
      <Tooltip label={t.undoHint}>
        <ActionIcon variant="default" size={30} aria-label={t.undo} disabled={!canUndo} onClick={undo}>
          <IconArrowBackUp size={16} />
        </ActionIcon>
      </Tooltip>
      <Tooltip label={t.redoHint}>
        <ActionIcon variant="default" size={30} aria-label={t.redo} disabled={!canRedo} onClick={redo}>
          <IconArrowForwardUp size={16} />
        </ActionIcon>
      </Tooltip>
    </ActionIcon.Group>
  )
}

function ServerButtons({ disabled }: { disabled: boolean }) {
  const { meta, player, busy } = useWorkspace()
  const dirty = useEditor(isDirty)
  return (
    <Group gap="xs" ml="auto" wrap="nowrap">
      <Select
        w={170}
        aria-label={t.targetPlayer}
        placeholder={t.nobodyOnline}
        value={player}
        data={meta.players}
        onChange={setPlayer}
        onDropdownOpen={() => attempt(refresh)}
      />
      <Button
        variant="default"
        disabled={disabled || !player || busy}
        onClick={() => runSaving(showInGame, t.shownTo(player))}
      >
        {t.showInGame}
      </Button>
      <Button disabled={disabled || !dirty} loading={busy} onClick={() => runSaving(save, t.saved)}>
        {dirty ? t.save : t.alreadySaved}
      </Button>
    </Group>
  )
}

export function Toolbar() {
  const disabled = useEditor((s) => s.design === null)
  return (
    <Group h="100%" px="sm" gap="md" wrap="nowrap" style={{ overflowX: 'auto' }}>
      <Title order={1} fz={19}>
        MagicalDialog
      </Title>
      <AddButtons disabled={disabled} />
      <HistoryButtons />
      <ServerButtons disabled={disabled} />
    </Group>
  )
}
