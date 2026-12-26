import { Checkbox, Group, Select, Text } from '@mantine/core'
import { placeOnScreen, SCREENS } from '../../model/geometry'
import type { Design } from '../../model/types'
import { setView, useView } from '../../store/view'

const ZOOMS = [1, 1.5, 2, 3, 4]

export function ViewBar({ design }: { design: Design }) {
  const { screen, zoom, showHits } = useView()
  const place = placeOnScreen(design, SCREENS[screen])
  const hasHover = design.elements.some((e) => e.hoverOf)
  return (
    <Group gap="md" px="sm" py={6} bg="var(--mantine-color-body)" style={{ borderTop: '1px solid var(--mantine-color-default-border)' }}>
      <Select
        w={190}
        aria-label="画面の大きさ"
        value={String(screen)}
        data={SCREENS.map((s, i) => ({ value: String(i), label: s.label }))}
        onChange={(v) => setView({ screen: Number(v) })}
      />
      <Select
        w={90}
        aria-label="表示の拡大率"
        value={String(zoom)}
        data={ZOOMS.map((z) => ({ value: String(z), label: `${z * 100}%` }))}
        onChange={(v) => setView({ zoom: Number(v) })}
      />
      <Checkbox size="xs" label="クリック領域を表示" checked={showHits} onChange={(e) => setView({ showHits: e.currentTarget.checked })} />
      {place.tooWide && <Text size="xs" fw={600} c="orange.8">この画面では左右がはみ出します</Text>}
      {place.scrolls && (
        <Text size="xs" fw={600} c="orange.8">
          この画面では縦スクロールになります{hasHover && '（スクロールすると、ホバー表示の位置がずれます）'}
        </Text>
      )}
    </Group>
  )
}
