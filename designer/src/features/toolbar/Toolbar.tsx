import { ActionIcon, Button, FileButton, Group, Select, Title, Tooltip } from '@mantine/core'
import { IconArrowBackUp, IconArrowForwardUp } from '@tabler/icons-react'
import { attempt } from '../../components/notify'
import { PRESETS } from '../../model/presets'
import { addElement, isDirty, redo, undo, useEditor } from '../../store/editor'
import { refresh, save, setPlayer, showInGame, useWorkspace } from '../../store/workspace'
import { importImage } from './assets'

function AddButtons({ disabled }: { disabled: boolean }) {
  return (
    <Button.Group aria-label="要素の追加">
      {PRESETS.map((p) => (
        <Button key={p.key} variant="default" disabled={disabled} onClick={() => addElement(p.make())}>
          {p.label}
        </Button>
      ))}
      <FileButton accept="image/*" onChange={(file) => file && attempt(() => importImage(file))}>
        {(props) => (
          <Button variant="default" disabled={disabled} {...props}>
            画像
          </Button>
        )}
      </FileButton>
    </Button.Group>
  )
}

function HistoryButtons() {
  const canUndo = useEditor((s) => s.past.length > 0)
  const canRedo = useEditor((s) => s.future.length > 0)
  return (
    <ActionIcon.Group>
      <Tooltip label="元に戻す（Ctrl+Z）">
        <ActionIcon variant="default" size={30} aria-label="元に戻す" disabled={!canUndo} onClick={undo}>
          <IconArrowBackUp size={16} />
        </ActionIcon>
      </Tooltip>
      <Tooltip label="やり直す（Ctrl+Shift+Z）">
        <ActionIcon variant="default" size={30} aria-label="やり直す" disabled={!canRedo} onClick={redo}>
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
        aria-label="表示先のプレイヤー"
        placeholder="オンラインの人がいません"
        value={player}
        data={meta.players}
        onChange={setPlayer}
        onDropdownOpen={() => attempt(refresh)}
      />
      <Button
        variant="default"
        disabled={disabled || !player || busy}
        onClick={() => attempt(showInGame, `${player} の画面に表示しました`)}
      >
        ゲームで見る
      </Button>
      <Button disabled={disabled || !dirty} loading={busy} onClick={() => attempt(save, '保存しました')}>
        {dirty ? '保存' : '保存済み'}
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
