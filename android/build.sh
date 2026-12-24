#!/bin/bash
# Fabrica la APK de Jujo Studio. Uso: ANDROID_SDK=/ruta/sdk ./build.sh
set -e
SDK=${ANDROID_SDK:?falta ANDROID_SDK}
BT=$SDK/build-tools/34.0.0; JAR=$SDK/platforms/android-34/android.jar
cd "$(dirname "$0")"; rm -rf out; mkdir -p out/classes out/assets/www
cp ../studio/index.html ../studio/u2netp.onnx ../studio/ort.wasm.min.js ../studio/ort-wasm-simd-threaded.mjs ../studio/ort-wasm-simd-threaded.wasm out/assets/www/
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -I $JAR --manifest AndroidManifest.xml -A out/assets -o out/base.apk out/res.zip --min-sdk-version 29 --target-sdk-version 34 -0 wasm -0 onnx
javac -nowarn -source 8 -target 8 -bootclasspath $JAR -d out/classes src/es/jujo/studio/*.java
(cd out/classes && jar cf ../classes.jar .)
java -cp ${R8:-$BT/lib/d8.jar} com.android.tools.r8.D8 --release --min-api 29 --lib $JAR --output out out/classes.jar
(cd out && zip -q base.apk classes.dex)
$BT/zipalign -f -p 4 out/base.apk out/aligned.apk
[ -f jujo.keystore ] || keytool -genkeypair -keystore jujo.keystore -alias jujo -keyalg RSA -keysize 2048 -validity 10000 -storepass jujostudio -keypass jujostudio -dname "CN=Jujo Studio" >/dev/null
$BT/apksigner sign --ks jujo.keystore --ks-pass pass:jujostudio --key-pass pass:jujostudio --out JujoStudio.apk out/aligned.apk
$BT/apksigner verify JujoStudio.apk && ls -la JujoStudio.apk
