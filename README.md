# Filleting Fish (Saba) / Respoi

Android の大量通知を片手で素早く捌くための通知センターの試作です。詳細仕様と実装順序は [docs/DESIGN.md](docs/DESIGN.md) を参照してください。Application ID は `com.uniuyuni.filletingfish` です。

## ローカルビルド

共通の JDK 17 と Android SDK Platform 35、Build Tools 35.0.0、および受諾済み SDK ライセンスが必要です。Gradle Wrapper が指定の Gradle 8.9 を使い、デフォルトでは `~/.gradle` に保存します。SDK の場所は `ANDROID_HOME` または Git 管理外の `local.properties` の `sdk.dir` で指定します。`PATH` に platform-tools を追加するだけでは Gradle に SDK の場所は伝わりません。

```sh
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew --no-daemon :app:assembleDebug
```

APK の署名設定は Git 管理外の `local.properties` に `debug.storeFile`、`debug.storePassword`、`debug.keyAlias`、`debug.keyPassword` として指定します。既存アプリを上書きするには、その APK と同じ鍵が必要です。この環境では Git 管理外の `.signing/` にあるプロジェクト専用の鍵を参照しています。鍵やパスワードをリポジトリに追加しないでください。紛失すると同じ署名での更新ができなくなるため、安全な場所にバックアップしてください。

APK は `app/build/outputs/apk/debug/app-debug.apk` に生成されます。デバッグ署名のため配布用リリースではありません。単体テストは未整備です。テストコマンドは次のとおりです。

```sh
./gradlew --no-daemon :app:testDebugUnitTest
./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug
```

前者が test-fast、後者が test-full に相当します。配布前に SDK の `apksigner verify --print-certs` で既存 APK と証明書を比較してください。

## 現行試作と制限

実機の上書き検証には別プロジェクトの TapInstall を使えます。TapInstall をインストールし、チャットの APK を開く際に候補から TapInstall を選びます。LAN の更新ページにある「TapInstall で開く」も使えます。更新対象はインストール済みの Filleting Fish に限られます。準備と配信手順は隣の TapInstall プロジェクトを参照してください。

通知元の設定画面ではアプリ名またはパッケージ名で検索できます。Android のクイック設定を編集し「Filleting Fish」タイルを追加すると、タイルから一覧を開けます。

0.1.5 では、ユーザー補助ショートカットの候補に Filleting Fish を追加しました。対応端末では、Android の「設定 → ユーザー補助」で Filleting Fish を選び、画面下からの二本指スワイプを割り当てます。直接開く動作を試すには、同じジェスチャーの割り当て先を Filleting Fish のみにします。設定画面の名称や候補の表示は端末によって異なります。

通知アクセスを許可し、設定で対象アプリを明示的に「記録のみ」にして、架空のテスト通知で確認してください。左右フリック、長押し、タップによる操作は試作段階です。ポイした通知の自動削除は安全性確認まで停止しています。通知の収集や操作の安全性、片手操作、性能は Android 実機でまだ検証していません。

「制限付き設定」と表示される場合は、Android のアプリ情報画面の右上メニューで「制限付き設定を許可」を選び、通知アクセスを許可してください。表示や手順は端末により異なります。設定画面には起動可能なアプリと観測済みの通知元が表示されます。一覧にない場合は、通知アクセス許可後にそのアプリから通知を一度表示してから設定を開き、対象を「記録のみ」にして新しい通知で確認します。通知を送る許可と通知アクセスは別です。

堅牢な DB 状態管理、再起動後の復元、詳細設計の全機能は未完成です。AI、Gmail API、メール全文、外部通信は実装していません。通知を扱う前に試作の制限を理解した上で使用してください。
