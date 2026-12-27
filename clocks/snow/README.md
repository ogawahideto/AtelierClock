# 雪の森の時計

冬の森に雪が降り、木々の枝に積もった雪が時刻を描きます。

Windows/index.html 単体でブラウザから利用できます。Windows 版は Windows フォルダで Go 1.24 以降を使ってビルドします。

```sh
GOOS=windows GOARCH=amd64 go build -trimpath -ldflags="-s -w -H windowsgui" -o SnowClock.exe .
```

## Android 8 以降
ライブ壁紙対応端末にAPKをインストールし、アプリを開いて壁紙を設定します。Android System WebView を最新版にしてください。壁紙が見えている間だけ最大毎秒5回、省電力時は毎秒1回描画します。

Android ディレクトリで、SDK（android-35/android.jar、android-15/ に Build Tools 35、ecj.jar を配置したディレクトリ）、KEYSTORE（署名鍵のパス）、KSPASS（パスワード）を環境変数で指定し、JDK 21 と zip のある環境で `bash build.sh` を実行します。
