import type { Options } from '../../components/fields'
import type { Design, DesignElement } from '../../model/types'
import { t } from '../../i18n'

export const ALIGN: Options<'left' | 'center' | 'right'> = [
  ['left', t.left],
  ['center', t.center],
  ['right', t.right],
]

export type SetField = <K extends keyof DesignElement>(key: K) => (value: DesignElement[K]) => void

export interface FieldProps {
  design: Design
  element: DesignElement
  set: SetField
}
