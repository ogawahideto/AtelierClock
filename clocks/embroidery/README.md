# 花刺繍の時計

色糸をひと針ずつ渡し、数字に小さな花を咲かせます。

Windows/index.html 単体でブラウザから利用できます。Windows 版は Windows フォルダで Go 1.24 以降を使ってビルドします。

```sh
GOOS=windows GOARCH=amd64 go build -trimpath -ldflags="-s -w -H windowsgui" -o EmbroideryClock.exe .
```

