import { Box, Select } from '@mantine/core'
import { language, LANGUAGES, setLanguage, t, type Language } from '../../i18n'
import { useEditor } from '../../store/editor'
import { DialogList } from './DialogList'
import { LayerList } from './LayerList'

export function Sidebar() {
  const design = useEditor((s) => s.design)
  return (
    <>
      <DialogList />
      {design && <LayerList design={design} />}
      <Box p="sm" mt="auto">
        <Select label={t.language} value={language} data={LANGUAGES} onChange={(v) => v && setLanguage(v as Language)} />
      </Box>
    </>
  )
}
