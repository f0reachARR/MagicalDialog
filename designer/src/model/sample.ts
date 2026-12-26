import { iconUrl, ICONS, type IconName } from './icons'
import { box, emptyDesign, label, newId } from './presets'
import type { Design, DesignElement } from './types'
import { t } from '../i18n'

const INK = '#0f0c18'
const BASE = '#231f33'
const PANEL = '#2f2a45'
const SLOT = '#453e61'
const GOLD = '#ffc24a'
const RED = '#c8434a'
const TEXT = '#f4efe4'
const MUTED = '#b3abc9'

const DESTINATIONS: { key: keyof typeof t.sample.places; icon: IconName; command: string }[] = [
  { key: 'lobby', icon: 'house', command: 'spawn' },
  { key: 'resource', icon: 'pickaxe', command: 'warp resource' },
  { key: 'parkour', icon: 'flag', command: 'warp parkour' },
  { key: 'shop', icon: 'gem', command: 'warp shop' },
  { key: 'arena', icon: 'sword', command: 'warp arena' },
  { key: 'rules', icon: 'book', command: 'rules' },
]

const image = (name: string, src: IconName, x: number, y: number, size: number, hoverOf?: string): DesignElement => ({
  id: newId(), type: 'image', name, src, fit: 'contain', pixelated: true, x, y, w: size, h: size, hoverOf,
})

/** 左の欄。何も指していないときと、行き先を指しているときで同じ並びを使う。 */
const detail = (name: string, title: string, icon: IconName, text: string, hoverOf?: string): DesignElement[] => [
  label(title, 1, 33, 102, 88, {
    name: t.sample.titleOf(name), size: 12, color: hoverOf ? GOLD : TEXT, valign: 'bottom', shadow: true,
    fill: hoverOf ? '#51446f' : PANEL, fill2: PANEL, hoverOf,
  }),
  image(t.sample.iconOf(name), icon, 28, 43, 48, hoverOf),
  label(text, 1, 124, 102, 65, {
    name: t.descriptionOf(name), size: 8, color: hoverOf ? TEXT : MUTED, valign: 'top', fill: BASE, hoverOf,
  }),
]

/** 新規作成時の見本。升目にカーソルを合わせると、左の欄に説明が出る行き先メニュー。 */
export function sampleDesign(id: string): Design {
  const elements: DesignElement[] = [
    box(t.sample.headerBand, 0, 0, 300, 29, { fill: PANEL, fill2: BASE, stroke: INK, strokeWidth: 1 }),
    box(t.sample.headerLine, 1, 1, 298, 2, { fill: GOLD }),
    box(t.sample.headerMark, 1, 3, 6, 25, { fill: RED }),
    label(t.sample.serverMenu, 11, 5, 170, 22, { name: t.sample.header, size: 16, color: TEXT, shadow: true }),
    {
      id: newId(), type: 'live', name: t.sample.online, x: 206, y: 13, w: 86, h: 9,
      text: `<${GOLD}>●</${GOLD}> ${t.sample.peopleOnline}`, color: TEXT, align: 'right', shadow: true,
    },

    box(t.sample.detailPanel, 0, 32, 104, 158, { fill: BASE, stroke: INK, strokeWidth: 1 }),
    ...detail(t.sample.guide, t.sample.destinations, 'compass', t.sample.destinationsText),
    box(t.sample.detailLine, 1, 121, 102, 1, { fill: RED }),

    box(t.sample.slots, 107, 32, 193, 158, { fill: BASE, stroke: INK, strokeWidth: 1 }),

    box(t.sample.footer, 0, 193, 300, 22, { fill: BASE, stroke: INK, strokeWidth: 1 }),
    {
      id: newId(), type: 'live', name: t.sample.player, x: 8, y: 202, w: 220, h: 9,
      text: `<${GOLD}>{player}</${GOLD}>${t.sample.playerInfo}`, color: MUTED, align: 'left', shadow: true,
    },
    label(t.sample.close, 246, 196, 50, 16, {
      size: 8, align: 'center', color: TEXT, shadow: true, fill: SLOT, stroke: INK, strokeWidth: 1, bevel: true,
      action: { type: 'close', value: '', close: true },
    }),
  ]
  const hovers: DesignElement[] = []
  DESTINATIONS.forEach(({ key, icon, command }, i) => {
    const { title, text } = t.sample.places[key]
    const x = 113 + (i % 3) * 61
    const y = 38 + Math.floor(i / 3) * 75
    const slot = label(title, x, y, 59, 71, {
      size: 8, align: 'center', valign: 'bottom', color: TEXT, shadow: true,
      fill: SLOT, fill2: PANEL, stroke: INK, strokeWidth: 1, bevel: true,
      action: { type: 'command', value: command, close: true }, tooltip: text,
    })
    elements.push(slot, image(t.sample.iconOf(title), icon, x + 14, y + 13, 32))
    hovers.push(
      box(t.highlightOf(title), x, y, 59, 71, { fill: '#ffc24a2e', stroke: GOLD, strokeWidth: 1, hoverOf: slot.id }),
      ...detail(title, title, icon, text, slot.id),
    )
  })
  const images = Object.fromEntries(Object.keys(ICONS).map((name) => [name, iconUrl(name as IconName)]))
  return { ...emptyDesign(id), title: t.sample.serverMenu, height: 215, elements: [...elements, ...hovers], images }
}
