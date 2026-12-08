#!/usr/bin/env bash
# Lanza un emulador Android, compila el APK debug y lo instala.
#
# Uso:
#   ./run_android_emulator.sh                 # AVD por defecto: chalkin_test
#   ./run_android_emulator.sh chalkin_api29   # otro AVD
#   HEADLESS=1 ./run_android_emulator.sh      # sin ventana (CI)
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
ADB="$SDK/platform-tools/adb"
EMULATOR="$SDK/emulator/emulator"
AVD="${1:-chalkin_test}"
HEADLESS="${HEADLESS:-0}"
LOG="${CHALKIN_EMULATOR_LOG:-/tmp/chalkin-emulator.log}"

if [[ ! -x "$ADB" ]]; then
  echo "No encuentro adb en $ADB" >&2
  exit 1
fi
if [[ ! -x "$EMULATOR" ]]; then
  echo "No encuentro el emulador en $EMULATOR" >&2
  exit 1
fi

connected_emulator() {
  "$ADB" devices | awk '$1 ~ /^emulator-/ && $2 == "device" { print $1; exit }'
}

EMULATOR_ID="$(connected_emulator || true)"
if [[ -n "$EMULATOR_ID" ]]; then
  echo "Ya hay un emulador conectado: $EMULATOR_ID"
else
  echo "Lanzando AVD $AVD…"
  args=(
    -avd "$AVD"
    -no-snapshot-load
    -no-audio
    -no-boot-anim
    -netdelay none
    -netspeed full
    -gpu swiftshader_indirect
  )
  if [[ "$HEADLESS" == "1" ]]; then
    args+=(-no-window)
  fi
  nohup "$EMULATOR" "${args[@]}" >"$LOG" 2>&1 &
  echo $! >/tmp/chalkin-emulator.pid
  "$ADB" wait-for-device
fi

echo "Esperando a que Android termine de arrancar…"
boot=""
for _ in $(seq 1 180); do
  boot="$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')"
  if [[ "$boot" == "1" ]]; then
    break
  fi
  sleep 2
done
if [[ "$boot" != "1" ]]; then
  echo "El emulador no terminó de arrancar. Log: $LOG" >&2
  exit 1
fi

# AGP/Kotlin no soportan el JDK 25 del sistema; usamos JDK 21 si está.
if [[ -d /usr/lib/jvm/java-21-openjdk-amd64 ]]; then
  export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
  export PATH="$JAVA_HOME/bin:$PATH"
fi
export ANDROID_HOME="$SDK"
export ANDROID_SDK_ROOT="$SDK"

echo "Compilando APK debug…"
cd "$ROOT/android"
./gradlew :app:assembleDebug --no-daemon -q

APK="app/build/outputs/apk/debug/app-debug.apk"
if [[ ! -f "$APK" ]]; then
  echo "No se generó el APK en $APK" >&2
  exit 1
fi

echo "Instalando y abriendo Chalkin…"
"$ADB" install -r "$APK" >/dev/null
"$ADB" shell am start -n es.chalkin.app/.MainActivity >/dev/null

echo
echo "Emulador listo."
echo "  API local desde el emulador: http://10.0.2.2:8001"
echo "  Log del emulador: $LOG"
