#!/bin/bash
set -eu
S=${SDK:-/tmp/sdk}
B=$S/android-15
J=$S/android-35/android.jar
mkdir -p out/classes
$B/aapt package -f -M AndroidManifest.xml -S res -A assets -I "$J" -F out/unsigned.apk
java -jar "$S/ecj.jar" -8 -proc:none -bootclasspath "$J" -d out/classes *.java
$B/d8 --min-api 26 --lib "$J" --output out out/classes/art/hideto/stoneformclock/*.class
(cd out; zip -q unsigned.apk classes.dex)
$B/zipalign -f 4 out/unsigned.apk out/aligned.apk
$B/apksigner sign --ks "$KEYSTORE" --ks-pass env:KSPASS --out ../StoneForm-Android.apk out/aligned.apk
$B/apksigner verify --verbose ../StoneForm-Android.apk
$B/aapt dump badging ../StoneForm-Android.apk | head -15
