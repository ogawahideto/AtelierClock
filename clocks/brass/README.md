# からくり時計

大小の歯車がかみ合い、時を刻みながら回り続けます。

Windows/index.html 単体でブラウザから利用できます。Windows 版は Windows フォルダで Go 1.24 以降を使ってビルドします。

```sh
GOOS=windows GOARCH=amd64 go build -trimpath -ldflags="-s -w -H windowsgui" -o BrassClock.exe .
```

