import { SimpleGrid, TextInput } from '@mantine/core'
import { CheckField, Hint, NumberField, SegmentField } from '../../components/fields'
import { Section } from '../../components/Section'
import { snapHeight, snapWidth } from '../../model/geometry'
import { newButton, newInput } from '../../model/presets'
import type { Design } from '../../model/types'
import { patchDesign } from '../../store/editor'
import { useWorkspace } from '../../store/workspace'
import { ActionEditor } from './ActionEditor'
import { InputFields } from './InputFields'
import { ItemList } from './ItemList'

const BEDROCK_NOTE = '1 つでも使うと、統合版では絵や動的テキストが出ず、標準の入力欄とボタンだけになります。'

export function DialogInspector({ design: d }: { design: Design }) {
  const bedrock = useWorkspace((s) => s.meta.bedrock)
  return (
    <>
      <Section title="ダイアログ">
        <TextInput label="表示名" value={d.title} onChange={(e) => patchDesign({ title: e.currentTarget.value }, 'title')} />
        <SimpleGrid cols={2} spacing="xs">
          <NumberField label="幅" value={d.width} min={40} max={1024} step={2} snap={snapWidth} onChange={(width) => patchDesign({ width }, 'width')} />
          <NumberField label="高さ" value={d.height} min={26} max={512} step={9} snap={snapHeight} onChange={(height) => patchDesign({ height }, 'height')} />
        </SimpleGrid>
        <Hint>幅は偶数、高さは 9 の倍数 + 8 に揃います。</Hint>
        <SegmentField
          label="画像の解像度"
          value={String(d.scale)}
          options={[['1', '1 倍'], ['2', '2 倍'], ['3', '3 倍'], ['4', '4 倍']]}
          onChange={(v) => patchDesign({ scale: Number(v) }, 'scale')}
        />
        <Hint>プレイヤーの GUI の大きさと同じ倍率で最も鮮明になります。1080p の自動設定は 4 です。</Hint>
        <CheckField label="Esc キーで閉じられる" value={d.closeOnEscape} onChange={(closeOnEscape) => patchDesign({ closeOnEscape }, 'esc')} />
      </Section>

      <Section title="標準の入力欄">
        {bedrock && d.inputs.length > 0 && <Hint warn>{BEDROCK_NOTE}</Hint>}
        <Hint>キャンバスの下に並びます。値は標準ボタンからだけ送信でき、コマンド内で {'{input:キー}'} として使えます。</Hint>
        <ItemList
          items={d.inputs}
          title={(v) => v.label || v.key}
          addLabel="入力欄を追加"
          create={() => newInput(d.inputs.length + 1)}
          onChange={(inputs, key) => patchDesign({ inputs }, key && `input${key}`)}
        >
          {(input, patch) => <InputFields input={input} onChange={patch} />}
        </ItemList>
      </Section>

      <Section title="標準ボタン">
        <Hint>入力欄の下に並びます。入力欄の値を送らないなら、キャンバスに置く「ボタン」で足ります。</Hint>
        {bedrock && <Hint warn={d.buttons.length > 0}>{BEDROCK_NOTE}</Hint>}
        {d.buttons.length > 0 && (
          <NumberField label="列数" value={d.buttonColumns} min={1} max={8} onChange={(buttonColumns) => patchDesign({ buttonColumns }, 'columns')} />
        )}
        <ItemList
          items={d.buttons}
          title={(v) => v.label || 'ボタン'}
          addLabel="ボタンを追加"
          create={newButton}
          onChange={(buttons, key) => patchDesign({ buttons }, key && `button${key}`)}
        >
          {(button, patch) => (
            <>
              <TextInput label="ラベル" value={button.label} onChange={(e) => patch({ label: e.currentTarget.value })} />
              <NumberField label="幅" value={button.width} min={1} max={1024} onChange={(width) => patch({ width })} />
              <ActionEditor value={button.action} onChange={(action) => patch({ action })} />
            </>
          )}
        </ItemList>
      </Section>
    </>
  )
}
