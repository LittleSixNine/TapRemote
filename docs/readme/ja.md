<p align="center"><img src="../images/tapremote.png" width="100" alt="TapRemote"></p>

<h1 align="center">TapRemote</h1>

<p align="center"><strong>Android スマートフォンと Wear OS ウォッチで Apple TV を操作</strong></p>

<p align="center" dir="ltr">
  <a href="https://github.com/LittleSixNine/TapRemote/releases/latest/download/TapRemote.apk"><img src="../images/download/ja-phone.png" width="204" alt="スマホ版を入手 · Android APK"></a>
  &nbsp;
  <a href="https://github.com/LittleSixNine/TapRemote/releases/latest/download/TapRemote-Wear.apk"><img src="../images/download/ja-watch.png" width="204" alt="腕時計版を入手 · Wear OS APK"></a>
</p>

[简体中文](zh-Hans.md) · [繁體中文](zh-Hant.md) · [English](../../README.md) · **日本語** · [한국어](ko.md) · [Deutsch](de.md) · [Français](fr.md) · [Español](es.md) · [Italiano](it.md) · [Português](pt.md) · [Русский](ru.md) · [العربية](ar.md) · [ไทย](th.md) · [Tiếng Việt](vi.md) · [Bahasa Indonesia](id.md)

## スマートフォンで再生を操作

<p align="center">
  <a href="../images/ja/playback-details.png"><img src="../images/ja/playback-details.png" width="32%" alt="再生の詳細"></a>
  <a href="../images/ja/ring-seek.gif"><picture><source media="(prefers-reduced-motion: reduce)" srcset="../images/ja/ring-seek.png"><img src="../images/ja/ring-seek.gif" width="32%" alt="リングで早送り・巻き戻し"></picture></a>
  <a href="../images/ja/sleep-timer.png"><img src="../images/ja/sleep-timer.png" width="32%" alt="スリープタイマー"></a>
</p>

<p align="center"><sub>画面の番組は架空のものです。AirPlay でペアリングすると再生の詳細を確認できます。カバー表示や早送り・巻き戻しはプレーヤーによって異なります。</sub></p>

- **再生の詳細**　カバー画像やタイトルをタップすると、再生位置の確認、時間の入力、今回の再生中に使えるブックマークの追加ができます。
- **リングで早送り・巻き戻し**　外周を時計回りになぞり、指を離すと 17:12 から 17:30 に進みます。反時計回りで巻き戻せます。
- **スリープタイマー**　上にスワイプしてタイマーを開きます。画面では 30 分後に Apple TV をスリープさせます。再生の一時停止も選べます。

## リモコンのメイン画面

<p align="center"><img src="../images/ja/controller.png" width="600" alt="左はタッチパッド、右は円形の方向キー"></p>

<p align="center"><sub>左はタッチパッド、右は円形の方向キー</sub></p>

タッチパッドをスワイプして作品を選び、タップで決定します。リングでは方向を選んで中央を押します。右上でモードを切り替えると、次回も同じモードで開きます。

<details>
<summary>AirPlay のペアリング、ジェスチャー、タイマーの権限とカスタマイズ</summary>

スマートフォンでタイムラインを操作できるときは、リングの外周をなぞって再生位置をプレビューできます。時計回りで早送り、反時計回りで巻き戻し、初期設定では 1 周で 60 秒です。指を離すと移動し、中央に滑らせるとキャンセルします。

上にスワイプし、ショートカットを長押しして最大 3 件を並べ替えます。スリープタイマーは Apple TV をスリープまたは一時停止します。同じネットワークに接続し、正確なアラームと通知を許可してください。通知から延長と解除ができます。設定で表示、ボタン配置とサイズ、ダイヤル感度、ボタンと目盛りの振動を変更できます。

タッチパッド下の早戻しと早送りは秒数を変更できます。テレビから再生位置と総時間を取得すると、上部にタイムラインが表示されます。ドラッグして時刻を確認し、指を離すと移動します。実際の位置はプレーヤーの応答に従います。

AirPlay をペアリングした後、番組名や経過時間をタップすると再生の詳細が開きます。機能はプレーヤーにより異なります。ドラッグ中に上にずらすと微調整できます。ダイヤルを回して確定するか、時間を入力することもできます。ブックマークは今回の再生中のみ有効です。項目を識別でき、30 秒以上の移動が確認された場合は 6 秒以内に取り消せます。設定で再生機能を確認し、触覚を試せます。

</details>

## スクリーンショット

<p align="center"><img src="../images/ja/app-order.png" width="30%" alt="アプリの並べ替えと非表示">
<img src="../images/ja/ir-editor.png" width="30%" alt="赤外線ボタンのカスタマイズ">
<img src="../images/watch.png" width="30%" alt="Wear OS リモコン"></p>

<p align="center"><sub>アプリの並べ替えと非表示 · 赤外線ボタンのカスタマイズ · Wear OS リモコン</sub></p>

- **アプリの切り替え** 操作領域の下端から上にスワイプし、アイコンをタップして起動します。[手動または使用頻度順に並べ替え](../AppSorting.md)ができ、非表示の設定は共通です。
- **文字入力** スマートフォンのキーボードで Apple TV に文字を入力したり、作品を検索したりできます。
- **クイック操作** ロック画面や通知から再生を操作し、クイック設定からリモコンを開けます。
- **赤外線で音量調節** Apple TV で音量を変えられない場合は、赤外線送信機付きのスマートフォンでテレビやスピーカーを直接操作できます。[独自の赤外線コードを読み込む](../Infrared.md)こともできます。
- **テレビの切り替え** 上部の名前をタップします。アプリの順序、非表示リスト、赤外線の割り当ては Apple TV ごとに保存されます。
- **ウォッチ** Wear OS 単体で Apple TV とペアリングして操作できます。リューズを回すと音量が変わります。

## ホーム画面ウィジェット

<p align="center"><img src="../images/ja/widgets.gif" width="380" alt="アニメーションプレビュー · 4×2, 4×3, 4×1"></p>

<details>
<summary>よくある質問</summary>

**リモコンに戻ると再接続しますか？** 接続が有効ならそのまま使います。再接続中はボタンが無効になり、1 秒後にテレビ名の横に進行表示、5 秒後にスリープ解除の案内が出ます。失敗時は案内をタップして再試行できます。

**テレビが見つからない、またはルーター変更後につながらない場合は？** Apple TV のスリープを解除し、ゲストネットワーク、端末間の通信制限、VPN を確認して再検索します。ペアリングが無効なら端末名を長押しして登録を解除し、再度ペアリングします。

**作品は選べても音量が変わらない場合は？** Apple TV の「設定 → リモコンとデバイス → 音量コントロール」を確認します。赤外線対応スマートフォンでは「設定 → 音量 → 音量キーにスマホの赤外線を使う」でメーカーを選び、テスト後に割り当てます。音量キー上の赤い点は送信を示します。

**アプリの順序を変えるには？** 「テレビアプリ → アプリの順序」で標準順か使用頻度順を選びます。標準順はドラッグで編集できます。非表示のアプリはどちらにも表示されません。

**言語を切り替えるには？** 初期設定では両端末ともシステム言語に従います。スマートフォンは「設定 → 言語」、ウォッチはテレビ選択画面かリモコンメニューから変更できます。

簡体字中国語、繁体字中国語、英語、日本語、韓国語、ドイツ語、フランス語、スペイン語、イタリア語、ポルトガル語、ロシア語、アラビア語、タイ語、ベトナム語、インドネシア語に対応し、それ以外では英語を使用します。

</details>

## ネットワークとプライバシー

登録は不要です。ローカルネットワークで Apple TV に接続します。ペアリング情報は端末内に暗号化して保存し、アプリの起動回数と赤外線設定も端末内に保存します。

スマートフォンでは「ストアのアイコン」が初期設定で有効です。取得時にアプリ ID とストアの地域を Apple に送信します。「設定 → テレビアプリ」で無効にしても内蔵アイコンは使えます。 [プライバシー](../../PRIVACY.md)

## ローカルビルド

**必要なツール** · Bash, JDK 21, Android SDK Platform 35, Build Tools 35.0.0, Python 3, curl, tar, shasum

`JAVA_HOME`, `ANDROID_HOME` を設定し、プロジェクトのルートで実行します。

```bash
bash prepare.sh
bash build.sh
```

最初のスクリプトは [dependencies.lock](../../dependencies.lock) に従って依存関係を取得、検証します。次にコントローラーとローカルループバックをテストし、既定ではデバッグ署名付き APK を 2 個生成します。両端末のパッケージ名は `com.tapremote.android` です。署名が異なるため公式版には上書きできません。独自署名には `TAPREMOTE_SIGNER` に外部署名プログラムの絶対パスを設定します。引数は整列済み APK と署名後の出力先の順です。

| 端末 | 出力 |
| --- | --- |
| Android スマートフォン (Android 8.0+) | `build/TapRemote.apk` |
| Wear OS (API 28+) | `build/TapRemote-Wear.apk` |

画像を取得せずテストだけ行うには `bash prepare.sh --test` → `bash build.sh test` を順に実行します。キャッシュは既定の `.cache` から `REMOTE_CACHE` で変更できます。SDK の構成に応じて `ANDROID_JAR`, `BUILD_TOOLS` を指定できます。

## プロジェクトとライセンス

TapRemote は Apple とは独立したサードパーティ製クライアントです。コードには [GNU GPL v3](../../LICENSE) (`GPL-3.0-only`) が適用されます。外部コードや素材のライセンスと利用条件は[第三者に関する表記](../../THIRD_PARTY.md)をご覧ください。

[プライバシー](../../PRIVACY.md) · [開発に参加](../../.github/CONTRIBUTING.md) · [セキュリティ問題の報告](../../.github/SECURITY.md)
