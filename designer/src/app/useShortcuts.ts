import { useEffect } from 'react'
import { copy, duplicate, paste, patchElement, redo, removeElement, select, selectedElement, undo, useEditor } from '../store/editor'
import { runSaving } from '../features/toolbar/saving'
import { save } from '../store/workspace'
import { t } from '../i18n'

/** 矢印キーで選択を動かす部品。 */
const ARROWS = 'input, [role=option]'
const TYPING = 'input:not([type=checkbox]):not([type=radio]), textarea, [role=dialog]'

/** @returns 処理したら true */
function handle(event: KeyboardEvent): boolean {
  const mod = event.ctrlKey || event.metaKey
  const key = event.key.toLowerCase()
  if (mod && key === 'z') return event.shiftKey ? redo() : undo(), true
  if (mod && key === 'y') return redo(), true
  if (mod && key === 'v') return paste(), true

  const element = selectedElement(useEditor.getState())
  if (!element) return false
  if (mod && key === 'c') return copy(element), true
  if (mod && key === 'd') return duplicate(element), true
  if (key === 'delete' || key === 'backspace') return removeElement(element.id), true
  if (key === 'escape') return select(null), true
  if (key.startsWith('arrow') && !element.locked) {
    const step = event.shiftKey ? 10 : 1
    const dx = key === 'arrowleft' ? -1 : key === 'arrowright' ? 1 : 0
    const dy = key === 'arrowup' ? -1 : key === 'arrowdown' ? 1 : 0
    patchElement(
      element.id,
      { x: element.x + dx * step, y: element.y + dy * (element.type === 'live' ? 9 : step) },
      `${element.id}.nudge`,
    )
    return true
  }
  return false
}

export function useShortcuts() {
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 's') {
        event.preventDefault()
        runSaving(save, t.saved)
        return
      }
      const target = event.target as HTMLElement
      if (target.closest(TYPING) || (event.key.startsWith('Arrow') && target.closest(ARROWS))) return
      if (handle(event)) event.preventDefault()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])
}
