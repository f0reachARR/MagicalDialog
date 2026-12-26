import { Button, Group } from '@mantine/core'
import { Hint } from '../../components/fields'
import { Section } from '../../components/Section'
import { hoverFrame, hoverText } from '../../model/presets'
import type { Design, DesignElement } from '../../model/types'
import { addElement, select } from '../../store/editor'
import { useWorkspace } from '../../store/workspace'

/** ホバー元の要素に、カーソルを乗せている間の表示を付ける。 */
export function HoverEditor({ design, element }: { design: Design; element: DesignElement }) {
  const enabled = useWorkspace((s) => s.meta.hoverEffects)
  const shown = design.elements.filter((e) => e.hoverOf === element.id)
  const below = Math.min(design.height - 24, element.y + element.h + 4)
  return (
    <Section title="ホバー時の表示">
      {shown.map((e) => (
        <Button key={e.id} variant="subtle" justify="flex-start" onClick={() => select(e.id)}>
          {e.name || e.type}
        </Button>
      ))}
      <Group grow gap={4}>
        <Button variant="default" onClick={() => addElement(hoverText(element, element.x, below, Math.max(120, element.w), 20, '説明'))}>
          説明を追加
        </Button>
        <Button variant="default" onClick={() => addElement(hoverFrame(element))}>強調を追加</Button>
      </Group>
      <Hint>
        キャンバス内の好きな場所に置けます。対応していない版のクライアントには、ツールチップが代わりに出ます。
      </Hint>
      {!enabled && <Hint warn>config.yml の hover-effects が false なので、今はゲーム内に表示されません。</Hint>}
    </Section>
  )
}
