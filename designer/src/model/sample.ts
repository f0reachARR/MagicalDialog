import { iconUrl, ICONS, type IconName } from './icons'
import { box, emptyDesign, label, newId } from './presets'
import type { Design, DesignElement } from './types'

const INK = '#0f0c18'
const BASE = '#231f33'
const PANEL = '#2f2a45'
const SLOT = '#453e61'
const GOLD = '#ffc24a'
const RED = '#c8434a'
const TEXT = '#f4efe4'
const MUTED = '#b3abc9'

const DESTINATIONS: { title: string; icon: IconName; detail: string; command: string }[] = [
  { title: 'ロビー', icon: 'house', detail: '最初の広場に戻ります。掲示板と案内所、各ワールドへのゲートがあります。', command: 'spawn' },
  { title: '資源ワールド', icon: 'pickaxe', detail: '素材を集めるための世界です。毎週月曜の朝にリセットされます。', command: 'warp resource' },
  { title: 'アスレチック', icon: 'flag', detail: '全 12 コースに挑戦できます。自己ベストは自動で記録されます。', command: 'warp parkour' },
  { title: 'ショップ', icon: 'gem', detail: '素材を売り買いできます。買取価格は 1 日ごとに変わります。', command: 'warp shop' },
  { title: '闘技場', icon: 'sword', detail: 'プレイヤー同士で戦えます。倒れても持ち物は失いません。', command: 'warp arena' },
  { title: 'ルール', icon: 'book', detail: 'サーバーのルールと、困ったときの連絡先を確認できます。', command: 'rules' },
]

const image = (name: string, src: IconName, x: number, y: number, size: number, hoverOf?: string): DesignElement => ({
  id: newId(), type: 'image', name, src, fit: 'contain', pixelated: true, x, y, w: size, h: size, hoverOf,
})

/** 左の欄。何も指していないときと、行き先を指しているときで同じ並びを使う。 */
const detail = (name: string, title: string, icon: IconName, text: string, hoverOf?: string): DesignElement[] => [
  label(title, 1, 33, 102, 88, {
    name: `${name}の名前`, size: 12, color: hoverOf ? GOLD : TEXT, valign: 'bottom', shadow: true,
    fill: hoverOf ? '#51446f' : PANEL, fill2: PANEL, hoverOf,
  }),
  image(`${name}の絵`, icon, 28, 43, 48, hoverOf),
  label(text, 1, 124, 102, 65, {
    name: `${name}の説明`, size: 8, color: hoverOf ? TEXT : MUTED, valign: 'top', fill: BASE, hoverOf,
  }),
]

/** 新規作成時の見本。升目にカーソルを合わせると、左の欄に説明が出る行き先メニュー。 */
export function sampleDesign(id: string): Design {
  const elements: DesignElement[] = [
    box('見出しの帯', 0, 0, 300, 29, { fill: PANEL, fill2: BASE, stroke: INK, strokeWidth: 1 }),
    box('見出しの線', 1, 1, 298, 2, { fill: GOLD }),
    box('見出しの印', 1, 3, 6, 25, { fill: RED }),
    label('サーバーメニュー', 11, 5, 170, 22, { name: '見出し', size: 16, color: TEXT, shadow: true }),
    {
      id: newId(), type: 'live', name: '接続人数', x: 206, y: 13, w: 86, h: 9,
      text: `<${GOLD}>●</${GOLD}> {online}/{max} 人`, color: TEXT, align: 'right', shadow: true,
    },

    box('説明欄', 0, 32, 104, 158, { fill: BASE, stroke: INK, strokeWidth: 1 }),
    ...detail('案内', '行き先', 'compass', '右の升目にカーソルを合わせると、説明が出ます。'),
    box('説明欄の線', 1, 121, 102, 1, { fill: RED }),

    box('升目の台', 107, 32, 193, 158, { fill: BASE, stroke: INK, strokeWidth: 1 }),

    box('下の帯', 0, 193, 300, 22, { fill: BASE, stroke: INK, strokeWidth: 1 }),
    {
      id: newId(), type: 'live', name: 'プレイヤー情報', x: 8, y: 202, w: 220, h: 9,
      text: `<${GOLD}>{player}</${GOLD}>　レベル {level}　Ping {ping}ms`, color: MUTED, align: 'left', shadow: true,
    },
    label('閉じる', 246, 196, 50, 16, {
      size: 8, align: 'center', color: TEXT, shadow: true, fill: SLOT, stroke: INK, strokeWidth: 1, bevel: true,
      action: { type: 'close', value: '', close: true },
    }),
  ]
  const hovers: DesignElement[] = []
  DESTINATIONS.forEach(({ title, icon, detail: text, command }, i) => {
    const x = 113 + (i % 3) * 61
    const y = 38 + Math.floor(i / 3) * 75
    const slot = label(title, x, y, 59, 71, {
      size: 8, align: 'center', valign: 'bottom', color: TEXT, shadow: true,
      fill: SLOT, fill2: PANEL, stroke: INK, strokeWidth: 1, bevel: true,
      action: { type: 'command', value: command, close: true }, tooltip: text,
    })
    elements.push(slot, image(`${title}の絵`, icon, x + 14, y + 13, 32))
    hovers.push(
      box(`${title}の強調`, x, y, 59, 71, { fill: '#ffc24a2e', stroke: GOLD, strokeWidth: 1, hoverOf: slot.id }),
      ...detail(title, title, icon, text, slot.id),
    )
  })
  const images = Object.fromEntries(Object.keys(ICONS).map((name) => [name, iconUrl(name as IconName)]))
  return { ...emptyDesign(id), title: 'サーバーメニュー', height: 215, elements: [...elements, ...hovers], images }
}
