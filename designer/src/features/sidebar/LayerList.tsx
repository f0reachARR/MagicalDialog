import { ActionIcon, Group, Text, UnstyledButton } from '@mantine/core'
import { IconArrowDown, IconArrowUp, IconLock, IconLockOpen } from '@tabler/icons-react'
import type { ReactNode } from 'react'
import { Section } from '../../components/Section'
import { isClickable } from '../../model/layers'
import type { Design, DesignElement } from '../../model/types'
import { patchElement, reorder, select, useEditor } from '../../store/editor'
import classes from './LayerList.module.css'
import { t } from '../../i18n'

const IconButton = (props: { label: string; pressed?: boolean; onClick: () => void; children: ReactNode }) => (
  <ActionIcon
    variant="subtle"
    color="gray"
    size="sm"
    title={props.label}
    aria-label={props.label}
    aria-pressed={props.pressed}
    onClick={props.onClick}
  >
    {props.children}
  </ActionIcon>
)

const badges = (e: DesignElement) =>
  [e.hoverOf && t.badgeHover, e.when && t.badgeCondition, isClickable(e) && t.badgeClick].filter(Boolean).join(t.badgeSeparator)

export function LayerList({ design }: { design: Design }) {
  const selected = useEditor((s) => s.selected)
  return (
    <Section title={t.layers}>
      <ul className={classes.list}>
        {design.elements.toReversed().map((e) => (
          <li key={e.id} className={classes.item} data-active={e.id === selected || undefined}>
            <UnstyledButton className={classes.name} onClick={() => select(e.id)}>
              <Text size="xs" truncate>{e.name || e.type}</Text>
              <Text size="xs" c="dimmed" style={{ flex: 'none' }}>{badges(e)}</Text>
            </UnstyledButton>
            <Group gap={0} wrap="nowrap">
              <IconButton label={t.lock} pressed={!!e.locked} onClick={() => patchElement(e.id, { locked: !e.locked }, '')}>
                {e.locked ? <IconLock size={13} /> : <IconLockOpen size={13} opacity={0.4} />}
              </IconButton>
              <IconButton label={t.bringForward} onClick={() => reorder(e.id, 1)}><IconArrowUp size={13} /></IconButton>
              <IconButton label={t.sendBackward} onClick={() => reorder(e.id, -1)}><IconArrowDown size={13} /></IconButton>
            </Group>
          </li>
        ))}
      </ul>
    </Section>
  )
}
