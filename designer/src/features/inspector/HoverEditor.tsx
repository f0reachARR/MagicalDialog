import { Button, Group } from '@mantine/core'
import { Hint } from '../../components/fields'
import { Section } from '../../components/Section'
import { hoverFrame, hoverText } from '../../model/presets'
import type { Design, DesignElement } from '../../model/types'
import { addElement, select } from '../../store/editor'
import { useWorkspace } from '../../store/workspace'
import { t } from '../../i18n'

/** ホバー元の要素に、カーソルを乗せている間の表示を付ける。 */
export function HoverEditor({ design, element }: { design: Design; element: DesignElement }) {
  const enabled = useWorkspace((s) => s.meta.hoverEffects)
  const shown = design.elements.filter((e) => e.hoverOf === element.id)
  const below = Math.min(design.height - 24, element.y + element.h + 4)
  return (
    <Section title={t.hoverDisplay}>
      {shown.map((e) => (
        <Button key={e.id} variant="subtle" justify="flex-start" onClick={() => select(e.id)}>
          {e.name || e.type}
        </Button>
      ))}
      <Group grow gap={4}>
        <Button variant="default" onClick={() => addElement(hoverText(element, element.x, below, Math.max(120, element.w), 20, t.description))}>
          {t.addDescription}
        </Button>
        <Button variant="default" onClick={() => addElement(hoverFrame(element))}>{t.addHighlight}</Button>
      </Group>
      <Hint>
        {t.hoverHint}
      </Hint>
      {!enabled && <Hint warn>{t.hoverDisabled}</Hint>}
    </Section>
  )
}
