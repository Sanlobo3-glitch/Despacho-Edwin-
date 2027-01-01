#!/data/data/com.termux/files/usr/bin/bash
cd "$(dirname "$0")" || exit 1
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
W=""
for d in ~/ArepasElCondor ~/EmeraldAndroid ~/LobitoAIcore ~/ArepasElCondorAdmin ~/LobitoAPK; do
  if [ -f "$d/gradlew" ] && [ -f "$d/gradle/wrapper/gradle-wrapper.jar" ] && grep -q 'gradle-8.9-' "$d/gradle/wrapper/gradle-wrapper.properties"; then W=$d; break; fi
done
[ -z "$W" ] && { echo "No encontré un gradlew 8.9 en tus proyectos"; exit 1; }
mkdir -p gradle && cp "$W/gradlew" . && cp -r "$W/gradle/wrapper" gradle/
{ java -version; bash gradlew --version; echo "SDK=$SDK"; ls "$SDK/platforms" "$SDK/build-tools"; aapt2 version; } 2>&1 | tee entorno.txt
[ -d "$SDK" ] && echo "sdk.dir=$SDK" > local.properties
A2="$(command -v aapt2)"
set -o pipefail
if bash gradlew assembleDebug ${A2:+-Pandroid.aapt2FromMavenOverride=$A2} 2>&1 | tee build.log; then OK=1; else OK=0; fi
APK=app/build/outputs/apk/debug/app-debug.apk
if [ $OK = 1 ] && [ -f $APK ]; then
  cp $APK ~/storage/downloads/Despacho.apk && echo "OK: Descargas/Despacho.apk"
else
  cat entorno.txt build.log | grep -vE '^$' | tail -60 > ~/storage/downloads/despacho-error.txt
  echo "Falló: envíame Descargas/despacho-error.txt"
fi
