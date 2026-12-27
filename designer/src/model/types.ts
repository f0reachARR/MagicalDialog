export type ActionType = 'none' | 'command' | 'console' | 'open' | 'close' | 'url' | 'copy' | 'event'

export interface Action {
  type: ActionType
  value: string
  close: boolean
  /** 別のダイアログを開くときに渡す {arg:名前} の値 */
  args?: Record<string, string>
}

export interface Condition {
  type: 'permission' | 'equals' | 'notEquals'
  left: string
  right: string
}

export type ElementType = 'box' | 'image' | 'live' | 'figure' | 'hotspot'

/** 座標と大きさは GUI ピクセル（整数）。 */
export interface DesignElement {
  id: string
  type: ElementType
  name: string
  x: number
  y: number
  w: number
  h: number
  locked?: boolean
  opacity?: number
  // box
  fill?: string | null
  fill2?: string | null
  radius?: number
  stroke?: string | null
  strokeWidth?: number
  /** 左上を明るく、右下を暗くして、バニラのボタンのように見せる */
  bevel?: boolean
  // box / live
  text?: string
  color?: string
  align?: 'left' | 'center' | 'right'
  shadow?: boolean
  // box
  font?: string
  size?: number
  bold?: boolean
  valign?: 'top' | 'middle' | 'bottom'
  // image
  src?: string
  fit?: 'contain' | 'cover' | 'stretch'
  pixelated?: boolean
  /** コマ数。2 以上なら、src はコマを縦に並べた画像 */
  frames?: number
  /** 1 コマを見せるティック数（1 秒 = 20 ティック） */
  frameTicks?: number
  // figure。src があればその画像、なければ player、それもなければ開いた本人のスキンを使う
  /** スキンを使うプレイヤーの名前。{player} なども書ける */
  player?: string
  spin?: boolean
  /** 保存するときに決まる、焼き込んだスキンのキー */
  skin?: string
  // 共通
  action?: Action
  tooltip?: string
  when?: Condition
  /** この ID の要素にカーソルが乗っている間だけ表示する。live と hotspot には指定できない。 */
  hoverOf?: string
}

export interface DialogInput {
  key: string
  type: 'text' | 'boolean' | 'number' | 'option'
  label: string
  width: number
  initial: string
  maxLength: number
  lines: number
  min: number
  max: number
  step: number
  options: string[]
}

export interface DialogButton {
  label: string
  tooltip: string
  width: number
  action: Action
}

export interface Layer {
  key: string
  x: number
  y: number
  w: number
  h: number
  /** この要素の表示条件に従う */
  element?: string
  /** この要素にカーソルが乗っている間だけ表示する */
  hover?: string
  /** 2 以上なら、高さ h のコマを縦に並べた画像 */
  frames?: number
  frameTicks?: number
}

export interface Design {
  format: 1
  id: string
  title: string
  width: number
  height: number
  scale: number
  closeOnEscape: boolean
  elements: DesignElement[]
  inputs: DialogInput[]
  buttons: DialogButton[]
  buttonColumns: number
  layers: Layer[]
  images: Record<string, string>
  fonts: Record<string, string>
}

export interface DialogSummary {
  id: string
  title: string
  loaded: boolean
  modified: number
}

export interface Meta {
  consoleActions: boolean
  hoverEffects: boolean
  /** 統合版の人にも画面を出すか */
  bedrock: boolean
  players: string[]
}
