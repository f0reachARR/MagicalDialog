# MagicalDialog

Minecraft のダイアログに、画像・自由配置の文字・クリック領域を置くための Paper プラグインと Web デザイナーです。
デザイナーはプラグインに同梱されていて、ブラウザで編集して保存すると、リソースパックの生成と配布まで自動で行われます。

対応環境は Paper 26.2 以降と Java 25 です。クライアント側の Mod は要りません。

## 使い方

1. `./gradlew build` で `plugin/build/libs/MagicalDialog-<version>.jar` を作り、サーバーの `plugins/` に入れます。ビルドには Node.js と pnpm も必要です。
2. HTTP 用のポート（既定は TCP 8123）を、プレイヤーと編集者のブラウザから接続できるようにします。
3. ゲーム内で `/magicaldialog editor` を実行し、表示されたリンクを開きます。
4. 「見本から作成」で編集を始め、保存後に「ゲームで見る」で確認します。

| コマンド | 内容 | 権限 |
| --- | --- | --- |
| `/magicaldialog open <id>` | 自分に表示 | `magicaldialog.open` |
| `/magicaldialog open <id> <players> [key=value ...]` | 他の人に引数付きで表示 | `magicaldialog.admin` |
| `/magicaldialog editor` | デザイナーのリンクを発行 | `magicaldialog.admin` |
| `/magicaldialog list` / `reload` | 一覧 / ファイルから再読み込み | `magicaldialog.admin` |

別名は `/mdialog` です。権限の既定はどちらも OP です。

## デザイナーで置けるもの

| 種類 | 描かれ方 |
| --- | --- |
| パネル、テキスト、ボタン、画像 | ブラウザで画像に焼き込みます。フォント、角丸、半透明などを自由に使えます。 |
| 動的テキスト | 開くたびにサーバーが内容を決め、ゲーム内のフォントで描きます。縦位置は 9px 刻みです。 |
| クリック領域 | 見えないボタンです。パネルや画像にも直接クリック動作を付けられます。 |
| ホバー表示 | ある要素にカーソルが乗っている間だけ出る、枠やパネル、文字、画像です。キャンバス内の好きな場所に置けます。 |
| 標準の入力欄・ボタン | バニラの部品です。キャンバスの下に並びます。 |

動的テキスト、ツールチップ、コマンド、URL では次の値が使えます。

- `{player}` `{uuid}` `{world}` `{online}` `{max}` `{level}` `{health}` `{ping}` `{x}` `{y}` `{z}`
- `{arg:名前}`：開くときに渡した引数
- `{input:キー}`：標準の入力欄の値（標準ボタンのコマンド内だけ）
- `%...%`：PlaceholderAPI（導入している場合）

動的テキストとツールチップでは、MiniMessage の書式も使えます。
表示条件には権限と値の比較があり、`{arg:tab}` と組み合わせるとタブ切り替えを作れます。

## 仕組み

[Minecraft Dialogで凝ったUIを作りたい](https://qiita.com/0kq/items/d38e0901346579145c7d) と同じく、ビットマップフォントと負の送り幅を使います。
そのうえで、位置を手で合わせずに済むよう、座標からテキストを計算で組み立てています。

- 本文の `plain_message` 1 個をキャンバスとみなします。画像は 256×256px 以下のグリフに分割し、すべて 1 行目に置きます。縦位置は `ascent = 11 - y`、横位置は 2 の累乗の空白文字の組み合わせで決まります。
- クライアントは行を中央揃えにし、幅を超えると折り返します。そこで各行の送り幅の合計を固定し、行頭の位置が内容によって変わらないようにしています。
- クリック領域は、要素と同じ大きさの透明なグリフです。
- ホバー表示だけは、テキスト用シェーダーを使います。絵柄をツールチップの文字として送り、行き先を文字色に詰めて、シェーダーでキャンバス上の位置へ動かします。

シェーダーは版ごとに用意し、パックの `overlays` で出し分けます。ホバー表示を使うダイアログがなければ、パックに入りません。

計算の根拠は 26.2 のクライアントの実装です。`ClientSimulator`（テスト）がその手順を再現し、画素とクリック判定を検証しています。

## 制約

- ホバー表示に対応するクライアントは 26.2、26.3、26.4、26.4.1 です。それ以外の版には、その要素のツールチップを代わりに出します。
- ホバー表示に動的テキストは使えません。また、縦スクロールが起きる画面では位置がずれます。
- 「高度なツールチップ」（F3+H）を有効にしていると、ホバー中にアイテム ID がカーソルの横に出ます。
- テキスト用シェーダーを書き換える他のリソースパックとは競合します。その場合は `config.yml` の `hover-effects` を `false` にしてください。
- 画像の上に動的テキストは置けますが、動的テキストの上に画像は置けません。
- キャンバス上のクリックでは、標準の入力欄の値を送れません。クライアントの仕様によるもので、送信には標準ボタンを使います。
- キャンバスをクリックすると、クライアントが外周に白い枠を描きます。背景が四隅まで不透明なら隠れます。角丸の背景では、何もない場所をクリックした後に四隅だけ見えます。
- 画面上部の警告アイコンはバニラの仕様で、消せません。
- 画面が小さいと縦スクロールになります。デザイナーの「画面」で確認できます。

## 安全性

- デザイナーのリンクを持つ人は、ダイアログを自由に変更できます。リンクは既定で 12 時間、またはサーバーの再起動で失効します。
- 通信は HTTP です。インターネット越しに編集する場合は、リバースプロキシで HTTPS にし、`web.public-url` を設定してください。
- 「コンソールで実行」は既定で無効です。有効にすると、リンクを持つ人は任意のコンソールコマンドを仕込めます。
- クライアントが送るのは押した要素の ID だけです。実行するコマンドは必ずサーバー側の定義から決まります。ただし `{input:...}` の中身はプレイヤーが自由に決められるため、コマンドに使う場合は注意してください。

## 他のプラグインとの連携

```java
MagicalDialogPlugin dialogs = JavaPlugin.getPlugin(MagicalDialogPlugin.class);
dialogs.openDialog(player, "shop", Map.of("tab", "weapons"));

@EventHandler
void onAction(DialogActionEvent event) { // 動作「プラグインにイベントを送る」
    if (event.getAction().equals("buy_sword")) { /* ... */ }
}
```

## 開発

```sh
./gradlew :plugin:runServer      # プラグイン入りのテストサーバー
./gradlew test                   # サーバー側のテスト
cd designer
pnpm dev                         # デザイナー。API は 127.0.0.1:8123 へ中継される
pnpm test                        # デザイナー側のテスト
```

`pnpm dev` の画面を使うときは、`/magicaldialog editor` のリンクの `#token=...` を開発用 URL の末尾に付けます。

### 構成

```
core/      Bukkit に依存しない処理
  design/    デザインの型、検証、保存
  pack/      リソースパックの生成、版ごとのシェーダー
  canvas/    キャンバスのテキストの組み立て
  text/      文字幅、折り返し、テンプレート
plugin/    Paper との接続
  dialog/    表示、クリックの検証
  action/    アクションの実行
  pack/      パックの送信
  web/       HTTP サーバー、API
  command/ config/ placeholder/ api/
designer/  Web デザイナー（React、Mantine、zustand）
  src/model/      型と座標計算。画面に依存しない
  src/render/     Canvas への描画、画像への焼き込み
  src/store/      編集中の状態、サーバーとのやり取り
  src/features/   画面の部品（toolbar、sidebar、stage、inspector）
  src/components/ 共通の入力部品
```

デザインの項目を増やすときは、`core` の `Design` と `DesignValidator`、`designer` の `model/types.ts` を揃えて変更します。

### 新しいクライアントに対応する

1. バニラの `assets/minecraft/shaders/core/text.vsh` を、`core/src/main/resources/shaders/text-<版>.vsh` に置きます。
2. 既存の版と同じように、`hover.glsl` の読み込みと `main` 末尾の処理を足します。
3. `ClientVersion` に、パック形式とプロトコル番号を 1 行加えます。
4. 実際のクライアントで、ホバー表示の位置と、チャットや看板の文字が崩れないことを確かめます。

動的テキストの文字幅表は、バニラのフォントが変わったときに `tools/gen_widths.py` で作り直します。

同梱フォント（DotGothic16、RocknRoll One、Noto Sans JP）のライセンスは SIL Open Font License 1.1 です。
