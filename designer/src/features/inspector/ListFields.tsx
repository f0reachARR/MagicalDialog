import { SimpleGrid, TextInput } from '@mantine/core'
import { useState } from 'react'
import { Hint, NumberField } from '../../components/fields'
import { isOutside, MAX_CELLS, withLists } from '../../model/lists'
import type { Design } from '../../model/types'
import { update } from '../../store/editor'
import { ItemList } from './ItemList'
import { Section } from '../../components/Section'
import { t } from '../../i18n'

const KEY = /^[A-Za-z0-9][A-Za-z0-9_-]{0,63}$/

/** 打っている途中で他の一覧と同じ名前になると、要素の所属が混ざるので、打ち終わってから伝える。 */
function NameField({ value, taken, onChange }: { value: string; taken: string[]; onChange: (value: string) => void }) {
  const [draft, setDraft] = useState<string | null>(null)
  const error = draft !== null && (!KEY.test(draft) ? t.badListName : taken.includes(draft) ? t.alreadyExists(draft) : null)
  const commit = () => {
    if (draft !== null && !error && draft !== value) onChange(draft)
    setDraft(null)
  }
  return (
    <TextInput
      label={t.name}
      value={draft ?? value}
      error={error}
      onChange={(e) => setDraft(e.currentTarget.value)}
      onBlur={commit}
      onKeyDown={(e) => e.key === 'Enter' && commit()}
    />
  )
}

/** 同じ形の枠を並べる一覧の設定。 */
export function ListFields({ design: d }: { design: Design }) {
  const lists = d.lists ?? []
  const free = () => {
    let name = 'item'
    for (let i = 2; lists.some((l) => l.key === name); i++) name = `item${i}`
    return name
  }
  return (
    <Section title={t.lists}>
      <Hint>{t.listsHint}</Hint>
      <ItemList
        items={lists}
        title={(l) => l.key}
        addLabel={t.addList}
        create={() => ({ key: free(), columns: 2, rows: 2, dx: 60, dy: 45 })}
        onChange={(next, key) => update((design) => withLists(design, next), key && `list${key}`)}
      >
        {(list, patch) => (
          <>
            <NameField value={list.key} taken={lists.filter((l) => l !== list).map((l) => l.key)} onChange={(key) => patch({ key })} />
            <SimpleGrid cols={2} spacing="xs">
              <NumberField label={t.columns} value={list.columns} min={1} max={MAX_CELLS} snap={Math.round} onChange={(columns) => patch({ columns })} />
              <NumberField label={t.rows} value={list.rows} min={1} max={MAX_CELLS} snap={Math.round} onChange={(rows) => patch({ rows })} />
              <NumberField label={t.columnDistance} value={list.dx} min={1} max={1024} snap={Math.round} onChange={(dx) => patch({ dx })} />
              {/* 動的テキストの行に合わせる */}
              <NumberField label={t.rowDistance} value={list.dy} min={9} max={1024} step={9} snap={(v) => Math.max(1, Math.round(v / 9)) * 9} onChange={(dy) => patch({ dy })} />
            </SimpleGrid>
            {list.columns * list.rows > MAX_CELLS && <Hint warn>{t.tooManyCells(MAX_CELLS)}</Hint>}
            {isOutside(d, list) && <Hint warn>{t.listOutside}</Hint>}
          </>
        )}
      </ItemList>
    </Section>
  )
}
