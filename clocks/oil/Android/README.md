# 花鳥のアトリエ Android
Android 8.0 以降のライブ壁紙対応端末用。アプリを開き、システムの壁紙プレビューで設定します。通常は表示開始時と分の更新時に約10秒アニメーションします。Android の省電力モードでは静止表示、非表示または画面消灯時は停止します。解除には端末の設定で別の壁紙を選んでください。

## Build
The bundled assets are sufficient. Use Java 21, Android platform 35 in $SDK/android-35, build tools 35 in $SDK/android-15, and Eclipse ECJ 3.38.0 in $SDK/ecj.jar. Set KEYSTORE and KSPASS to your own signing key path and password. Run bash build.sh here. The APK is placed in the parent directory. Signing keys are not included. To regenerate assets with Python Playwright and Chromium, run export.py with ../Windows/index.html present.
