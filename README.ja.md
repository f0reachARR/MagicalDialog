# MagicalDialog

[English](README.md)

Minecraft のダイアログに、画像・自由配置の文字・クリック領域を置くための Paper プラグインと Web デザイナーです。
デザイナーはプラグインに同梱されていて、ブラウザで編集して保存すると、リソースパックの生成と配布まで自動で行われます。

対応環境は Paper 26.2 以降と Java 25 です。クライアント側の Mod は要りません。

## 使い方

1. [Releases](https://github.com/f0reachARR/MagicalDialog/releases) から jar を取得し、サーバーの `plugins/` に入れます。自分でビルドする場合は、Node.js と pnpm を用意して `./gradlew build` を実行します。
2. HTTP 用のポート（既定は TCP 8123）を、プレイヤーと編集者のブラウザから接続できるようにします。開けない場合は「[HTTP のポートを開かずに使う](#http-のポートを開かずに使う)」を見てください。
3. ゲーム内で `/magicaldialog editor` を実行し、表示されたリンクを開きます。
4. 「見本から作成」で編集を始め、保存後に「ゲームで見る」で確認します。

| コマンド | 内容 | 権限 |
| --- | --- | --- |
| `/magicaldialog open <id>` | 自分に表示 | `magicaldialog.open` |
| `/magicaldialog open <id> <players> [key=value ...]` | 他の人に引数付きで表示 | `magicaldialog.admin` |
| `/magicaldialog editor` | デザイナーのリンクを発行 | `magicaldialog.admin` |
| `/magicaldialog list` / `reload` | 一覧 / ファイルから再読み込み | `magicaldialog.admin` |
| `/magicaldialog export` | Java 版のリソースパックをファイルに書き出す | `magicaldialog.admin` |

別名は `/mdialog` です。権限の既定はどちらも OP です。

## デザイナーで置けるもの

| 種類 | 描かれ方 |
| --- | --- |
| パネル、テキスト、ボタン、画像 | ブラウザで画像に焼き込みます。フォント、角丸、半透明などを自由に使えます。 |
| 動的テキスト | 開くたびにサーバーが内容を決め、ゲーム内のフォントで描きます。縦位置は 9px 刻みです。 |
| クリック領域 | 見えないボタンです。パネルや画像にも直接クリック動作を付けられます。 |
| スキンの立体 | スキンの全身を立体で描きます。開いた人、名前で指定した人、選んだ画像のどれかを使え、回すこともできます。どの画像よりも手前に出ます。 |
| ホバー表示 | ある要素にカーソルが乗っている間だけ出る、枠やパネル、文字、画像です。キャンバス内の好きな場所に置けます。コマを縦に並べた画像を使うと、動かせます。 |
| 標準の入力欄・ボタン | バニラの部品です。キャンバスの下に並びます。 |

動的テキスト、ツールチップ、コマンド、URL では次の値が使えます。

- `{player}` `{uuid}` `{world}` `{online}` `{max}` `{level}` `{health}` `{ping}` `{x}` `{y}` `{z}`
- `{arg:名前}`：開くときに渡した引数。コマンド、他のプラグイン、「別のダイアログを開く」動作から渡せます
- `{input:キー}`：標準の入力欄の値（標準ボタンのコマンド内だけ）
- `%...%`：PlaceholderAPI（導入している場合）

動的テキストとツールチップでは、MiniMessage の書式も使えます。`§` の書式コードは使えません。
表示条件には権限と値の比較があり、`{arg:tab}` と組み合わせるとタブ切り替えを作れます。
「別のダイアログを開く」動作で値を渡せるので、店の確認画面は商品ごとに作らず 1 つで済みます。

## 仕組み

[Minecraft Dialogで凝ったUIを作りたい](https://qiita.com/0kq/items/d38e0901346579145c7d) と同じく、ビットマップフォントと負の送り幅を使います。
そのうえで、位置を手で合わせずに済むよう、座標からテキストを計算で組み立てています。

- 本文の `plain_message` 1 個をキャンバスとみなします。画像は 256×256px 以下のグリフに分割し、すべて 1 行目に置きます。縦位置は `ascent = 11 - y`、横位置は 2 の累乗の空白文字の組み合わせで決まります。
- クライアントは行を中央揃えにし、幅を超えると折り返します。そこで各行の送り幅の合計を固定し、行頭の位置が内容によって変わらないようにしています。
- クリック領域は、要素と同じ大きさの透明なグリフです。
- ホバー表示だけは、テキスト用シェーダーを使います。絵柄をツールチップの文字として送り、行き先を文字色に詰めて、シェーダーでキャンバス上の位置へ動かします。
- スキンの立体は、プレイヤーの顔を出す標準の文字（`player` の object）を使います。この文字はスキン画像の全体を読み込むので、フラグメントシェーダー（`figure.glsl`）で全身を描けます。位置と大きさはパックに入れる表（`figure_table.glsl`）に置き、影の色で何番目かを指します。デザイナーの表示も同じシェーダーを使います。統合版向けの `FigureRenderer.java` は同じ計算をサーバーで行うので、片方を変えたら両方を直します。人によって変わるスキンはパックに入れられないので、サーバーが描いた絵を、フォームのボタンの画像として URL で渡します。
- 動く画像は、コマを 1 枚に敷き詰めて送り、シェーダーが時刻に合うコマだけを描きます。位置とコマ数は画像の最下行に埋めます。統合版では JSON UI の `flip_book` を使います。

シェーダーは版ごとに用意し、パックの `overlays` で出し分けます。ホバー表示もスキンの立体も使うダイアログがなければ、パックに入りません。

計算の根拠は 26.2 のクライアントの実装です。`ClientSimulator`（テスト）がその手順を再現し、画素とクリック判定を検証しています。

## 統合版（試作）

同じサーバーに [Geyser](https://geysermc.org/) があると、統合版の人にも同じ絵柄の画面を出します。Floodgate との併用もできます。
ダイアログごとに標準フォームの見た目を差し替えるリソースパック（JSON UI）を作り、Geyser を通じて接続時に送ります。

- マウスでは指している間、タッチでは押している間、離れた場所に説明が出ます。離すと決定します。誤操作を防ぎたいときは、動作を「別のダイアログを開く」にして確認画面を挟みます。
- 動的テキストは統合版のフォントで描かれ、色は 16 色のうち近いものになります。
- 保存したデザインは、入り直した後に反映されます。それまでは標準のボタン一覧が出ます。
- ツールチップだけを付けた要素の説明は出ません。説明を見せたいときはホバー表示を使います。
- 画面は縮小されません。キャンバスが大きいと、小さい画面でははみ出します。
- 入力欄か標準ボタンを使うダイアログでは、絵の部分を省き、入力欄とボタンだけを出します。
- URL を開く動作とコピーは、チャットに内容を出す形になります。
- Geyser がプロキシ側にある構成には対応していません。

無効にするには、`config.yml` の `bedrock` を `false` にします。

## 制約

- ホバー表示に対応するクライアントは 26.2、26.3、26.4、26.4.1 です。それ以外の版には、その要素のツールチップを代わりに出します。
- 動かせる画像は、ホバー表示にしたものだけです。繰り返し再生され、途中のコマから始まることがあります。統合版では、コマが多いほど絵が少し粗くなります。
- 立体で出せるのはプレイヤーのスキンだけで、他のモデルは出せません。ホバー表示に対応しない版と、`hover-effects` が `false` のサーバーでは表示されません。統合版ではコマ送りになります。プレイヤーのスキンは、開いたときに内蔵の Web サーバーから受け取るので、統合版の端末からもそのポートに届く必要があります。標準のスキンのままの人は表示されません。用意に 3 秒以上かかったスキンは、なしで開き、次に開いたときに出します。サーバーが情報を持っていないオフラインの人のスキンは、腕が太い形で描かれます。
- ホバー表示に動的テキストは使えません。また、縦スクロールが起きる画面では位置がずれます。
- 「高度なツールチップ」（F3+H）を有効にしていると、ホバー中にアイテム ID がカーソルの横に出ます。
- テキスト用シェーダーを書き換える他のリソースパックとは競合します。その場合は `config.yml` の `hover-effects` を `false` にしてください。
- 画像の上に動的テキストは置けますが、動的テキストの上に画像は置けません。
- キャンバス上のクリックでは、標準の入力欄の値を送れません。クライアントの仕様によるもので、送信には標準ボタンを使います。
- キャンバスをクリックすると、クライアントが外周に白い枠を描きます。背景が四隅まで不透明なら隠れます。角丸の背景では、何もない場所をクリックした後に四隅だけ見えます。
- 画面上部の警告アイコンはバニラの仕様で、消せません。
- 画面が小さいと縦スクロールになります。デザイナーの「画面」で確認できます。

## HTTP のポートを開かずに使う

プレイヤーが内蔵の HTTP サーバーに接続できない場合は、Java 版のリソースパックを別の方法で配ります。
プラグインは、パックを `plugins/MagicalDialog/export/MagicalDialog.zip` に書き出し、SHA-1 をログに出します。`config.yml` で次のどちらかを選びます。

| ファイルの使い方 | 設定 |
| --- | --- |
| Web サーバーなどに置く。その URL をプラグインがプレイヤーに送ります | `pack.url: "https://example.com/{hash}.zip"` |
| サーバー全体のリソースパックに統合する。または `server.properties` で指定する | `pack.send: false` |

- この設定では、パックの内容が変わるたびにファイルも書き直されます。プラグインの更新で変わることもあります。そのたびに、置き直すか統合し直してください。それまでの間、`pack.url` ではダイアログが開かず、`pack.send: false` では表示が崩れます。
- `{hash}` は SHA-1 に置き換わります。省けますが、版ごとに名前が変わるので、古いキャッシュが使われるのを防げます。
- 統合するときは、`pack.mcmeta` の `overlays` も合わせてください。ホバー表示とスキンの立体が入っています。
- `web.enabled: false` にすると、ポートを一切開きません。デザイナーも使えなくなります。自分だけが使うなら、有効のまま `web.bind: 127.0.0.1` と `web.public-url: http://127.0.0.1:8123` を設定し、8123 番への SSH トンネルで接続できます。
- 統合版のパックは Geyser が送るので、影響はありません。HTTP サーバーが要るのは、プレイヤーのスキンの立体だけです。

## AI で作る

AI にダイアログを作らせるための SKILL を同梱しています。
絵は AI がテーマに合わせて描き、確認用の画像を見ながら仕上げます。
Python と [Pillow](https://pypi.org/project/pillow/) が必要ですが、サーバーを起動しておく必要はありません。

[GitHub CLI](https://cli.github.com/manual/gh_skill_install) で導入してから（Claude Code、Codex、Cursor、Gemini CLI などに対応）、作りたい画面を伝えます。

```sh
gh skill install f0reachARR/MagicalDialog magicaldialog-ui
```

Claude Code のプラグインとしても導入できます。

```text
/plugin marketplace add f0reachARR/MagicalDialog
/plugin install magicaldialog-ui@magicaldialog
```

ファイルは [`skills/magicaldialog-ui`](skills/magicaldialog-ui/SKILL.md) にあります。

できあがったフォルダーを `plugins/MagicalDialog/dialogs` に置き、`/magicaldialog reload` を実行すると使えます。デザイナーで続きを編集することもできます。
実行するコマンドも AI が決めているので、置く前に確かめてください。

## 安全性

- プラグインは、デザイナーとリソースパックの配布のために HTTP サーバーを動かします。統計の収集や、外部のサーバーへの通信はしません。
- デザイナーのリンクを持つ人は、ダイアログを自由に変更できます。リンクは既定で 12 時間、またはサーバーの再起動で失効します。
- 通信は HTTP です。インターネット越しに編集する場合は、リバースプロキシで HTTPS にし、`web.public-url` を設定してください。
- 「コンソールで実行」は既定で無効です。有効にすると、リンクを持つ人は任意のコンソールコマンドを仕込めます。
- クライアントが送るのは押した要素の ID だけです。実行するコマンドは必ずサーバー側の定義から決まります。ただし `{input:...}` の中身はプレイヤーが自由に決められるため、コマンドに使う場合は注意してください。

## 他のプラグインとの連携

他のプラグインから、画面の追加、開くたびの値の差し込み、押されたときの処理ができます。
[`examples/shop`](examples/shop) に、そのまま写して使える小さなショップがあります。

```java
MagicalDialog dialogs = MagicalDialog.get();

// 起動時：見た目と画像。リソースパックに入る
dialogs.register(this, DialogDesign.fromResources(this, "dialogs/shop"));
dialogs.registerImages(this, "icons", Map.of("sword", swordPng, "apple", applePng));

// 値段、名前、在庫は、画面を描くたびに読む。パックは変わらない
dialogs.bind(this, "shop", DialogBehavior.builder()
    .args(view -> Map.of("balance", String.valueOf(balance(view.player()))))
    .list("item", ItemList.of(
        view -> shop.itemsFor(view.player()),
        item -> Map.of("id", item.id(), "name", item.name(), "price", String.valueOf(item.price()))
    ).on("buy", (click, item) -> shop.buy(click.player(), item)))
    .build());

dialogs.open(player, "shop").thenAccept(result -> { /* SHOWN、PACK_DECLINED など */ });
```

- **見た目**：デザイナーで商品を 1 つ分だけ描き、ダイアログの設定で一覧を追加して、各要素の「一覧の枠ごとに繰り返す」で選びます。できたら `plugins/MagicalDialog/dialogs` のフォルダーを jar に入れます。`DialogDesign.builder` でコードから作ることもできます。サーバーの管理者が同じ ID で保存すると、見た目だけがそちらに変わります。
- **画像**：「差し替える画像」には、登録した画像のうち `{item:id}` などで選んだものが出ます。登録は起動時に済ませてください。後から変えると、Java 版ではパックの再ダウンロード、統合版では入り直しが必要です。後から登録した画面は、`register` の戻り値が完了してから開いてください。
- **一覧**：枠に入りきらない分は次のページになります。動作「一覧の次のページ」「一覧の前のページ」でめくり、`{page:item}`、`{pages:item}`、`{count:item}` でページ、ページ数、件数を出せます。
- **クリック**：要素の動作を「プラグインにイベントを送る」にし、その名前を `on` で受け取ります。処理の後は、新しい値で描き直されます。後から終わる処理では、`on` の中で `click.defer()` を呼んで描き直しを止め、終わったときに `click.refresh()` を呼びます。画面が古いこともあるので、残高などは処理の中で確かめ直してください。
- **スレッド**：渡した処理はプレイヤーのスレッドで動くので、すぐ終わるようにしてください。API の呼び出しは、どのスレッドからでもできます。
- `DialogActionEvent` は、プラグインが処理するものも含めて、押されるたびに発火します。

API は、まだ公開の Maven リポジトリにはありません。このリポジトリで `./gradlew :api:publishToMavenLocal` を実行してから、次のように指定します。

```kotlin
repositories { mavenLocal() }
dependencies { compileOnly("me.f0reach.magicaldialog:magicaldialog-api:0.2.0") } // 版は gradle.properties と同じ
```

```yaml
# paper-plugin.yml。plugin.yml では、代わりに depend: [MagicalDialog] と書く
dependencies:
  server:
    MagicalDialog:
      load: BEFORE
      required: true
      join-classpath: true
```

## 開発

```sh
./gradlew :plugin:runServer      # プラグイン入りのテストサーバー
./gradlew test                   # サーバー側のテスト
cd designer
pnpm dev                         # デザイナー。API は 127.0.0.1:8123 へ中継される
pnpm test                        # デザイナー側のテスト
pnpm e2e                         # ブラウザーでの操作から保存までのテスト。Chrome と Pillow が必要
python3 ../tools/test_skill.py   # AI 用のスクリプトのテスト。Pillow が必要
cd ../e2e
pnpm install && pnpm test        # 本物の Paper と Geyser を使うテスト。Pillow と、C++ のコンパイラーと CMake が必要
```

`pnpm e2e` は、Minecraft を起動せずに本物の API とデザイナーだけを動かします。
`e2e/` のテストは、Paper と Geyser を取得して `plugin/build/e2e-server` で起動し、統合版の通信をするクライアントで参加します。実行すると [Minecraft の EULA](https://www.minecraft.net/eula) に同意したことになります。普段の `runServer` とは別のフォルダーとポートを使うので、同時に動かせます。
画面の開閉、値の受け渡し、コマンドの実行までを確かめますが、画面は描きません。見た目と Java 版の操作は自動テストの対象外なので、描画やパックを変えたときは実機で確かめます。

`pnpm dev` の画面を使うときは、`/magicaldialog editor` のリンクの `#token=...` を開発用 URL の末尾に付けます。

### 構成

```
api/       他のプラグインが使う型。公開した後は互換性を壊さない
core/      Bukkit に依存しない処理
  design/    デザインの型、検証、保存
  pack/      リソースパックの生成、版ごとのシェーダー
  canvas/    キャンバスのテキストの組み立て
  message/   利用者に見せる文。訳は resources/messages
  text/      文字幅、折り返し、テンプレート
  bedrock/   統合版用のパックとフォームの内容
plugin/    Paper との接続
  dialog/    表示、クリックの検証
  action/    アクションの実行
  pack/      パックの送信、ファイルへの書き出し
  bedrock/   Geyser との接続
  web/       HTTP サーバー、API
  integration/ 他のプラグインが登録したものの管理、読み込みの時期
  command/ config/ placeholder/
examples/  API の見本。e2e/ でも使う
skills/    AI にダイアログを作らせる SKILL。配布の定義は .claude-plugin
e2e/       本物のサーバーを使うテスト
designer/  Web デザイナー（React、Mantine、zustand）
  src/i18n/       画面の文言（英語と日本語）
  src/model/      型と座標計算。画面に依存しない
  src/render/     Canvas への描画、画像への焼き込み
  src/store/      編集中の状態、サーバーとのやり取り
  src/features/   画面の部品（toolbar、sidebar、stage、inspector）
  src/components/ 共通の入力部品
```

デザインの項目を増やすときは、`core` の `Design` と `DesignValidator`、`designer` の `model/types.ts`、`skills` の `dialog.py` と `reference.md` を揃えて変更します。

文言を足すときは、サーバー側は `Text` と `resources/messages` の全ファイル、デザイナーは `src/i18n` の全ファイルに書きます。足りないとテストか型検査で失敗します。

### リリースする

[release-please](https://github.com/googleapis/release-please) を使います。版の番号とタグは手で変えません。

1. コミットの件名を [Conventional Commits](https://www.conventionalcommits.org/ja/) の形で書いて `main` に入れると、次の版のリリース PR が自動で作られ、以後の変更で更新されます。`feat:` と `fix:` が `CHANGELOG.md` に載ります。
2. PR をマージすると、GitHub Actions がテストの後、jar を付けたリリースを公開します。テストに失敗した場合は下書きのまま残ります。原因が一時的なものなら、失敗したジョブを再実行します。

版は、`fix:` で 0.0.1、`feat:` で 0.1.0 上がります。1.0.0 より前は、互換性のない変更（`feat!:` など）でも 0.1.0 上がるだけです。

`gh skill install` は、最新のリリースにある SKILL を入れます。
`gh skill publish` は、jar のないリリースを先に作ってしまうので使いません。検査だけなら `gh skill publish --dry-run` でできます。

### 新しいクライアントに対応する

1. バニラの `assets/minecraft/shaders/core/text.vsh` を、`core/src/main/resources/shaders/text-<版>.vsh` に置きます。
2. 既存の版と同じように、`globals.glsl`、`hover.glsl`、`animation.glsl`、`figure.glsl`、`figure_table.glsl`、`figure_place.glsl` の読み込みと、`Sampler0` の宣言と、`main` 末尾の処理を足します。`text.fsh` にも、`globals.glsl` と `figure.glsl` の読み込み、`magicaldialogFigure` の宣言、立体を描く処理を足します。
3. `ClientVersion` に、パック形式とプロトコル番号を 1 行加えます。
4. 実際のクライアントで、ホバー表示の位置と、チャットや看板の文字が崩れないことを確かめます。

動的テキストの文字幅表は、バニラのフォントが変わったときに `tools/gen_widths.py` で作り直します。

## AI の利用

コード、README、見本のアイコンの大部分は、生成 AI（Claude）が書いたものです。要件と設計の判断、ゲーム内での確認は人が行いました。

## ライセンス

[MIT](LICENSE) です。同梱しているフォントなどのライセンスは [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) にあります。
