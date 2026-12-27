# 彩光の時計

花で縁取った窓に色ガラスをはめ、光を通します。

Windows/index.html 単体でブラウザから利用できます。Windows 版は Windows フォルダで Go 1.24 以降を使ってビルドします。

```sh
GOOS=windows GOARCH=amd64 go build -trimpath -ldflags="-s -w -H windowsgui" -o GlassClock.exe .
```

