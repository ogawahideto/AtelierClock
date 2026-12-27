# 丸太の立体彫刻時計

木目を残したまま、丸太から立体の数字を削り出します。

Windows/index.html 単体でブラウザから利用できます。Windows 版は Windows フォルダで Go 1.24 以降を使ってビルドします。

```sh
GOOS=windows GOARCH=amd64 go build -trimpath -ldflags="-s -w -H windowsgui" -o LogFormClock.exe .
```

Android 版は Android/build.sh に沿って Android SDK と Java、ECJ を準備し、環境変数 KEYSTORE と KSPASS にご自身の署名鍵とパスワードを指定して Android 内で bash build.sh を実行します。署名鍵は含みません。
