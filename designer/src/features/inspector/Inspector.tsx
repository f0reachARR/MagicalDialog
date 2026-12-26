import { selectedElement, useEditor } from '../../store/editor'
import { DialogInspector } from './DialogInspector'
import { ElementInspector } from './ElementInspector'

/** 選択中の要素があればその設定、なければダイアログ全体の設定。 */
export function Inspector() {
  const design = useEditor((s) => s.design)
  const element = useEditor(selectedElement)
  if (!design) return null
  return element ? (
    // 別の要素に切り替えたとき、入力途中の値を引き継がない
    <ElementInspector key={element.id} design={design} element={element} />
  ) : (
    <DialogInspector key={design.id} design={design} />
  )
}
