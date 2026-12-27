# 大工の時計

大工が吊り台、はしご、足場を使い分けて木材を組みます。

Windows/index.html 単体でブラウザから利用できます。Windows 版は Windows フォルダで Go 1.24 以降を使ってビルドします。

```sh
GOOS=windows GOARCH=amd64 go build -trimpath -ldflags="-s -w -H windowsgui" -o TimberClock.exe .
```

