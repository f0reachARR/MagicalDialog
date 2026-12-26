import type { Options } from '../../components/fields'
import type { DesignElement } from '../../model/types'

export const ALIGN: Options<'left' | 'center' | 'right'> = [
  ['left', '左'],
  ['center', '中央'],
  ['right', '右'],
]

export type SetField = <K extends keyof DesignElement>(key: K) => (value: DesignElement[K]) => void

export interface FieldProps {
  element: DesignElement
  set: SetField
}
