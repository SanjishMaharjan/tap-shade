#!/usr/bin/env bash
# Builds build/TapShade.apk. Needs JAVA_HOME (JDK 17) and ANDROID_HOME with platforms/android-33 and build-tools.
set -euo pipefail
cd "$(dirname "$0")"
: "${JAVA_HOME:?set JAVA_HOME to a JDK 17}" "${ANDROID_HOME:?set ANDROID_HOME to an Android SDK}"
export PATH="$JAVA_HOME/bin:$PATH"
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
JAR="$ANDROID_HOME/platforms/android-33/android.jar"
rm -rf build && mkdir -p build/gen build/classes build/test build/dex

javac -d build/test app/src/main/java/app/tapshade/SpeechText.java test/app/tapshade/*.java
java -ea -cp build/test app.tapshade.SpeechTextTest

"$BT/aapt2" compile --dir app/src/main/res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest app/src/main/AndroidManifest.xml --java build/gen -o build/base.apk build/res.zip
find app/src/main/java build/gen -name '*.java' > build/sources.txt
javac -Xlint:-options -source 11 -target 11 -classpath "$JAR" -d build/classes @build/sources.txt
find build/classes -name '*.class' > build/classes.txt
"$BT/d8" --release --min-api 30 --lib "$JAR" --output build/dex @build/classes.txt
(cd build/dex && zip -q ../base.apk classes.dex)
"$BT/zipalign" -f 4 build/base.apk build/aligned.apk

# Keep this key: Android only accepts updates signed with the same one.
[ -f debug.keystore ] || keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
  -alias debug -keyalg RSA -validity 10000 -dname "CN=TapShade Debug" >/dev/null 2>&1
"$BT/apksigner" sign --v2-signing-enabled true --v3-signing-enabled true --ks debug.keystore --ks-pass pass:android --out build/TapShade.apk build/aligned.apk
"$BT/apksigner" verify build/TapShade.apk && ls -l build/TapShade.apk
