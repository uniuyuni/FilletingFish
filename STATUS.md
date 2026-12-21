# 作業状況

- 0.9.0 を実機 NX721J に `100.116.210.0:42141` から `adb install -r` で上書きし Success、端末で versionCode 40 / versionName 0.9.0 を確認。アプリ起動後、HistoryCleanup の６時間周期・永続ジョブ登録と正常終了を確認し、直近ログに History/Store の警告・エラーなし。実機の設定表示や期限経過後の削除動作は未確認。ネットワーク ADB のポートは変更される。次は利用者が設定画面で保存期間３日を確認し、通常使用時の動作を観察する。
- Filleting Fish 0.9.0（code 40）。承認済み[設計](docs/history-retention-design.md)に従い、履歴の自動削除を初期値３日で有効化。設定はオフ・１日・３日・７日・30日。旧履歴は移行開始から最低３日保持し、変更した期間は新たに履歴入りする項目に適用。オフ中の新規履歴は無期限。未処理・保存・あとで、判断不能な履歴、通知リスナー切断中や標準通知が有効なもの、Undo 対象は保護。経過時間を使用し、再起動をまたぐ未観測時間は加算しないため、削除は遅れることがある。期限後はバックグラウンドで確認し、削除済み ID の印を残して再出現を防止。連続 Undo と、対象が別操作で変更された場合の取り違えも修正。
- 変更: HistoryCleanup.java、Store.java、InboxListener.java、Decision.java、MainActivity.java、SummaryNotification.java、AndroidManifest.xml、StoreInstrumentation.java、app/build.gradle、設計書、STATUS。EGM/Ponytail の専用コマンドは利用不可、設計照合と独立レビューを実施し、時計取得競合・Undo 分岐・無効 Undo の巻き戻しを修正。履歴の走査はバックグラウンドだが、SharedPreferences の一括保存中は Store ロックを保持するため、大量履歴で操作が一時的に遅れる可能性は未測定。
- Wrapper test-full 相当（test、lint、両 APK ビルド）成功、13秒、87タスク中51 up-to-date、キャッシュ復元なし、単体 NO-SOURCE。分離エミュレーターで合成データによる保持テスト９件成功（0.7秒）、連続・分岐・無効 Undo の UI テスト１件成功（1.8秒）。版更新後ビルド成功（６秒）。APK `app/build/apk-share/FilletingFish-0.9.0.apk` SHA-256 `5f3bcea2e869c81a32781c7622feb07dd93d603241cd8fdf4d82aa5d4cb37d80`、0.8.3 と署名一致、アプリ ID 不変。既存履歴はテストに使っていない。

- 0.8.3 以前の履歴は件数・日数による自動削除が停止していた。アプリのデータ消去・アンインストールでは失われる。容量と性能の実用上の限界は未測定。

- フリック退場・後続カードの上昇が使用中から遅くなったと報告。左右4.0×、未処理0件・履歴は非常に多く、再起動でも改善しない。退場開始前に同期保存・まとめ通知の集計、退場後に履歴を含む全件の繰り返し解析・並べ替えを伴う一覧再構築があり、件数増加の影響が有力な仮説。実機で原因・処理時間は未測定。退場の設定時間は変更していない。
- Filleting Fish 0.8.3（code 39）。一覧構築で各レコードの解析を一度にし、表示対象だけを安定ソート。まとめ通知が非表示のときは不要な全件集計を省く。表示中の通知が処理途中で消された場合の再投稿を抑えるため直前にも表示状態を確認する（確認と投稿の間は原子的ではない）。履歴・既存データの削除なし。変更: MainActivity.java、SummaryNotification.java、StoreInstrumentation.java、app/build.gradle、STATUS。独立レビューで通知の再表示競合を修正。
- Wrapper test-full 相当＋ビルド成功（15秒、69タスク中51 up-to-date、キャッシュ復元なし、単体 NO-SOURCE、test-fast 個別未実施）。既存の保存テストを再実行せず、分離エミュレーターの renderOnly テスト成功（24.5秒、履歴400件・未処理件数・並び順・選択・不正レコード・通知非表示のとき集計省略を検証）。APK `app/build/apk-share/FilletingFish-0.8.3.apk` SHA-256 `828909ca28021b965af925d1b1a69e604cba2cf1b57165859eca8cd4d48393da`、既存署名と一致。端末は `100.116.210.0:33225` で接続され、ADB 上書きは `Success`。直後に端末が offline となり、インストール後の版情報・アニメーション倍率・履歴件数は取得できなかった。ネットワーク ADB のポートは変わる。次は利用者に 0.8.3 の操作感を確認してもらい、接続回復後に実機の版・アニメーション倍率と退場前後の処理時間を測る。通知本文は収集していない。

- Filleting Fish 0.8.2（code 38）。承認済み[設計](docs/notification-ui-design.md)に従い、通知一覧の空白から上方向へ64dpを超えてフリックし指を離すと画面を閉じる。カード・ボタン・設定画面は対象外、さらに下へスクロールできる場合はスクロールを優先。途中の再描画、画面切替、キャンセル、複数指操作では閉じない。変更: MainActivity.java、StoreInstrumentation.java、app/build.gradle、設計書、STATUS。独立レビューで再描画とスクロール中の誤作動を修正。EGM/Ponytail コマンドは利用不可、設計と実装の手動照合・レビューを実施。
- Wrapper test-full 相当＋検証 APK ビルド成功（53秒、69タスク中51 up-to-date、キャッシュ復元なし、単体 NO-SOURCE）。分離エミュレーターのスワイプ専用テスト成功（19.5秒、既存の変更なし7件は再実行せず）。空白からの成立、短距離・横・下・キャンセル、カード上、スクロール可能な空白、設定画面を確認。初回は通知権限ダイアログのため中断し、エミュレーターのみ許可・テスト用30件を隔離して再実行。版更新後の APK ビルド成功（14秒）、`app/build/apk-share/FilletingFish-0.8.2.apk` SHA-256 `bfd832cd40774eb46100e6dad8320fc8d44ef6f92d23af613e7ab40eb949ee0b`、既存署名一致。ADB で上書きし実機の versionCode 38 / 0.8.2 を確認。実機での操作感・ダイアログ表示中の操作は未検証。次は端末で空白上フリックと誤操作の有無を確認する。

- Filleting Fish 0.8.1（code 37）。承認済み[設計](docs/inbox-bulk-summary-design.md)を実装。元通知の開き先送信が受理された未処理項目を履歴へ移し、途中に別操作で状態が変わった場合は上書きしない。カード上部で取得済みの件名・本文を開閉、アプリ単位のチェック選択による通知モード一括変更はチャンネル別設定を保持。まとめ通知の展開時にアプリ別件数を２列で表示し、残りの種類数を示す。通知欄のサイズや文字拡大によって表示が制限される。旧データに保存されなかった本文は復元できない。
- 保存失敗時の値復元と開き先保持を追加し、状態・例外処理の独立レビュー指摘を反映。Wrapper test-full 相当＋ビルドと検証 APK 作成が成功（最終27秒、69タスク中51 up-to-date、キャッシュ復元なし、単体 NO-SOURCE、test-fast 個別未実施）。分離エミュレーターで状態変更・ABA・チャンネル例外・保存失敗／復元など7テスト成功（実行7.2秒、キャッシュなし）。エミュレーターは読み取り専用・ソフトウェア描画で利用後停止。版番号変更後の 0.8.1 ビルド成功（19秒）。APK `app/build/apk-share/FilletingFish-0.8.1.apk` SHA-256 `c6843229871a9262b9530c1811e0ed6196317ed31c02069a31bae8a7761b0542`、既存署名と一致。ADB で実機へ上書きし code 37 / 0.8.1 を確認。新 UI の実機操作、TalkBack、画面幅・文字サイズごとの通知表示は未検証。次は実機でカード開閉、元アプリ起動と履歴移動、一括設定、まとめ通知の表示を確認する。EGM/Ponytail コマンドは利用不可、設計との差分を手動照合し独立レビューを実施。

- Filleting Fish 0.7.3（code 35）。承認済みの[設計](docs/notification-ui-design.md)どおり、左右フリックの成立距離を `max(40dp, カード幅の25%)` から `max(40dp, カード幅の15%)` に短縮。方向判定・タップ・長押し・退場速度は変更なし。変更: MainActivity.java、app/build.gradle、設計書、STATUS。独立レビューで修正必須指摘なし。EGM/Ponytail の専用コマンドは使えず、承認設計との手動照合を実施。
- Wrapper test-full 相当成功（11秒、28タスク中17 up-to-date、キャッシュ復元なし、単体 NO-SOURCE、test-fast 個別未実施）。版更新後ビルド成功（7秒）。APK `app/build/apk-share/FilletingFish-0.7.3.apk` SHA-256 `8b1bf958c430c30ac42e76408a2a78d8283cd09674202376bffc20df65bc6d9b`、既存署名一致。ADB 一時未承認後にユーザーが許可し、端末へ上書き成功、versionCode 35 / 0.7.3 を確認。次は実機で左右の操作感とタップ・縦スクロール時の誤認を確認。

- 実機 ADB メモ: NX721J は `100.116.210.0:5555` で接続できた。`adb -s 100.116.210.0:5555 install -r <APKのパス>` で上書き成功。接続先は変わる場合がある。ユーザーは以後の利用のため記録を希望。
- Filleting Fish 0.7.2（code 34）。ホームから再度開いた時に、半透明の MainActivity が二重に作られ、前面のぼかしの背後に前回の同じ画面が表示される現象を実機の Activity / Window 情報で再現。履歴画像を取得しているわけではなく Android のウィンドウ背後ぼかし。Manifest に `singleTop` を設定し最上位の既存画面を再利用するよう修正。0.7.2 を ADB で上書き後、同じ操作では Activity が1つでホームが背後にあることを確認。別タスクや最上位でない状態の重複までは保証しない。見た目はユーザー確認待ち。
- 変更: Manifest、app/build.gradle、STATUS。独立レビューで修正必須指摘なし。Wrapper test-full 相当成功（11秒、28タスク中16 up-to-date、キャッシュ復元なし、単体 NO-SOURCE、test-fast 個別未実施）、版更新後ビルド成功（6秒）。`app/build/apk-share/FilletingFish-0.7.2.apk` SHA-256 `136bf43451d4ee5628f462f2872103e94e845c22094c6f3ff10066f0c5bb24cb`、旧版と署名一致。端末上の versionCode 34 / 0.7.2 を確認。次はホーム・通知・タイルからの起動と背景の見え方をユーザーが実機確認する。

- 隠しファイルを含む整理で、共通 SDK と Wrapper に移行済みで未参照の旧準備フォルダー `.build-setup`（272 MB）をゴミ箱へ移動。署名鍵、ローカル設定、Gradle の稼働用キャッシュと過去の APK は保持。アプリ・ビルド設定は変更なし、テスト未実施。
- Filleting Fish 0.7.1（code 33）。承認された「鯖の水揚げ」の[アプリアイコン](docs/app-icon-design.md)を Manifest と各密度の mipmap に適用。元イラストは `docs/assets/mackerel-landing-icon-proposal.png`。通知・クイック設定のアイコンは変更なし。小サイズのプレビューと独立レビューで重大な問題なし。EGM・Ponytail コマンドは利用不可、設計との手動照合とレビューを実施。ランチャーの形状・見え方は実機未検証。
- Wrapper test-full 相当成功（15秒、28タスク中8 up-to-date、キャッシュ復元なし、単体 NO-SOURCE、test-fast 個別未実施）、その後版更新して APK ビルド成功（8秒）。`app/build/apk-share/FilletingFish-0.7.1.apk` の ID・版と、0.7.0 と同じ署名を確認。SHA-256 `2d7e836396f63815eb9604a1824f7011c64d7ade9c0cb655908553465ee80a99`。変更: Manifest、mipmap、app/build.gradle、設計書・原画、STATUS。次は実機でアイコンと集約通知を確認。

- 0.7.0 までのアプリ・設計・Wrapper 環境の変更を Git にまとめる。署名鍵と `local.properties` は Git 管理外。検証は直前の Wrapper test-full 相当と APK 署名一致を利用。実機での集約通知確認が次の作業。

- 共通の Homebrew JDK 17、`~/Library/Android/sdk`（Platform 35、Build Tools 35.0.0）、`~/.gradle` と Gradle Wrapper 8.9 を使用。プロジェクト固有の `.pixi`（453 MB）、`pixi.toml`、`pixi.lock` をゴミ箱へ移動し、共通の pixi は変更していない。以前の `.gradle-user` と `.pixi-cache` もゴミ箱へ移動済み。`.build-setup` とプロジェクトの `.gradle` は保持。README を更新。
- 既存 debug 署名鍵を `.signing/debug.keystore` に複製し、Git 管理外の `local.properties` で参照。ディレクトリ 700、鍵 600、Git 管理対象外。元鍵とバイト一致、TapInstall 側の鍵は保持。鍵の紛失に備え安全なバックアップが必要。アプリ ID・版・署名は維持。署名情報がなければ APK 作成でエラーとなる設定は以前の別プロジェクト検証で確認済み。
- pixi 削除後の Wrapper test-full 相当＋assembleDebug 成功（7秒、45タスク中44 up-to-date、キャッシュ復元なし、単体 NO-SOURCE、test-fast 個別未実施）。続いて APK を強制再生成（24秒）し、署名が既存 0.7.0 と一致することを確認（証明書 SHA-256 `ca8765c3130976a94f86cb89ba051fc14a3b1bd8a1fbde7bf70f4fc40b3780cd`）。実機未接続。次は 0.7.0 集約通知の実機確認。

- Filleting Fish 0.7.0（code 32）。承認済み[集約通知設計](docs/notification-summary-design.md)を実装。保存済み新着を件数のみの標準通知1件にまとめ、タップで新着一覧へ。スワイプ・タップでは記録を削除せず、次の新着や「あとで」の期限到来で再表示。再接続後は表示中の件数を同期。通知送信許可と常駐サービス用チャンネルを分け、設定への導線を追加。変更: SummaryNotification、InboxListener、Store、Decision、MainActivity、RetentionService、app/build.gradle、pixi.toml、設計書、STATUS。EGM・Ponytail コマンドは利用不可、設計との手動照合と Sol によるコードレビューを実施し、再通知と再接続の指摘を修正。アプリ全体の他アプリの標準通知を一律に折りたたむ公開 API は確認できず未実装。
- `test-full` 成功（最終11秒、28タスク中17 up-to-date、キャッシュ復元なし、単体 NO-SOURCE）。レビュー修正前にも実行したため、変更後に再実行。test-fast は Gradle ネイティブライブラリの初期化失敗で未実行、既存 `.gradle-user` を指定して test-full とビルドを実施。`build-apk` 成功（9秒、32タスク中23 up-to-date）。上書き用 APK `app/build/apk-share/FilletingFish-0.7.0.apk` SHA-256 `72cce1ab302b6a4d5f1ba2bef275ccac40b2b85305cedd7eadaa872c539a3535` は既存 0.6.0 と署名一致。通常の `app/build/outputs/apk/debug/app-debug.apk` は別のグローバル署名鍵であり上書き不可。APK は既存 TapInstall 側の debug.keystore で再署名。Android 実機未接続。次は通知送信許可、集約通知の受信・タップ・スワイプ・再通知、常駐チャンネルをオフにした場合の動作を実機確認する。サービスの表示と生存期間は OS・端末依存。

- Android SDK を共有環境の `~/Library/Android/sdk` に切替。Git 管理外の `local.properties` に `sdk.dir` を設定し、README に SDK の指定方法と PATH だけでは Gradle に伝わらないことを追記。Platform 35 と Build Tools 35.0.0 を確認。不要になったプロジェクト内 `.android-sdk`（516 MB）をシステムのゴミ箱へ移動。環境設定のみのためアプリの版は 0.6.0 のまま。既存の未コミット変更を保持。
- `pixi run test-full` 成功（1分6秒、28タスク中23 up-to-date、キャッシュ復元なし、単体テスト NO-SOURCE、test-fast 個別未実施）。`pixi run build-apk` 成功（18秒、32タスク中31 up-to-date、キャッシュ復元なし）。次の作業は 0.6.0 の実機確認。

- TapInstall の updater モジュールと専用設計書は別プロジェクトに移動済み。残っていた専用 APK 4個（旧 FilletingFish-Updater を含む）はパッケージ ID を確認してゴミ箱へ移動。Filleting Fish の APK と、両アプリの配信に使う `scripts/serve_updates.py` は保持。TapInstall 0.2.1 の新 ID は旧 ID から別アプリとしてインストールされ、旧設定・インストール許可は移行されない。実機での新 ID のインストール許可と Filleting Fish 上書きは未検証。今回アプリやビルド設定に変更はなく、テスト未実施。次は 0.6.0 の実機確認。

- Filleting Fish 0.6.0（code 31）。Android 13 以降で通知送信オフ時に設定画面から開始・停止できるフォアグラウンド常駐実験を追加。通知送信設定を有効にした後は画面復帰時に停止する。サービス種別は specialUse。ユーザーの要望により既存 `MODE_DURABLE` を「開き先を保持して引き取る（実験）」に変更し、一時的な PendingIntent を用いて既存一時モードと同条件で新着の記録・標準通知の取消を要求する。以前その設定を選択済みのアプリにも新着から適用。永続 URL の保存は未実装。保護通知・照合不可の通知は標準欄に残す。
- 配布 APK `app/build/apk-share/FilletingFish-0.6.0.apk` SHA-256 `bd763d335a0c67e190ad451759b4de8123684a5a473ca3e2267943f90a4ffc84`。ローカル test-full 相当＋本体ビルド成功（21秒、73 タスク中 58 up-to-date、両単体 NO-SOURCE、キャッシュ復元なし、test-fast 個別未実施）。ID・0.5.0 と同じ署名、git diff --check を確認。GitHub Actions 不使用。Ponytail の代替として独立レビュー。変更は `RetentionService.java`、Manifest、MainActivity、InboxListener、版設定、設計書、STATUS。Android 実機未接続。次は通知送信オフ・通知アクセスオンで常駐実験を開始し、新着 X 通知の標準欄からの取消、投稿遷移、常駐の継続を実機確認。URL 永続保存とプロセス終了後の開き先復元は未実装。

- ユーザーは常駐通知を標準通知欄に表示しないことを希望。ステータスバーのアイコンは許容し、端末再起動をまたぐ保持は要求しない。Android 13 以降はアプリの通知送信権限を拒否すると、フォアグラウンドサービスの通知は通知欄に表示されず、システムの実行中アプリには表示される（Android 公式仕様）。通知送信権限を使う他機能にも影響する。FGS の実装と端末での表示・生存期間は未検証。次は適切なサービス種別・起動条件・通知送信権限の影響を設計し、実機試験する。今回アプリ変更なし。

- 常駐保持について Android 公式仕様を確認。通知リスナーは OS 管理で切断時に再バインド要求できるが、プロセス常駐の保証はない。フォアグラウンドサービスは生存確率を高め得るが、強制停止・端末再起動・極端なメモリ逼迫でも維持できる仕組みではない。現行の PendingIntent はメモリ内で保持し、プロセス終了で参照が失われる。リスナー再接続時には標準欄に残る通知から参照復元を試みる。標準から消去した通知では復元できない場合がある。さらに同一 PendingIntent の再利用や非アクティブ参照の上限1000件で破棄される場合もある。次の検討は接続・プロセス終了原因の計測と、常駐強化の必要性・実機検証。今回アプリ変更なし。

- URL から通知対象を再び開く方法を調査し [設計メモ](docs/original-notification-dismissal.md) に追記。通知に対象の URL が独立して含まれれば保存し ACTION_VIEW で開ける可能性がある。現行診断の HTTPS 候補はタイトル・本文・拡張本文のみで、X 通知の他の extras や独自スキームは未調査。PendingIntent の公開 API から内部 Intent の URL は取得できない。ChatGPT のサンプルはこの3項目で HTTPS 候補なし、X は未確認。次は X を記録のみで受けて端末内診断を拡張し候補を調べ、対象投稿との一致・再起動後の動作を確認する。今回は調査と設計記録のみ、APK の変更なし。

- 0.5.0 実機報告。「開き先を保存できる通知だけ引き取る」では X が記録されない。実装上 `MODE_DURABLE` は常に記録前に return し、検証済みの永続リンク形式はゼロ。X の既存通知から対象を開けたことは PendingIntent が現在利用可能という結果で、永続可能なリンクの確認ではない。一時モードまたは記録のみで新着を扱える。左フリック 4.0× とアニメーションを減らすオフでも退場速度の差が見えないとの報告。コード上は左用の設定を保存し、退場時間 200／100／50ms を適用している。端末のアニメーション倍率 0.5 なら 1.0× は約100ms、4.0× は約25ms。実際の描画時間・設定適用・表示フレームは実機未測定、原因未確定。ADB 接続なし。次は 1.0× と 4.0× の同じ左フリックを実機で比較し、設定保存と描画時間を検証して修正する。今回コード変更・ビルドなし。

- Filleting Fish 0.5.0（code 30）。承認済みの[アプリ・チャンネル別の通知引き取り](docs/original-notification-dismissal.md)と赤枠カードの本文表示を実装。既存設定とチャンネル継承を維持。一時引き取りは Android 12 以降の対象新着のみ、本文の保存成功後に標準欄を再照合し取り消す。保護対象と起動先を確認できないものは標準側に残す。永続リンク形式で検証済みのものは未登録のため、そのモードでは標準欄に残す。一時的な未接続は赤にせず、開き先失効を確認したカードを赤枠にする。赤枠タップは取得した通知本文を省略せず、スクロール・選択可能な画面で表示。起動参照は永続保存しない。
- 変更は `InboxListener.java`、`MainActivity.java`、`Store.java`、`NotificationBody.java`、版設定、設計書、STATUS。EGM/Ponytail コマンドの代わりに設計差分を独立レビューし、起動用参照の再利用照合と取消コールバックが欠けた場合の保留処理を修正。最初の lint は MessagingStyle の API レベルで失敗。API 30 ガード追加後に両モジュールの test-full 相当と本体ビルドが成功（3分8秒、73 タスク中 58 up-to-date、キャッシュ復元なし、単体両方 NO-SOURCE、test-fast 個別未実施）。GitHub Actions 不使用。
- 配布 APK `app/build/apk-share/FilletingFish-0.5.0.apk`、SHA-256 `8e2e05aa419f4f6d3fd8204182ef9610da20edf66f473f9e29f923dbd6eb572e`。ID・版・0.4.1 と同じ署名を確認。旧版の実機では ChatGPT の新着から対象チャットへの遷移まで確認済み。診断では `Activity`・同じ作成元、他の手がかりはなし。次は 0.5.0 を上書きし、一時モードで標準通知取消直後の対象チャット遷移、起動先を失った後の赤枠と全文表示、切断・再起動・設定変更を確認。ADB 接続なしのため新機能の実機検証は未実施。

- Filleting Fish 0.4.1（code 29）。ユーザーの訂正どおり左右のフリック退場速度を 1.0×／2.0×／4.0× に変更。Android の倍率適用前は 200／100／50ms。保存済みの選択順を引き継ぐため 0.4.0 の 0.5× は 2.0×、0.25× は 4.0× に対応。変更は `MainActivity.java`、版設定、`docs/notification-ui-design.md`、`STATUS.md`。倍率と時間の対応をスクリプトで確認し、Ponytail 代替の限定レビューは指摘なし。
- 配布 APK `app/build/apk-share/FilletingFish-0.4.1.apk`、SHA-256 `b8719890d2cb7b23c079c9ba635d814ebecc0f7c24591191a522b0f6248472b6`。両モジュールのローカル test-full 相当と本体 APK ビルド成功（1分11秒、73 タスク中 52 up-to-date、キャッシュ復元なし、両単体 NO-SOURCE、test-fast 個別未実施）。ID・版と 0.4.0 と同じ署名を確認。GitHub Actions 不使用。ADB 接続なし。次は TapInstall 0.2.0 で上書きし、左右の速さと連続フリックを実機で確認。

- Filleting Fish 0.4.0（code 28）。承認済みの[左右別フリック速度](docs/notification-ui-design.md)を実装。ジェスチャー設定で左右個別に 1.0×／0.5×／0.25×、未設定は両方 1.0×。端末倍率適用前の退場時間は 200／400／800ms。長押し、指への追従、フリックの成立条件と後続カードの移動順は既存どおり。変更は `MainActivity.java`、版設定、設計書、`STATUS.md`。EGM drift report と Ponytail コマンドの代替として承認仕様との独立差分照合、両モジュールの lint、差分チェックを実施し、修正必須の指摘なし。
- 配布 APK `app/build/apk-share/FilletingFish-0.4.0.apk`、SHA-256 `59bff74c2202b7398c36eddf2946918790fd8e3ae013c63e1b305a3a69a3c106`。両モジュールのローカル test-full 相当と本体 APK ビルド成功（1分14秒、73 タスク中 52 up-to-date、キャッシュ復元なし、両単体 NO-SOURCE、test-fast 個別未実施）。ID `com.uniuyuni.filletingfish` と版、0.3.17 と同じ署名を確認。GitHub Actions 不使用。次は TapInstall 0.2.0 経由で実機に上書きし、左右に異なる倍率を設定後、連続フリックと「アニメーションを減らす」を確認。ADB 接続なしのため実機未検証。

- Filleting Fish 0.3.17（code 27）。設定、ジェスチャー設定、通知診断で余白を含むウィンドウ全体を既存テーマ色で不透明にし、通知一覧へ戻ると OS に従ってぼかしを復帰。OS の通知でぼかし可否が切り替わっても設定画面は不透明を維持。変更は `MainActivity.java`、`InboxWindowActivity.java`、版設定、`docs/notification-ui-design.md`、`STATUS.md`。Ponytail コマンドの代替として独立差分レビューを実施し、修正必須指摘なし。
- 配布 APK `app/build/apk-share/FilletingFish-0.3.17.apk`、SHA-256 `321baa80be75126b804095e880f634164c33acbfb08115cff4ca25644c85dc1c`。両モジュールのローカル test-full 相当と本体 APK ビルド成功（1分33秒、73 タスク中 52 up-to-date、キャッシュ復元なし、両単体 NO-SOURCE、test-fast 個別未実施）。ID と版、0.3.16 と同じ署名を確認。GitHub Actions 不使用。ADB 接続なしにつき画面端、システムバー、ぼかし復帰は実機未確認。

- Filleting Fish 0.3.16（code 26、`com.uniuyuni.filletingfish`）。メイン画面「元に戻す」の左右余白を各 3dp から 9dp へ広げ、設定の「再通知」を「アニメーションを減らす」の直前へ移動。再通知の選択肢・保存先は既存どおり。変更は `MainActivity.java`、`app/build.gradle`、`pixi.toml`、`STATUS.md`。Ponytail コマンドの代わりに対象差分を独立レビューし、修正必須の指摘なし。
- 配布 APK `app/build/apk-share/FilletingFish-0.3.16.apk`、SHA-256 `0a805f81d0eebbbf1dde7401079dd1efa48f543919e6f8a29ed596b7323b21ac`。両モジュールのローカル test-full 相当と本体の APK ビルド成功（39 秒、73 タスク中 52 up-to-date、キャッシュ復元なし、単体テスト両方 NO-SOURCE、test-fast 個別未実施）。ID と版、0.3.15 と同じ署名を確認。GitHub Actions 不使用。次は Android 15 実機でこのリンクから TapInstall 0.2.0 を選んで上書きし、更新の操作数と UI を確認。ADB 接続なしにつき未検証。

- TapInstall 0.2.0（code 3、`com.uniuyuni.filletingfish.updater`）に、ユーザー承認済みの[チャット APK 受け取り](docs/local-updater-design.md)を実装。`ACTION_VIEW`・APK MIME・`content://` を登録し、受け取ったファイルは LAN 取得と共通のアプリ ID・署名・新版チェックを経て更新する（32 MiB 上限）。配信サーバー不要。既存の専用 LAN URI も APK 内で確認。本体は既存の 0.3.15（code 25）。GitHub Actions 不使用。
- 配布 APK `app/build/apk-share/TapInstall-0.2.0.apk`、SHA-256 `356a26a135bf8f9bf3f999abfcd6cf9f04fce164765baade806051e567f83fa3`。APK 内の Intent フィルター・版・ID・旧版と同一の署名を確認。両モジュールのローカル test-full 相当と TapInstall ビルド成功（37 秒、73 タスク中 52 up-to-date、キャッシュ復元なし、単体テスト両方 NO-SOURCE、test-fast 個別未実施）。Updater lint はエラー 0、警告 6。変更は updater の Manifest、Activity、UpdatePackage、build.gradle、README、設計書、STATUS。EGM/Ponytail コマンドが利用できず、設計差分の手動照合・独立レビューで修正必須の指摘なし。
- 次は Android 15 実機で TapInstall 0.2.0 を上書き後、チャットの `FilletingFish-0.3.15.apk` から候補表示と更新を確認。同版なら更新不要の案内が想定結果。USB/ADB 接続なし。チャットがシステムインストーラーを直接指定する場合や Android が直接選ぶ場合は、候補が表示されないことがある。候補・許可画面・更新成功はいずれも実機未検証。

- 配信の目的は当面このチャット内の実機テスト。ユーザーは従来のローカルパスリンクでも実機にインストールできたと確認。通常の APK は版名付きローカルリンクを優先し、操作を短縮したい場合は既存の TapInstall の LAN 更新を利用。チャット外向け HTTPS 配信や配信元登録を当面保留。今回のアプリ・APK 変更なし。

- TapInstall 0.1.1（旧 Updater と同じ ID、code 2）に改名し、承認済みのアプリ独自の生体認証を削除。リンクやアプリ内ボタンで起動し、署名・パッケージ・新版検証後に上書き要求。Android の追加確認は維持。専用 URI は任意のアプリから起動可能で、起動元がユーザー操作かは検証できない。対象は固定配信中の正規 Filleting Fish のみ。本体の更新検証版は 0.3.15 (code 25)。
- 配信 http://192.168.11.4:8769/ と /TapInstall.apk。最新版25・起動リンク・APK MIMEとバイト一致を HTTP で確認。SHA-256 TapInstall aa4e125d47b6c129b81fe77671549d7c6964de996c46a4f9a4184b61e5e23742、本体 2177290238757aea741a7a58949d5e3d8189b13b62802dca600c009d5662bd8d。両モジュールのローカル test-full 相当＋ビルド成功（32秒、90中55 up-to-date、単体なし）。両 APK の署名確認。代替レビュー実施。実機未検証。
- 変更は updater の Activity・Manifest・Gradle、app/build.gradle、pixi.toml、scripts/serve_updates.py、README、設計書、STATUS。次は必要に応じて実機で TapInstall へ上書きし 0.3.15 更新を試す。[多アプリ・LAN 外 HTTPS の案](docs/tapinstall-multi-app-design.md) は保留。

- 2026-12-13: ユーザー承認済みの [更新アプリ設計](docs/local-updater-design.md) を実装。Updater 0.1.0（com.uniuyuni.filletingfish.updater）は専用リンクまたはアプリ内の最新確認から、固定 LAN 配信元の APK を取得。インストール済み Filleting Fish と ID・署名が一致する新しい版を生体認証後に上書き。Android が追加確認を要求すれば表示する。MIME の既定処理は変更せず、ブラウザの APK ダウンロードを通らない Chrome の起動リンクを LAN ページに掲載。検証対象の本体は版番号のみ引き上げた 0.3.14 (code 24)。
- 変更は updater/、settings.gradle、scripts/serve_updates.py、README、バージョン設定、設計案、STATUS。既存のローカル差分を保持。EGM と ponytail のコマンドは未登録、設計との手動照合・代替レビューで重大指摘なし。両モジュールの単体テストタスク・lint・assembleDebug をローカルで実行（41秒、90中30 up-to-date、単体 NO-SOURCE、test-fast 個別未実施）。両 APK は署名確認、本体 0.3.13 と 0.3.14 の署名同一。配信の4経路、MIME、APK バイト一致、未配信版 404 を確認。
- 配信: http://192.168.11.4:8769/ 、Updater は /FilletingFish-Updater.apk、更新 APK は /apk/24.apk。SHA-256 は Updater d8482424f321b632c113e541552baf4a3617765a935671906d40af20641e3a6b、本体 857df178a136572cfb70a2e108ae1a949297b92ba4e746f2f2a0b967fcf9f6a2。GitHub Actions 不使用。次は同一 LAN の Android 15 で初回許可、Chrome のリンク、生体認証、標準追加確認の有無、既存履歴・通知アクセス保持を確認。実機未接続のため未検証。チャットからの直接起動を一般化する HTTPS App Links は未構成。


- 0.3.13 (code 23)。設定最上部に小さく Filleting Fish と versionName を表示。「通知診断」を追加。既定オフで記録対象の通知だけを最大60件メモリに保持。通知元パッケージ・受信時刻・起動種別・作成元一致・shortcutId/locusId/会話タイトル/表示本文の HTTPS 候補の有無を表示。本文・URL・ID の値は診断に保持しない。HTTPS 候補は対象へのリンクと確定していない。元通知の取消は変更なし。
- 変更: NotificationDiagnostics.java、InboxListener.java、MainActivity.java、バージョン設定、STATUS。レビューで重大問題なし。ローカル test-full 相当＋assembleDebug 成功（40秒、45中25 up-to-date、単体 NO-SOURCE、test-fast 未実施）。署名と ID 確認。LAN 配信 http://192.168.11.4:8768/FilletingFish-0.3.13.apk、APK Content-Type および SHA-256 一致（c88bb20d38a059c5f6116d46c76f371e522c066a4e1dcbeb4c0061fa18a0f3a9）。次は X・会話アプリを記録対象にし、診断を有効化したまま新着を受信して更新後の項目を確認。実機未検証。
- 永続化する通知の手がかりを Android 公開 API で調査し、docs/original-notification-dismissal.md に追記。通知元・本文などは現行保存済み、PendingIntent の種類・shortcutId は照合や診断用。locusId と ACTION_VIEW_LOCUS は対応アプリで直接起動の候補。次は元通知を残したまま X と会話アプリの項目有無・再起動後の遷移を検証する。今回の変更は設計案と STATUS のみ。

- 標準通知との二重処理を避ける方針として、検証済みの開き先を保存できる通知だけ取り込んで元通知を消し、その他は標準欄に残す案に [設計](docs/original-notification-dismissal.md) を絞った。新モードの適用はアプリ単位、既存履歴と記録のみ設定は保持。X に明示 URL があるか未確認。AGENTS.md の設計承認待ち。アプリと APK に変更なし。

- 0.3.12 (code 22)。ぼかし有効時の tint alpha を13/255（約5%）に変更。一覧上部は未処理件数、受信サービス接続状態、歯車のみ。タイトルと通知アクセス許可状態表示を削除し、設定内の通知アクセスへの入口は維持。接続変化時はラベルのみ更新。MainActivity.java、InboxListener.java、InboxWindowActivity.java、バージョン設定、STATUS を更新。レビューで重大問題なし。
- ローカル test-full 相当＋assembleDebug 成功（58秒、45中25 up-to-date、単体 NO-SOURCE、test-fast 未実施）。署名確認。LAN 配信 http://192.168.11.4:8767/FilletingFish-0.3.12.apk の HEAD 200、APK Content-Type、GET と元の SHA-256 一致（c334d9328b8849f21707ed4bec5851ed6ef99469915bc5395d37cff1c1eb39b1）を確認。次は実機で背景と接続状態の切替を確認。実機未検証。

- 0.3.11 (code 21)。ユーザー実機ではぼかしは有効で背景色が濃すぎた。ぼかし時の tint alpha を170から32に下げ、ウィンドウの暗転を無効化。見出し・件数・詳細本文・設定には局所的な背景を維持。通知一覧下部の通知アクセスボタンを削除、設定内に導線あり。変更は MainActivity.java、InboxWindowActivity.java、values-v31 テーマ、Gradle/Pixi バージョン、STATUS。レビューで詳細本文のコントラスト指摘を受け対応。
- ローカル test-full 相当＋assembleDebug 成功（2分28秒、45中20 up-to-date、単体 NO-SOURCE、test-fast 未実施）。署名確認。LAN 配信 http://192.168.11.4:8766/FilletingFish-0.3.11.apk の HEAD 200 と APK Content-Type、GET とビルド成果物の SHA-256 一致（024c8df697ffbeffa8b878f84eb2d683f6c067038912fc4bd8164a953f526be9）を確認。次は実機で背景と文字の見え方を確認。実機未検証。

- 2026-12-13: ユーザー指定で APK の HTTP 配信は Content-Type: application/vnd.android.package-archive を返す。0.3.10 を単一 APK だけ公開する scripts/serve_apk.py で LAN 配信。URL http://192.168.11.4:8765/FilletingFish-0.3.10.apk（Mac の LAN IP と配信プロセスに依存）。版名付きファイルは app/build/apk-share/ に作成。HEAD 200 と Content-Type/Content-Disposition、GET の SHA-256 一致、ルート 404 を確認。Android 側でのダウンロードは未確認。アプリ変更・再ビルドなし。次回は新 APK を版名付きでコピーし、pixi run python3 scripts/serve_apk.py APKパス --bind LANアドレス で配信し GET/HEAD を検証する。

- 0.3.10 (code 20)。背景が黒くぼけが見えない報告。Android 15 には API があるが端末・OS状態・背後タスクに依存。ぼかし有効時のみ tint alpha を216から170に変更し、設定を開いた時点の OS ぼかし状態を表示。背後タスクの有無は判定しない。InboxWindowActivity.java、MainActivity.java、バージョン設定、STATUS を変更。レビューで重大指摘なし。
- 最新 APK app/build/outputs/apk/debug/app-debug.apk、署名と ID 確認、SHA-256 e901c5088966051c164804a62f9c022548bf1d90344a30be579ef9b8a1d5d1ef。ローカル test-full 相当＋assembleDebug 成功（36秒、45中25 up-to-date、単体なし、test-fast 未実施）。次は Android 15 で別アプリから二本指起動し、背景と設定の状態を確認。ADB 接続なし、実機未検証。

- 0.3.9 (code 19)。フリックの退場後、下のカードを元の位置から約220msで上へ移動。設定を枠なしの歯車に変更。MainActivity.java、drawable/ic_settings.xml、バージョン設定、デザイン案、STATUS を更新。レビューで重大指摘なし。
- 最新 APK app/build/outputs/apk/debug/app-debug.apk、署名確認、SHA-256 24a1e9c6647038e7bb61abb67206f2f54097839ff6e0f219898bee808cd7c0d5。ローカル test-full 相当＋assembleDebug 成功（1分28秒、45中20 up-to-date、単体なし、test-fast 未実施）。次は実機でフリック後の移動と連続操作を確認。実機未検証。

- 0.3.8 (code 18)。フリック退場中は元の行の領域を確保し、退場後に一覧を詰める。タッチ中の再描画は保留。上部設定を枠なしアイコンに変更し読み上げラベルを付与。MainActivity.java、バージョン設定、デザイン案、STATUS を更新。レビューで重大指摘なし。
- 最新 APK app/build/outputs/apk/debug/app-debug.apk、署名確認、SHA-256 7108f213c8a15c871c95451b5f195b48e81343e4c0e7bb0ce9f18b1a14c7901d。ローカル test-full 相当＋assembleDebug 成功（1分53秒、45中25 up-to-date、単体なし、test-fast 未実施）。次は実機で退場順序とアイコンを確認。実機未検証。

- 0.3.7 (code 17)。ユーザー指示に合わせ、左右フリックは指を離した位置から同方向へ約200msで画面外に移動。長押しや詳細ボタンなどその場で外す操作は約360msの縮小。出現の拡大は維持。MainActivity.java、バージョン設定、設計案、STATUS を更新。差分レビューで重大問題なし。
- 最新 APK app/build/outputs/apk/debug/app-debug.apk、署名確認、SHA-256 51003473782b3ef2ad468a55c8abfc583e3a528c512a2fd1f7113b841e882b02。ローカル test-full 相当＋assembleDebug 成功（2分14秒、45中25 up-to-date、単体 NO-SOURCE、test-fast 未実施）。次は実機で左右フリックと長押しの退場を確認。実機未検証。

- 0.3.6 (code 16)。出現・退場がフェードだった指摘を受け、新着は78%→100%の拡大（280ms）、退場は中心に縮小（360ms）。レビュー指摘により表示だけを拡大し、外側の操作領域を維持。既存カードの初回表示とアニメーション軽減時は即時表示。MainActivity.java、バージョン設定、デザイン案、STATUS を変更。
- 最新 APK app/build/outputs/apk/debug/app-debug.apk、署名確認、SHA-256 d382013fd6ee2cc521ebab452dd8ea5be046f6ed91ee01765e124ff20824bb96。ローカル test-full 相当＋assembleDebug 成功（2分4秒、45中25 up-to-date、単体 NO-SOURCE）。次は Android 実機で一覧表示中に新着を受け、拡大と長押し時の縮小を確認。実機未検証。

- 0.3.5 (code 15)。X の「ポストを送信中」が多数表示される報告。旧実装で同一キーの時刻更新が別行になり得た。InboxListener で同一の有効通知キー・アプリ・チャンネル・見出し・本文・開き先の更新は同じ行を再利用する。削除後の再投稿、別キー、内容や開き先の差は維持。再接続はキーと投稿時刻の両方が一致する既知の対応だけ保持。過去の重複行は変更しない。実機の再現・改善は未確認。
- 変更は InboxListener.java、app/build.gradle、pixi.toml、STATUS.md。差分レビューの再接続指摘を反映。ローカル test-full 相当＋assembleDebug 成功（69秒、45中32 up-to-date、単体なし）。APK app/build/outputs/apk/debug/app-debug.apk、署名確認済み、SHA-256 affdc176404b7392e067cd01dbe6c597a081166a4b84b85f3f946db7e1ff4440。次は X の新規投稿を一度行い、送信中の通知更新で新しい行が増え続けないか確認。

- 0.3.4 の Android 15 実機で通知アクセスの OFF→ON 後に「接続中」に復帰したとユーザーが確認。固定時間の終了処理は実装していない。バックグラウンドの受信継続を要件として追跡し、画面を閉じた状態で新着が記録されるか確認する。以前の切断理由と長時間の受信は未確認。コード変更なし。

- 0.3.4 の設定画面をユーザーが確認し「未接続」。表示は設定画面を開いた時点の値。通知アクセス許可はユーザー確認済み。接続の復旧を優先し、Android 設定で通知アクセス OFF→ON 後、画面を開き直した結果を確認する。ADB 接続なし。失敗が続く場合は端末のサービス接続状態を調査。コード変更なし。

- 2026-12-13: 0.3.4 でも通知未取得とユーザー報告。通知アクセスと対象アプリの「記録のみ」は確認済み。最後の実機成功報告は 0.2.2 の新着 X 通知。0.3.0 の受信は未確認、0.3.1 配布後に一晩ゼロの初報、0.3.2 の再接続対策でも未解消。発生版は 0.3.0 / 0.3.1 に絞って調査するが、版の変更が原因とは未確定。旧 APK はこの作業フォルダーで確認できず、版別の再現試験は未実施。次は実機で新着が標準欄に出た直後の受信サービス接続表示と、該当通知チャンネルの規則を確認する。今回の変更は STATUS のみ。

- 0.3.4 (code 14)。MainActivity のボタンで枠内の縦余白を4dpから2dpへ詰め、外側にインセットを付けて48dpの操作領域を維持。枠線を淡い青の1pxに変更。設定のアプリ一覧左にアプリアイコン（取得不可時は既定アイコン）を表示し、アプリ内ダイアログに共通の角丸・配色を適用。変更は MainActivity.java、app/build.gradle、pixi.toml、STATUS.md。既存差分を保持。
- 最新 APK app/build/outputs/apk/debug/app-debug.apk。ローカル test-full 相当＋assembleDebug 成功（30秒、45中25 up-to-date、単体 NO-SOURCE）。レビューで重大問題なし。次は Android 実機で文字拡大・ライト／ダークとアプリ一覧・ダイアログの見た目を確認。実機未検証。

- 0.3.3 (code 13)。MainActivity の上部・下部ボタン、タブ、設定画面のボタン・検索欄・チェック項目を通知カードの角丸・配色・余白に統一。選択タブを背景色で表示。変更は MainActivity.java、app/build.gradle、pixi.toml、STATUS.md。既存差分を保持。レビューで重大な新規問題なし。
- 最新 APK app/build/outputs/apk/debug/app-debug.apk。ローカル test-full 相当＋assembleDebug 成功（52秒、45中25 up-to-date、単体テストなし、test-fast 未実施）。ID と署名確認済み。SHA-256 82988a032ec32dcd074ac64ff496ac7fdd0313cd7b11b62d842b2e25b5a80c03。次は実機でライト／ダーク、文字拡大、上下ボタンと設定の見た目を確認する。実機未検証。

- 2026-12-13 / 0.3.2 (code 12)。ユーザーの Android 15 で一晩記録ゼロ。追加したアプリから標準通知は届いていたことを確認。接続断またはチャンネル個別設定などの可能性があり、実機の原因未特定。0.3.1 は通知を開くときだけ再接続を要求していた。0.3.2 は画面復帰とリスナー切断後にも許可済みなら要求し、設定画面に表示時点の接続状態を表示。レビューで再切断や再要求の間隔に関する指摘を受け、切断ごとに5秒後の試行に変更。
- 変更: InboxListener.java、MainActivity.java、app/build.gradle、pixi.toml、STATUS.md。既存差分を維持。次は Android 15 に上書きし、対象アプリの新着通知を標準欄に残して受信を確認。受信ゼロなら設定を開き直して接続状態とチャンネル別設定を確認する。端末の ADB 接続なし、実機未検証。
- 0.3.2 のローカル test-full 相当 + assembleDebug 成功（13秒、31/45 up-to-date、単体 NO-SOURCE）。署名と ID 確認済み。APK app/build/outputs/apk/debug/app-debug.apk、SHA-256 b42b76dd89f2be04b7b2c298b99406d68634f701d0e624e83121a3832d3f10aa。

- 最新 0.3.1 (code 11)。退場を360msに延長（端末0.5倍で約180ms）。レビューで指摘された反映済み更新の再描画によるフェード中断も修正。通知タップ時の未接続は許可済みなら非同期で再接続要求、最大2秒後まで待って標準欄の通知を照合。旧通知の開き先は標準欄に残るものから復元を試す。消去済みでプロセスをまたいだものは復元できない。
- 変更: MainActivity.java、InboxListener.java、app/build.gradle、pixi.toml、STATUS.md。test-full 相当＋assembleDebug 成功（11秒、45中31 up-to-date、単体 NO-SOURCE、test-fast 未実施）。署名確認済み。APK app/build/outputs/apk/debug/app-debug.apk、SHA-256 52cee755772fd9b3761cdb2ff6f43e5110099b1fcc2eb80cdf9740b590647cdc。次は Android 15 実機の0.5倍で退場と、標準欄に残した更新前の通知を確認。いずれも未実機検証。
- 0.3.0 / versionCode 10。ユーザー承認済みの通知一覧デザインを実装。角丸カード、アプリ名と時刻、見出し15sp・本文10spで最大2行、新着・選択タブ・Undo の短いフェード、アニメーション軽減設定。
- 長押しは成立時に一度だけ割り当てを実行。既定は保存、ポイに変更可能。行が一覧から外れると約110msのフェードを表示し次の操作を妨げない。成立前の移動・キャンセルは処理しない。Android 12+ の OS ぼかしを使用できる場合は背後をぼかす。端末・タスク状態に依存し、ぼかし無効時は不透明。
- 変更は MainActivity.java、InboxWindowActivity.java、manifest、テーマリソース、Gradle/Pixi のバージョン、docs/notification-ui-design.md、STATUS.md。既存ローカル差分を保持。21st.dev の作例リンクを修正済み。EGM 専用コマンドは登録なし。承認案との手動照合と代替コードレビューを実施し、重大な新規問題なし。
- ローカル test-full 相当＋assembleDebug 成功（25秒、45中20 up-to-date、単体 NO-SOURCE、test-fast 個別未実施）。署名と applicationId com.uniuyuni.filletingfish を確認。APK app/build/outputs/apk/debug/app-debug.apk、SHA-256 709c79cda38bd3fd46ffbe8ee3aa9458b62a2a6be7b47ef6404691230a5ab3c5。GitHub Actions 不使用。
- 0.2.2 の Android 15 で新着 X 通知から投稿への遷移はユーザー確認済み。他アプリは順次確認予定。0.3.0 は接続端末なし。実機で長押し・指を離すときの二重処理なし・連続操作・減速設定・別アプリからのぼかし表示を確認する。
- 未完は SQLite/Room、期限、Undo の競合安全性、予約復元、RecyclerView と大量件数性能。履歴自動削除は停止中。
