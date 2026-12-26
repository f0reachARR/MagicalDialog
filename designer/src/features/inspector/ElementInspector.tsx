import { CheckField, ColorField, NumberField, Section, SelectField, TextField } from './fields'
import { normalize, snapHeight, snapWidth } from './geometry'
import { newButton, newInput, noAction } from './presets'
import { BUILTIN_FONTS } from './render'
import type { Action, ActionType, Condition, Design, DesignElement, DialogButton, DialogInput } from './types'

const ACTIONS: readonly (readonly [ActionType, string])[] = [
  ['none', 'なし'],
  ['command', 'プレイヤーがコマンドを実行'],
  ['open', '別のダイアログを開く'],
  ['close', '閉じる'],
  ['url', 'URL を開く'],
  ['copy', 'クリップボードにコピー'],
  ['event', 'プラグインにイベントを送る'],
  ['console', 'コンソールで実行'],
]

const ACTION_VALUE: Partial<Record<ActionType, [string, string]>> = {
  command: ['コマンド', 'warp shop'],
  console: ['コマンド', 'give {player} diamond'],
  open: ['ダイアログ', 'shop'],
  url: ['URL', 'https://example.com'],
  copy: ['コピーする文字', 'play.example.com'],
  event: ['イベント名', 'buy_sword'],
}

function ActionEditor(props: { value: Action; dialogs: string[]; console: boolean; onChange: (a: Action) => void }) {
  const { value } = props
  const field = ACTION_VALUE[value.type]
  return (
    <>
      <SelectField
        label="動作"
        value={value.type}
        options={ACTIONS.filter(([type]) => type !== 'console' || props.console || value.type === 'console')}
        onChange={(type) => props.onChange({ type, value: '', close: type === 'command' || type === 'close' })}
      />
      {field && (
        <TextField
          label={field[0]}
          placeholder={field[1]}
          value={value.value}
          list={value.type === 'open' ? props.dialogs : undefined}
          onChange={(v) => props.onChange({ ...value, value: v })}
        />
      )}
      {['command', 'console', 'event'].includes(value.type) && (
        <CheckField label="実行時に閉じる" value={value.close} onChange={(close) => props.onChange({ ...value, close })} />
      )}
    </>
  )
}

const CONDITIONS = [
  ['always', '常に表示'],
  ['permission', '権限がある'],
  ['equals', '値が等しい'],
  ['notEquals', '値が異なる'],
] as const

function ConditionEditor(props: { value?: Condition; onChange: (c?: Condition) => void }) {
  const { value } = props
  return (
    <>
      <SelectField
        label="条件"
        value={value?.type ?? 'always'}
        options={CONDITIONS}
        onChange={(type) => props.onChange(type === 'always' ? undefined : { type, left: value?.left ?? '', right: value?.right ?? '' })}
      />
      {value && (
        <TextField
          label={value.type === 'permission' ? '権限' : '左辺'}
          placeholder={value.type === 'permission' ? 'group.vip' : '{arg:tab}'}
          value={value.left}
          onChange={(left) => props.onChange({ ...value, left })}
        />
      )}
      {value && value.type !== 'permission' && (
        <TextField label="右辺" value={value.right} onChange={(right) => props.onChange({ ...value, right })} />
      )}
    </>
  )
}

const ALIGN = [
  ['left', '左'],
  ['center', '中央'],
  ['right', '右'],
] as const

interface ElementProps {
  design: Design
  element: DesignElement
  dialogs: string[]
  console: boolean
  onChange: (patch: Partial<DesignElement>, key: string) => void
  onPickImage: () => void
  onPickFont: () => void
}

export function ElementInspector({ design, element: e, dialogs, console, onChange, onPickImage, onPickFont }: ElementProps) {
  const set = <K extends keyof DesignElement>(key: K) => (value: DesignElement[K]) => onChange({ [key]: value }, `${e.id}.${key}`)
  const geometry = (key: 'x' | 'y' | 'w' | 'h') => (value: number) => onChange(normalize({ ...e, [key]: value }), `${e.id}.${key}`)
  const fonts = [
    ...BUILTIN_FONTS.map((f) => [f.family, f.label] as const),
    ...Object.keys(design.fonts).map((name) => [name, name] as const),
  ]
  const covered = e.type === 'live' && design.elements.indexOf(e) < design.elements.findLastIndex((o) => o.type !== 'live')
  return (
    <>
      <Section title="要素">
        <TextField label="名前" value={e.name} onChange={set('name')} />
        <div className="grid2">
          <NumberField label="X" value={e.x} onChange={geometry('x')} />
          <NumberField label="Y" value={e.y} onChange={geometry('y')} step={e.type === 'live' ? 9 : 1} />
          <NumberField label="幅" value={e.w} min={1} max={2048} onChange={geometry('w')} />
          <NumberField label="高さ" value={e.h} min={1} max={2048} onChange={geometry('h')} step={e.type === 'live' ? 9 : 1} />
        </div>
        {e.type !== 'live' && e.type !== 'hotspot' && (
          <NumberField label="不透明度 %" value={Math.round((e.opacity ?? 1) * 100)} min={0} max={100} onChange={(v) => onChange({ opacity: v / 100 }, `${e.id}.opacity`)} />
        )}
      </Section>

      {e.type === 'live' && (
        <Section title="動的テキスト">
          <TextField label="内容" multiline value={e.text ?? ''} onChange={set('text')} />
          <p className="hint">
            {'{player} {online} {max} {world} {level} {health} {ping} {x} {y} {z} {arg:名前}、%PlaceholderAPI%、MiniMessage の書式が使えます。'}
          </p>
          <ColorField label="色" value={e.color ?? '#ffffff'} fallback="#ffffff" onChange={(v) => set('color')(v ?? '#ffffff')} />
          <SelectField label="揃え" value={e.align ?? 'left'} options={ALIGN} onChange={set('align')} />
          <CheckField label="影" value={e.shadow !== false} onChange={set('shadow')} />
          <p className="hint">ゲーム内のフォントで描くため、縦位置は 9px 刻みです。</p>
          {covered && <p className="hint warn">動的テキストは、重なり順に関係なく画像より手前に描かれます。</p>}
        </Section>
      )}

      {e.type === 'box' && (
        <>
          <Section title="文字">
            <TextField label="内容" multiline value={e.text ?? ''} onChange={set('text')} />
            <SelectField label="フォント" value={e.font ?? fonts[0][0]} options={fonts} onChange={set('font')} />
            <button type="button" className="link" onClick={onPickFont}>フォントファイルを追加</button>
            <div className="grid2">
              <NumberField label="大きさ" value={e.size ?? 10} min={4} max={200} step={0.5} onChange={set('size')} />
              <SelectField label="揃え" value={e.align ?? 'center'} options={ALIGN} onChange={set('align')} />
            </div>
            <SelectField
              label="縦位置"
              value={e.valign ?? 'middle'}
              options={[['top', '上'], ['middle', '中央'], ['bottom', '下']] as const}
              onChange={set('valign')}
            />
            <ColorField label="色" alpha value={e.color ?? '#ffffff'} fallback="#ffffff" onChange={(v) => set('color')(v ?? '#ffffff')} />
            <div className="grid2">
              <CheckField label="太字" value={!!e.bold} onChange={set('bold')} />
              <CheckField label="影" value={!!e.shadow} onChange={set('shadow')} />
            </div>
          </Section>
          <Section title="塗りと枠">
            <ColorField label="塗り" alpha optional value={e.fill ?? null} fallback="#2d3b35" onChange={set('fill')} />
            <ColorField label="塗り（下端）" alpha optional value={e.fill2 ?? null} fallback="#1a2420" onChange={set('fill2')} />
            <ColorField label="枠" alpha optional value={e.stroke ?? null} fallback="#8a9a90" onChange={set('stroke')} />
            <div className="grid2">
              <NumberField label="枠の太さ" value={e.strokeWidth ?? 1} min={0} max={50} step={0.5} onChange={set('strokeWidth')} />
              <NumberField label="角丸" value={e.radius ?? 0} min={0} max={200} onChange={set('radius')} />
            </div>
          </Section>
        </>
      )}

      {e.type === 'image' && (
        <Section title="画像">
          <button type="button" onClick={onPickImage}>画像を差し替える</button>
          <SelectField
            label="収め方"
            value={e.fit ?? 'contain'}
            options={[['contain', '全体を収める'], ['cover', '枠を埋める'], ['stretch', '引き伸ばす']] as const}
            onChange={set('fit')}
          />
          <CheckField label="ドット絵として拡大" value={!!e.pixelated} onChange={set('pixelated')} />
        </Section>
      )}

      {e.type !== 'live' && (
        <Section title="クリック">
          <ActionEditor value={e.action ?? noAction()} dialogs={dialogs} console={console} onChange={set('action')} />
          <TextField label="ツールチップ" multiline value={e.tooltip ?? ''} onChange={set('tooltip')} />
        </Section>
      )}
      <Section title="表示条件">
        <ConditionEditor value={e.when} onChange={set('when')} />
      </Section>
    </>
  )
}

interface DialogProps {
  design: Design
  dialogs: string[]
  console: boolean
  onChange: (patch: Partial<Design>, key: string) => void
}

export function DialogInspector({ design: d, dialogs, console, onChange }: DialogProps) {
  const input = (i: number, patch: Partial<DialogInput>) =>
    onChange({ inputs: d.inputs.map((v, j) => (i === j ? { ...v, ...patch } : v)) }, `input${i}.${Object.keys(patch)}`)
  const button = (i: number, patch: Partial<DialogButton>) =>
    onChange({ buttons: d.buttons.map((v, j) => (i === j ? { ...v, ...patch } : v)) }, `button${i}.${Object.keys(patch)}`)
  return (
    <>
      <Section title="ダイアログ">
        <TextField label="表示名" value={d.title} onChange={(title) => onChange({ title }, 'title')} />
        <div className="grid2">
          <NumberField label="幅" value={d.width} min={40} max={1024} step={2} onChange={(v) => onChange({ width: snapWidth(v) }, 'width')} />
          <NumberField label="高さ" value={d.height} min={26} max={512} step={9} onChange={(v) => onChange({ height: snapHeight(v) }, 'height')} />
        </div>
        <p className="hint">幅は偶数、高さは 9 の倍数 + 8 に揃います。</p>
        <SelectField
          label="画像の解像度"
          value={String(d.scale)}
          options={[['1', '1 倍'], ['2', '2 倍'], ['3', '3 倍'], ['4', '4 倍']] as const}
          onChange={(v) => onChange({ scale: Number(v) }, 'scale')}
        />
        <p className="hint">プレイヤーの GUI の大きさと同じ倍率で最も鮮明になります。1080p の自動設定は 4 です。</p>
        <CheckField label="Esc キーで閉じられる" value={d.closeOnEscape} onChange={(closeOnEscape) => onChange({ closeOnEscape }, 'esc')} />
      </Section>

      <Section title="標準の入力欄">
        <p className="hint">キャンバスの下に並びます。値は標準ボタンからだけ送信でき、コマンド内で {'{input:キー}'} として使えます。</p>
        {d.inputs.map((v, i) => (
          <details key={i} open>
            <summary>
              {v.label || v.key}
              <button type="button" className="link" onClick={() => onChange({ inputs: d.inputs.filter((_, j) => j !== i) }, '')}>削除</button>
            </summary>
            <SelectField
              label="種類"
              value={v.type}
              options={[['text', '文字'], ['boolean', 'チェック'], ['number', '数値スライダー'], ['option', '選択肢']] as const}
              onChange={(type) => input(i, { type, initial: '' })}
            />
            <TextField label="キー" value={v.key} onChange={(key) => input(i, { key })} />
            <TextField label="ラベル" value={v.label} onChange={(label) => input(i, { label })} />
            {v.type !== 'boolean' && <NumberField label="幅" value={v.width} min={1} max={1024} onChange={(width) => input(i, { width })} />}
            {v.type === 'text' && (
              <>
                <TextField label="初期値" value={v.initial} onChange={(initial) => input(i, { initial })} />
                <div className="grid2">
                  <NumberField label="最大文字数" value={v.maxLength} min={1} max={10000} onChange={(maxLength) => input(i, { maxLength })} />
                  <NumberField label="行数" value={v.lines} min={1} max={50} onChange={(lines) => input(i, { lines })} />
                </div>
              </>
            )}
            {v.type === 'boolean' && (
              <CheckField label="初期状態でオン" value={v.initial === 'true'} onChange={(on) => input(i, { initial: String(on) })} />
            )}
            {v.type === 'number' && (
              <div className="grid2">
                <NumberField label="最小" value={v.min} onChange={(min) => input(i, { min })} />
                <NumberField label="最大" value={v.max} onChange={(max) => input(i, { max })} />
                <NumberField label="刻み" value={v.step} min={0} step={0.1} onChange={(step) => input(i, { step })} />
              </div>
            )}
            {v.type === 'option' && (
              <TextField label="選択肢（1 行に 1 つ）" multiline value={v.options.join('\n')} onChange={(t) => input(i, { options: t.split('\n') })} />
            )}
          </details>
        ))}
        <button type="button" onClick={() => onChange({ inputs: [...d.inputs, newInput(d.inputs.length + 1)] }, '')}>入力欄を追加</button>
      </Section>

      <Section title="標準ボタン">
        {d.buttons.length > 0 && (
          <NumberField label="列数" value={d.buttonColumns} min={1} max={8} onChange={(buttonColumns) => onChange({ buttonColumns }, 'columns')} />
        )}
        {d.buttons.map((v, i) => (
          <details key={i} open>
            <summary>
              {v.label || 'ボタン'}
              <button type="button" className="link" onClick={() => onChange({ buttons: d.buttons.filter((_, j) => j !== i) }, '')}>削除</button>
            </summary>
            <TextField label="ラベル" value={v.label} onChange={(label) => button(i, { label })} />
            <NumberField label="幅" value={v.width} min={1} max={1024} onChange={(width) => button(i, { width })} />
            <ActionEditor value={v.action} dialogs={dialogs} console={console} onChange={(action) => button(i, { action })} />
          </details>
        ))}
        <button type="button" onClick={() => onChange({ buttons: [...d.buttons, newButton()] }, '')}>ボタンを追加</button>
      </Section>
    </>
  )
}
