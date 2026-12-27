import type { Action, Design, DesignElement, DialogButton, DialogInput } from './types'
import { t } from '../i18n'

export const newId = () => 'e' + crypto.getRandomValues(new Uint32Array(1))[0].toString(36)
export const noAction = (): Action => ({ type: 'none', value: '', close: false })

export const box = (name: string, x: number, y: number, w: number, h: number, rest: Partial<DesignElement> = {}) =>
  ({ id: newId(), type: 'box', name, x, y, w, h, ...rest }) as DesignElement

export const label = (text: string, x: number, y: number, w: number, h: number, rest: Partial<DesignElement> = {}) =>
  box(text, x, y, w, h, { text, size: 8, font: 'DotGothic16', color: '#ffffff', align: 'left', ...rest })

export const PRESETS: { key: string; label: string; make: () => DesignElement }[] = [
  {
    key: 'panel',
    label: t.panel,
    make: () => box(t.panel, 20, 20, 160, 80, { fill: '#231f33f2', stroke: '#0f0c18', strokeWidth: 1, bevel: true }),
  },
  { key: 'text', label: t.textElement, make: () => label(t.textElement, 20, 20, 100, 16) },
  {
    key: 'button',
    label: t.button,
    make: () =>
      label(t.button, 20, 20, 90, 22, {
        fill: '#6f6f6f',
        stroke: '#000000',
        strokeWidth: 1,
        bevel: true,
        align: 'center',
        shadow: true,
        action: { type: 'command', value: 'help', close: true },
      }),
  },
  {
    key: 'live',
    label: t.liveText,
    make: () => ({
      id: newId(), type: 'live', name: t.liveText, x: 20, y: 22, w: 120, h: 9,
      text: t.livePreset, color: '#ffffff', align: 'left', shadow: true,
    }),
  },
  {
    key: 'figure',
    label: t.figure,
    make: () => ({ id: newId(), type: 'figure', name: t.figure, x: 20, y: 20, w: 70, h: 112 }),
  },
  {
    key: 'picture',
    label: t.picture,
    make: () => ({ id: newId(), type: 'picture', name: t.picture, x: 20, y: 20, w: 16, h: 16, set: 'icons', picture: '{item:id}' }),
  },
  {
    key: 'hotspot',
    label: t.clickArea,
    make: () => ({
      id: newId(), type: 'hotspot', name: t.clickArea, x: 20, y: 20, w: 60, h: 30,
      action: { type: 'close', value: '', close: true },
    }),
  },
]

export const newInput = (n: number): DialogInput => ({
  key: `input${n}`, type: 'text', label: t.newInput, width: 200, initial: '', maxLength: 32, lines: 1,
  min: 0, max: 10, step: 1, options: ['A', 'B'],
})

export const newButton = (): DialogButton => ({
  label: t.submit, tooltip: '', width: 150, action: { type: 'event', value: 'submit', close: true },
})

export const emptyDesign = (id: string): Design => ({
  format: 1, id, title: id, width: 300, height: 197, scale: 4, closeOnEscape: true,
  elements: [], inputs: [], buttons: [], buttonColumns: 2, layers: [], images: {}, fonts: {},
})

/** ホバー元の外側に付ける枠と、説明を出すパネル。どちらも後から自由に動かせる。 */
export const hoverFrame = (target: DesignElement): DesignElement =>
  box(t.highlightOf(target.name), target.x, target.y, target.w, target.h, {
    fill: '#ffc24a2e', stroke: '#ffc24a', strokeWidth: 1, radius: target.radius ?? 0, hoverOf: target.id, list: target.list,
  })

export const hoverText = (target: DesignElement, x: number, y: number, w: number, h: number, text: string) =>
  label(text, x, y, w, h, {
    name: t.descriptionOf(target.name), size: 8, color: '#f4efe4', fill: '#231f33', stroke: '#0f0c18', strokeWidth: 1,
    align: 'center', hoverOf: target.id, list: target.list,
  })
