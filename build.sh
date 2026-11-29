#!/usr/bin/env bash
# Builds Reverie APK with Ubuntu's packaged Android tools (no Gradle / Google SDK).
set -euo pipefail
cd "$(dirname "$0")"
SDK=/usr/lib/android-sdk; BT=$SDK/build-tools/debian; JAR=$SDK/platforms/android-23/android.jar
rm -rf build && mkdir -p build/classes
aapt package -f -M AndroidManifest.xml -S res -I $JAR -F build/unsigned.apk
# key_service.xml: turn the stand-in attribute nestedScrollingEnabled (0x01010436) into canPerformGestures
# (0x0101050d, API 24) in the compiled XML's resource map. Both are the element's highest ID, so the order holds.
python3 - build/unsigned.apk <<'PY'
import sys, zipfile
apk, name = sys.argv[1], "res/xml/key_service.xml"
with zipfile.ZipFile(apk) as z: items = [(i, z.read(i)) for i in z.infolist()]
old, new = bytes.fromhex("36040101"), bytes.fromhex("0d050101")
with zipfile.ZipFile(apk, "w") as z:
    for info, data in items:
        if info.filename == name:
            assert data.count(old) == 1, "stand-in attribute not found exactly once"
            data = data.replace(old, new)
        z.writestr(info, data)
PY
javac --release 8 -nowarn -Xlint:-options -cp $JAR -d build/classes $(find src -name "*.java")
java -jar $BT/lib/dx.jar --dex --output=build/classes.dex build/classes
(cd build && cp classes.dex classes.dex.tmp && mv classes.dex.tmp classes.dex && aapt add unsigned.apk classes.dex >/dev/null)
zipalign -f 4 build/unsigned.apk build/aligned.apk
[ -f debug.keystore ] || keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
  -alias rotator -keyalg RSA -keysize 2048 -validity 36500 -dname "CN=Reverie" >/dev/null 2>&1
apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android --out build/Reverie.apk build/aligned.apk
echo "built: $(pwd)/build/Reverie.apk"
