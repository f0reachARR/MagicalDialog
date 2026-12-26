import type { Action, Design, DesignElement, DialogButton, DialogInput } from './types'

export const newId = () => 'e' + crypto.getRandomValues(new Uint32Array(1))[0].toString(36)
export const noAction = (): Action => ({ type: 'none', value: '', close: false })

const box = (name: string, x: number, y: number, w: number, h: number, rest: Partial<DesignElement> = {}) =>
  ({ id: newId(), type: 'box', name, x, y, w, h, ...rest }) as DesignElement

const label = (text: string, x: number, y: number, w: number, h: number, rest: Partial<DesignElement> = {}) =>
  box(text, x, y, w, h, { text, size: 10, font: 'DotGothic16', color: '#ffffff', align: 'left', ...rest })

export const PRESETS: { key: string; label: string; make: () => DesignElement }[] = [
  {
    key: 'panel',
    label: 'パネル',
    make: () => box('パネル', 20, 20, 160, 80, { fill: '#1d2a24e6', stroke: '#6f8f7c', strokeWidth: 1, radius: 4 }),
  },
  { key: 'text', label: 'テキスト', make: () => label('テキスト', 20, 20, 100, 16) },
  {
    key: 'button',
    label: 'ボタン',
    make: () =>
      label('ボタン', 20, 20, 90, 22, {
        fill: '#4f9a5b',
        fill2: '#2f6b3c',
        stroke: '#a9dcae',
        strokeWidth: 1,
        radius: 3,
        align: 'center',
        shadow: true,
        action: { type: 'command', value: 'help', close: true },
      }),
  },
  {
    key: 'live',
    label: '動的テキスト',
    make: () => ({
      id: newId(), type: 'live', name: '動的テキスト', x: 20, y: 22, w: 120, h: 9,
      text: '{player} さん', color: '#ffffff', align: 'left', shadow: true,
    }),
  },
  {
    key: 'hotspot',
    label: 'クリック領域',
    make: () => ({
      id: newId(), type: 'hotspot', name: 'クリック領域', x: 20, y: 20, w: 60, h: 30,
      action: { type: 'close', value: '', close: true },
    }),
  },
]

export const newInput = (n: number): DialogInput => ({
  key: `input${n}`, type: 'text', label: '入力', width: 200, initial: '', maxLength: 32, lines: 1,
  min: 0, max: 10, step: 1, options: ['A', 'B'],
})

export const newButton = (): DialogButton => ({
  label: '送信', tooltip: '', width: 150, action: { type: 'event', value: 'submit', close: true },
})

export const emptyDesign = (id: string): Design => ({
  format: 1, id, title: id, width: 300, height: 197, scale: 4, closeOnEscape: true,
  elements: [], inputs: [], buttons: [], buttonColumns: 2, layers: [], images: {}, fonts: {},
})

/** ホバー元の外側に付ける枠と、説明を出すパネル。どちらも後から自由に動かせる。 */
export const hoverFrame = (target: DesignElement): DesignElement =>
  box(`${target.name} の強調`, target.x, target.y, target.w, target.h, {
    fill: '#ffffff1f', stroke: '#ffe9a8', strokeWidth: 1.5, radius: target.radius ?? 0, hoverOf: target.id,
  })

export const hoverText = (target: DesignElement, x: number, y: number, w: number, h: number, text: string) =>
  label(text, x, y, w, h, {
    name: `${target.name} の説明`, size: 9, color: '#f4e3ad', fill: '#0b1210f2', stroke: '#8a7a4b', strokeWidth: 1,
    radius: 3, align: 'center', hoverOf: target.id,
  })

/** 新規作成時の見本。カーソルを乗せると下の欄に説明が出るサーバーメニュー。 */
export function sampleDesign(id: string): Design {
  const cards = [
    { title: 'ロビー', text: '最初の広場へ戻る', detail: '掲示板と案内所、各ワールドへのゲートがあります', top: '#3d7f8c', bottom: '#24525d', command: 'spawn' },
    { title: '資源ワールド', text: '毎週リセットされる採掘場', detail: '毎週月曜の朝にリセットされます。建築には向きません', top: '#b0703a', bottom: '#6d4020', command: 'warp resource' },
    { title: 'アスレチック', text: '記録に挑戦する', detail: '全 12 コース。自己ベストは自動で記録されます', top: '#7a5aa8', bottom: '#47326b', command: 'warp parkour' },
    { title: 'ショップ', text: '素材の売買はこちら', detail: '買取価格は 1 日ごとに変わります', top: '#4c8a50', bottom: '#2b5730', command: 'warp shop' },
  ]
  const elements: DesignElement[] = [
    box('背景', 0, 0, 300, 215, { fill: '#16211ff2', fill2: '#0d1514f2', stroke: '#8a7a4b', strokeWidth: 1, radius: 6 }),
    box('見出しの帯', 1, 1, 298, 34, { fill: '#8a7a4b55', fill2: '#8a7a4b11', radius: 5 }),
    label('サーバーメニュー', 14, 7, 170, 22, { size: 16, color: '#f4e3ad', shadow: true, font: 'RocknRoll One' }),
    label('×', 272, 9, 18, 18, {
      name: '閉じる', align: 'center', size: 12, color: '#f0d9d2', fill: '#7d3a32', radius: 3,
      action: { type: 'close', value: '', close: true }, tooltip: '閉じる',
    }),
    {
      id: newId(), type: 'live', name: '接続人数', x: 180, y: 13, w: 84, h: 9,
      text: '<#a9dcae>●</#a9dcae> {online}/{max} 人', color: '#d9e3dc', align: 'right', shadow: true,
    },
    label('カーソルを乗せると説明が出ます', 14, 164, 272, 20, {
      name: '説明欄', size: 8, color: '#ffffff80', fill: '#ffffff0d', radius: 3, align: 'center',
    }),
  ]
  const hovers: DesignElement[] = []
  cards.forEach(({ title, text, detail, top, bottom, command }, i) => {
    const x = 14 + (i % 2) * 138
    const y = 44 + Math.floor(i / 2) * 58
    const card = box(title, x, y, 134, 52, {
      fill: top, fill2: bottom, stroke: '#ffffff33', strokeWidth: 1, radius: 4,
      action: { type: 'command', value: command, close: true }, tooltip: detail,
    })
    elements.push(
      card,
      label(title, x + 8, y + 7, 118, 18, { size: 13, shadow: true, font: 'RocknRoll One' }),
      label(text, x + 8, y + 29, 118, 14, { size: 8, color: '#ffffffcc' }),
    )
    hovers.push(hoverFrame(card), hoverText(card, 14, 164, 272, 20, detail))
  })
  elements.push({
    id: newId(), type: 'live', name: 'プレイヤー情報', x: 14, y: 193, w: 272, h: 9,
    text: '<yellow>{player}</yellow> さん　レベル {level}　Ping {ping}ms', color: '#c9d4cd', align: 'center', shadow: true,
  })
  return { ...emptyDesign(id), title: 'サーバーメニュー', height: 215, elements: [...elements, ...hovers] }
}
