import { useEditor } from '../../store/editor'
import { DialogList } from './DialogList'
import { LayerList } from './LayerList'

export function Sidebar() {
  const design = useEditor((s) => s.design)
  return (
    <>
      <DialogList />
      {design && <LayerList design={design} />}
    </>
  )
}
