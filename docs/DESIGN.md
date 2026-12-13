# Respoi / Filleting Fish (Saba) 詳細設計 v0.3
2026-11-29 | 実装指針・暫定仕様 | リポジトリ・applicationId は変更しない

## 0. 製品の定義
Android標準通知センターの実用上の代替。大量の通知を、情報の価値を失わず、最小限の時間・操作・認知負荷で捌く。片手・親指一本・揺れる電車内が基準。標準通知欄は補助。アプリに通知を集めること自体は目的ではない。機能追加の採否は処理時間、操作数、誤操作、認知負荷で決める。
初期版はローカル・オフライン・root不要・AIなし。AI要約、意味的重複統合、Gmail全文は別フェーズ。暫定製品名 Filleting Fish (Saba)、コード名 Respoi。名称の商標確認は未実施。

## 1. 決定事項と暫定値
- 初期ジェスチャー：左右どちらでもフリック＝ポイ、どこでも長押し＝保存、どこでもタップ＝詳細。上下スクロールは一覧移動。保存で未処理一覧から消える。確認ダイアログなし。
- あとで：詳細からワンタップ。標準通知では保存・あとでボタン、スワイプでポイ。Android標準の左右別割当や長押しの上書きは不可。
- 保存・ポイ・あとでのいずれも復元可能。原文を先に保存し、ポイは即削除しない。
- 初期状態は単一タップ領域。左右二分割は任意。三分割は採用しない。操作のカスタマイズを強制しない。
- 暫定値（実機測定後調整）：長押し350ms（200〜800ms）、ポイ7日（1/7/30日）、あとで60分（15/60/180分）、Undo表示5秒。未処理・保存は無期限。数値はユーザー確定値ではない。
- 初回は記録対象の選択を明示。安全な通知を記録のみで試せる一括選択を用意。置換・消去は別途明示的な opt-in。既存の全アプリ対象外設定を勝手に変更しない。

## 2. UI/UX
### 2.1 通知センター
上部は小さいタイトル、未処理件数、検索、設定。本文領域は RecyclerView による時系列一覧。下部は未処理・保存・あとで・履歴、親指が届く位置にUndo。最初に未処理を開く。初期順序は新着順、グループ化しない。アプリ名/アイコン、要件、時刻。AIなしではタイトルと本文冒頭から決定的に作る表示用短文（事実を補わない）。タップで同じ行を展開して取得済み原文と元アプリへのリンク、あとで、保存/ポイの明示操作を表示。取得できない本文は取得不可と明記。
行は密度設定（標準56dp、コンパクト48dpを目安）、文字拡大時は高さ可変。小さなアイコンだけを狙わせない。新着は操作中に行の位置を移動させず、上部に「新着n件」提示、操作終了後またはタップで反映。既存行の更新もジェスチャー中は保留。安定ID、スクロール位置保持。最上段の連続フリックで次の通知が同位置へ来る。アニメは短く、連続操作をブロックしない。設定から減らせる。アクセシビリティの明示アクションを各行に提供、TalkBack・キーボードでも操作可能。端末設定のフォント倍率・RTL・システムバーのinsetsを尊重。
### 2.2 ジェスチャー認識
GestureConfig: leftSwipe, rightSwipe, longPress, tapWhole, tapLeft, tapRight, splitEnabled, splitRatio, longPressMs, hapticEnabled。割当候補はポイ/保存/詳細/あとで/元アプリ/何もしない。複数選択は独立した明示ボタン（長押し保存との衝突を避ける）。左右反転と初期化。2分割比率20〜80%（5%刻み）、設定画面で領域プレビュー。詳細表示と復元にアクセスできなくなる割当は警告し、明示ボタンで代替できる。
ACTION_DOWNで対象IDと設定を固定。ViewConfigurationのtouchSlopを超えたら軸判定、縦優勢はスクロール、横優勢はフリック。横優勢比1.3を暫定値とし曖昧なら未確定。移動が閾値を超えたら長押しタイマー取消。横確定後の反転・指離しは判定（距離は行幅の25%を目安、短い高速フリック閾値は実機で調整）。長押し成立時は軽い触覚フィードバックを出し、UPで確定する方式を初期案とする。離す前に大きく移動/キャンセルすれば不発。ACTION_CANCEL、複数指、画面離脱では操作しない。1ジェスチャーにつき1コマンド。DB確定失敗は行を復元し短いエラーを表示。長押しとタップの両発火を禁止。
### 2.3 検索・復元
保存・履歴・あとでを含めアプリ/期間/タイトル/本文で検索。日本語部分一致を必須、FTSは候補だが形態素やトークン制限を検証する。履歴はポイ時刻と期限を表示。Undoは直近操作の逆コマンド、連続操作も逆順に可能（セッション内最大50件を暫定）。一括処理は選択件数を表示し単一トランザクション、Undoも一括。後続の更新で版が変わった操作は勝手に巻き戻さず競合を表示。削除済みデータは復元不能と明示。

## 3. 呼び出し
優先するUXは左右・高さ・長さ・幅を変更できる画面端ハンドル。触れる小領域のみ TYPE_APPLICATION_OVERLAY を用いる。タップまたは内側スワイプでセンター表示。システム戻るジェスチャーと競合する端の位置は避け、タッチを全面で横取りしない。オーバーレイは明示許可、初期OFF。ロック中・機密画面では内容を表示せず、OSのオーバーレイ抑止を尊重する。表示維持・電池・OS制限・FGS必要性を実機検証し、実現性確認前に常時起動を保証しない。FGSが必要ならタイプ・通知・ストア要件を別途確認。権限取消やプロセス終了時は安全に消える。
代替手段：TileService のクイック設定タイル（API34以上は PendingIntent 版）、ホームウィジェット/アプリアイコン、任意の低優先度入口通知。画面端が使えない機種でも全機能を使えること。AccessibilityServiceによる標準通知欄の乗っ取り、root、隠しAPIは初期版で使わない。

## 4. 構造・責務
Java17、minSdk26、現状 compile/target35、既存 applicationId com.respoi.app。初期は Java + AndroidX RecyclerView + Room/SQLite + WorkManager を候補とする（依存バージョンはビルド時に互換性確認）。公開時のtarget要件は別途確認。
- capture/NotificationListener: OSコールバックを軽く抽出し、直列ワーカーへ。接続状態、再接続スナップショット、削除理由、ランキングを管理。
- domain/NotificationRecord, Revision, DecisionCommand, Rule, GestureConfig: Android UIから独立。
- data/Repository: DB取引、移行、検索、監査、容量管理。
- engine/PolicyResolver: アプリ/チャンネル規則、保護判定、通知副作用の計画。
- engine/DecisionService: 状態遷移、Undo、予約、標準通知アクション共通入口。
- bridge/SystemNotificationBridge: 置換・取消・集約・照合、操作トークン検証。
- ui/InboxActivity, InboxViewModel, GestureController, SettingsActivity, Recovery: 一覧と設定。DB観測＋差分更新。
- entry/TileService, EdgeHandleController, Widget: 入口。センターと同じ状態ソース。
- jobs/SnoozeWorker, RetentionWorker: 再通知/期限整理。AI拡張は別モジュール。
全DB書き込みはバックグラウンド。UIから直接 OS通知取消やSharedPreferencesの状態更新を呼ばない。OS副作用はDBコミット後に行い、成功/失敗/不明を記録する。プロセス復帰時に照合。アプリ内の通知ルールとAndroidの通知チャンネル設定は別物。

## 5. データモデル
SQLite/Room、マイグレーション必須。時刻はUTC epoch ms、表示だけローカル化。
records(id UUID PK, profileScope, sourcePackage, sourceChannel, sourceKey, generation, currentRevisionId, firstSeenAt, lastSeenAt, state, stateVersion, stateChangedAt, snoozeUntil nullable, expiresAt nullable, sourceActive, sourceRemovalReason nullable, protected, capturedMode, bridgeStatus)
revisions(id PK, recordId FK, receivedAt, sourcePostTime, fingerprint, title, text, bigText, subText, textLines, messagingPayload, category, flags, visibility, payloadAvailability, truncated)
rules(profileScope, package, channel nullable, mode, updatedAt)
operations(id PK, recordId, fromState, toState, fromVersion, toVersion, previousSnoozeUntil, previousExpiresAt, batchId nullable, createdAt, undoStatus)
outbox(id PK, recordId, expectedVersion, expectedRevision, actionType, status, attempts, createdAt)
settings(typed preferences) / source_tombstones(profileScope, key, generation, fingerprint, expiresAt)
indexes: state+lastSeenAt、expiresAt、snoozeUntil、sourceKey+profileScope、recordId+receivedAt。通知の更新履歴は原文を保持、サイズ制限・切り詰めを明示。画像バイナリは初期対象外。PendingIntentは生存中だけメモリ参照（永続シリアライズしない）。プロフィール間の混同禁止。OS側が渡さない情報は取得不可。IDや本文のJava hashCodeだけで同一判定しない。
既存SharedPreferencesから読み取り可能なレコードを一度だけトランザクション移行（hiddenの本文が旧版で削除済みなら復元不能フラグ）。件数・状態を照合後に移行済みを記録、旧データの削除は検証後。失敗時は旧データを保全。

## 6. 取得と重複・更新
onListenerConnected後 getActiveNotifications で現存分を照合。onNotificationPostedでOS key、プロフィール、package、postTime、本文/メッセージ/意味のあるフィールドをスナップショット。SHA-256等の正規化fingerprint（比較用で匿名化ではない）。同一active generation + 同一内容は重複として扱い再表示しない。更新はrevisionに追加、同一の連続通知として表示。OS削除/再投稿でgenerationを区別。再接続は過去のkeyだけでなくactive状態と内容を確認し、判断不能なら新規として残す。別アプリの意味的な重複統合は初期版では行わない。
同一キーが更新された場合：未処理なら表示を更新、保存/ポイ済みなら新たな実質内容は新規未処理として扱い旧判断を残す（同内容やランキングだけの更新は再通知なし）。進捗通知は保護/記録のみ。group summaryは子が捕捉できる場合のみ省略し、summaryしかない情報は保持。自アプリ通知は除外。空本文は空と表示し、捏造しない。
onNotificationRemovedはsourceActiveを変更するだけ。元アプリが消した通知はローカル状態を変えない。接続断中の消失通知は回収不能な場合があり、UIに接続状態/最終受信時刻を表示する。権限なし・DB障害時は元通知を触らない。

## 7. 状態機械
NEW → SAVED / TRASH / SNOOZED。SAVED/TRASH/SNOOZED → NEW（復元）。SNOOZED → NEW（期限）。TRASH → PURGED（期限後のみ、原文削除）。明示的な状態変更はどのタブからも行える。全処理は expected stateVersion によるcompare-and-set。通知アクションは recordId・version・一意なcommand tokenで冪等化、古い通知のdeleteIntentで保存済みがポイされないようにする。
ポイの期限はポイした時刻から計算。復元で期限解除。保持期間変更は今後のポイに適用する初期仕様（過去分の即時削除を避ける）。期限整理の遅延は許容、期限切れ前の消去は禁止。保存・未処理の自動消去なし。容量逼迫時は警告し、新規取得/消去を安全に停止、勝手に保存データを捨てない。
あとで は snoozeUntil をDB保存、WorkManager等で最早期限を再計画。再起動/プロセス復帰/アプリ起動時に overdue を照合。通常は厳密な時刻保証なし（Doze等）。再設定や復元で古い予約は無効化。初期動作は未処理への復帰＋ユーザーが許可した場合のみ低負担の再通知。音/バイブはAndroid設定とDNDを尊重。

## 8. 標準通知欄との連携
優先順位: 保護規則 > チャンネル別 > アプリ別 > 全体。未指定は対象外。保護対象（通話、緊急、アラーム、メディア、ナビ、FGS、ongoing/no-clear、重要システム等）は取消・置換せず、記録可能な範囲で記録のみ。判定できない場合も取消しない。
対象外: 取得内容を保存しない（設定候補用メタデータのみ）。記録のみ: 元通知維持、独自センターでは個別。置換: 取得済みの内容を安全に再発行。集約: 単一の低優先度の件数通知にする。非表示: 独自センターのみ。自動保存: 保存済みに入れる。自動保存/非表示の元通知取消は opt-in。
取消前条件: ユーザー許可、リスナー接続、原文DB commit済み、保護対象外、対象キーの最新版照合、置換/集約なら表示経路利用可能。APIのcancelNotificationは要求であって成功保証ではない。onNotificationRemovedとactive照合で結果確認。失敗/タイムアウト時は置換通知を撤去し元通知優先、集約件数も実際の管理対象だけに調整。アプリの更新が競合したら古い要求を停止。OSとDBを跨ぐ原子的処理は不可能、瞬間的重複や取消競合は残る。副作用再実行時も最新version確認。
元通知はサイレントに設定できる案内を用意するがOFFにすると取得不能になり得る。表示前の傍受、OSの自動グループ化阻止、強制的な常駐通知の非表示、元通知音の完全抑制は保証しない。標準通知のフリック(deleteIntent)は左右区別不可・全消去もポイになる。集約通知のフリックは表示だけを閉じ、配下の個別レコードをポイにしない。標準通知アクションは保存/あとで。本文タップで独自詳細。元アプリ遷移はユーザー操作による有効なcontentIntentの送信、失敗時は通常起動を試す（パッケージ可視性制約、起動不可も明示）。返信や元の任意アクションの転送は後回し。

## 9. プライバシー/障害
通知アクセスの説明、対象アプリ選択、いつでも停止/権限取消、アプリ別全削除、全データ削除。ネット権限は初期版なし、外部送信・分析SDKなし。android:allowBackup=falseに加えバックアップ/転送ルールを検証。ロック画面通知はprivate＋公開版は件数のみ、独自画面もロック中表示しない。DBはアプリ専用領域。端末の暗号化に依存する初期版とアプリ層暗号化（Android Keystoreで鍵管理、検索方式との整合）を区別し、後者は配布前に検証。ログには本文・送信者・認証情報を残さない。Android 15以降のOTP等の秘匿を回避しない。エラー・クラッシュ・ストレージ不足・権限取消時に元通知を消さない。ユーザーがアプリデータを消去/アンインストールした場合、ローカル保存は失われる旨を明示。
## 10. テストと受入
単体：ジェスチャー（閾値・軸・長押し競合・取消・設定反転）、規則優先度、状態機械、重複/revision、Undo競合、期限、予約の世代、保護判定。
結合：通知100/1000件、同じキー更新、別キー同本文、サマリーのみ、アプリによる取消、listener再接続、DB書込失敗、置換失敗、全消去、古いアクション、集約フリック、再起動、権限取消、OS更新、低容量、端末時刻変更。
実機：最低API26系のエミュレータ、API33/34/35以降、ユーザー端末を優先（機種未確認）、可能なら別メーカー。通知音/自動グループ/常駐通知/ジェスチャー競合/ロック/Doze/電池/画面サイズ/文字拡大。テスト通知には架空データのみ。標準通知と独自UIで同じ100件・同じ正解ラベルを順序を変えて複数回処理、読む時間込みで計測。ポイ/保存正解率、誤操作と復元時間、タップ数、起動時間p50/p95、UI応答p95、バッテリー差分を比較。
暫定性能: warm呼出300ms、操作フィードバック50ms、100件60秒（短い通知セットのみの挑戦目標）、通常操作確認0、復元1操作、意図しないデータ消失0（受信・保存に成功した範囲）、基本通信0。実測なし。片手で狙わず処理できること、標準欄より速いことを優先。
## 11. 実装順序 / 完了条件
P0 現状のビルド・実機受信。Gradle wrapper/CI追加、通知アクセスのmanifest確認、README同期、テストデータ送信。現状未ビルド。API定数等のコンパイル確認。
P1 Room/SQLite移行、revision、DecisionService、Undo/期限、テスト。現行Store/Decisionの直接変更を置換。元通知の取消を一時停止して安全性確認。
P2 RecyclerView、高密度一覧、ジェスチャー、詳細、検索、下部操作、カスタム設定。100件試験。ここが製品のコア。
P3 タイルを先に確実な入口として実装、画面端ハンドルを独立PoCで検証（操作上の優先度はハンドルが最高）。権限・電池・復帰に合格後統合。
P4 標準欄との置換/集約/保護・取消照合、再通知復元、プライバシー、実機回帰。元通知消失/二重通知試験を優先。
P5 AIは別仕様。要約・抽出・時間差を含む出来事統合を非同期拡張、原文とユーザー判断は変更しない。別アプリの確実なID一致/信頼度/統合解除、後着による更新、新しい配送状態との区別。AIなしでも全機能使用可能。クラウド送信はデフォルト禁止。
P6 Gmail全文は読み取り専用OAuth、信頼できるメールID照合、審査と費用を別途確認。サーバー原本を変更しない。iOS移植は対象外。

## 12. 現状レビュー（main 5236cdc 相当、静的確認のみ）
- InboxListener は全アプリに拡張済みだが、key+postTime+32bit本文hashで別レコードになる。summary全無視・再接続照合なし。notify成功の戻り値は表示確認ではない。取消要求後の結果未確認。集約件数が実際に消去できたかを反映しない。
- Store はSharedPreferencesで全件走査、期限整理は動作時のみ。移行と容量対策が必要。
- Decision は古いdeleteIntent/予約と現在の状態の競合、予約再設定、再起動を未処理。MainActivityの直接state変更と経路を統一する必要。
- MainActivity はScrollView/ボタン中心、一覧のジェスチャー・Undo・検索なし。リアルタイム差分更新なし。画面端/タイル未実装。
- READMEは初期Gmail限定版の記述が残っていた。manifestのリスナー宣言は公式例と照合して実機確認する。
- この文書は設計であり、ビルド、実機検証、コード修正の完了を示さない。

## 13. 参照（Android公式）
- https://developer.android.com/reference/android/service/notification/NotificationListenerService
- https://developer.android.com/reference/android/service/quicksettings/TileService
- https://developer.android.com/about/versions/15/behavior-changes-15
- https://developer.android.com/about/versions/15/behavior-changes-all
- https://developer.android.com/about/versions/12/behavior-changes-all
- https://developer.android.com/reference/android/app/Notification.Builder
- https://developer.android.com/develop/background-work/background-tasks/persistent
- https://developer.android.com/training/data-storage/room
- https://developer.android.com/develop/ui/views/notifications/channels

各数値・UI構成・ライブラリ選択は暫定。端末の挙動や配布条件の検証結果に応じて変更する。仕様変更時は目的・理由・測定結果をこの文書に反映する。

## 14. 2026-12-12 実機確認後の変更
- ユーザー補助ショートカットからの呼び出しが実機で成功。Android の Activity ショートカットを入口として使用する。
- 通知行の初期タップ動作は元アプリを開く。利用可能な通知の contentIntent を優先し、利用できない場合は元アプリの通常起動を試す。いずれも失敗した場合は画面に通知する。詳細表示は他のジェスチャーへの割当で利用できる。
- 通知行の本文は見出しの 2/3 の文字サイズとし、2行の表示領域を確保する。行は文字倍率に応じて伸縮する。
