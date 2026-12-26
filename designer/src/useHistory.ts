import { useCallback, useRef, useState } from 'react'

interface State<T> {
  past: T[]
  present: T
  future: T[]
}

/** 取り消し可能な状態。同じ key の変更が続く間は 1 手にまとめる。 */
export function useHistory<T>(initial: T) {
  const [state, setState] = useState<State<T>>({ past: [], present: initial, future: [] })
  const last = useRef({ key: '', time: 0 })

  const update = useCallback((fn: (value: T) => T, key = '') => {
    const now = Date.now()
    const merge = key !== '' && last.current.key === key && now - last.current.time < 1000
    last.current = { key, time: now }
    setState((s) => {
      const present = fn(s.present)
      if (present === s.present) return s
      return { past: merge ? s.past : [...s.past.slice(-99), s.present], present, future: [] }
    })
  }, [])

  const undo = useCallback(() => {
    last.current.key = ''
    setState((s) =>
      s.past.length ? { past: s.past.slice(0, -1), present: s.past.at(-1)!, future: [s.present, ...s.future] } : s,
    )
  }, [])

  const redo = useCallback(() => {
    last.current.key = ''
    setState((s) =>
      s.future.length ? { past: [...s.past, s.present], present: s.future[0], future: s.future.slice(1) } : s,
    )
  }, [])

  const reset = useCallback((value: T) => {
    last.current.key = ''
    setState({ past: [], present: value, future: [] })
  }, [])

  return { value: state.present, canUndo: state.past.length > 0, canRedo: state.future.length > 0, update, undo, redo, reset }
}
