#!/usr/bin/env bash
set -euo pipefail

VERSION="${1:-}"
CODE="${2:-}"
NOTES_FILE="${3:-}"

if [[ -z "$VERSION" || -z "$CODE" ]]; then
  echo "Uso: ./release.sh <versionName> <versionCode> [notas.md]"
  echo "Ejemplo: ./release.sh 1.0.0 1"
  exit 1
fi
if ! [[ "$CODE" =~ ^[0-9]+$ ]]; then
  echo "versionCode debe ser un número entero."
  exit 1
fi
if ! command -v gh >/dev/null 2>&1; then
  echo "Falta GitHub CLI (gh). Instálalo y ejecuta 'gh auth login'."
  exit 1
fi
gh auth status >/dev/null

cd "$(dirname "$0")"
ANDROID_DIR="$(pwd)"
PROJECT_DIR="$(cd .. && pwd)"
DIST="$PROJECT_DIR/dist/android"
mkdir -p "$DIST"

BRANCH="$(git -C "$PROJECT_DIR" rev-parse --abbrev-ref HEAD)"
if [[ "$BRANCH" != "main" && "${ALLOW_BRANCH:-0}" != "1" ]]; then
  echo "Estás en la rama '$BRANCH'. Las releases se publican desde 'main'."
  echo "Fusiona primero, o usa ALLOW_BRANCH=1 si sabes lo que haces."
  exit 1
fi
if [[ -n "$(git -C "$PROJECT_DIR" status --porcelain)" && "${ALLOW_DIRTY:-0}" != "1" ]]; then
  echo "Hay cambios sin commitear. La release debe corresponder a un commit concreto."
  echo "Haz commit primero, o usa ALLOW_DIRTY=1 para forzarlo."
  exit 1
fi

MANIFEST_URL="https://github.com/mariorht/chalkin/releases/latest/download/version.json"
LATEST_CODE="$(curl -fsSL "$MANIFEST_URL" 2>/dev/null | python3 -c 'import json,sys; print(json.load(sys.stdin).get("versionCode", 0))' 2>/dev/null || echo 0)"
if (( CODE <= LATEST_CODE )); then
  echo "versionCode $CODE debe ser mayor que el último publicado ($LATEST_CODE)."
  exit 1
fi

export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"

echo "Compilando Chalkin $VERSION ($CODE)…"
./gradlew :app:assembleRelease \
  -PversionCode="$CODE" \
  -PversionName="$VERSION" \
  -PchalkinApiUrl=https://www.chalkin.es/ \
  --no-daemon

APK="app/build/outputs/apk/release/app-release.apk"
if [[ ! -f "$APK" ]]; then
  echo "No se generó un APK firmado."
  echo "Crea android/keystore.properties (ver keystore.properties.example) o define las variables ANDROID_KEYSTORE_*."
  exit 1
fi

APKSIGNER="$(find "$ANDROID_HOME/build-tools" -name apksigner 2>/dev/null | sort -V | tail -1 || true)"
if [[ -n "$APKSIGNER" ]]; then
  "$APKSIGNER" verify --print-certs "$APK" >/dev/null
fi

cp "$APK" "$DIST/chalkin.apk"
SHA256="$(sha256sum "$DIST/chalkin.apk" | awk '{print $1}')"

if [[ -n "$NOTES_FILE" && -f "$NOTES_FILE" ]]; then
  NOTES="$(cat "$NOTES_FILE")"
else
  NOTES="Chalkin Android $VERSION"
fi

python3 - "$DIST/version.json" "$CODE" "$VERSION" "$NOTES" <<'PY'
import json
import sys

path, code, version, notes = sys.argv[1:]
data = {
    "versionCode": int(code),
    "versionName": version,
    "apkUrl": "https://github.com/mariorht/chalkin/releases/latest/download/chalkin.apk",
    "releaseUrl": f"https://github.com/mariorht/chalkin/releases/tag/android-v{version}+{code}",
    "notes": notes,
}
with open(path, "w", encoding="utf-8") as handle:
    json.dump(data, handle, ensure_ascii=False, indent=2)
PY

TAG="android-v${VERSION}+${CODE}"
echo "Publicando release $TAG…"
gh release create "$TAG" \
  "$DIST/chalkin.apk" \
  "$DIST/version.json" \
  --title "Chalkin Android $VERSION" \
  --notes "$NOTES" \
  --latest \
  --target "$(git -C "$PROJECT_DIR" rev-parse HEAD)"

echo
echo "Release publicada: $TAG"
echo "APK estable:      https://github.com/mariorht/chalkin/releases/latest/download/chalkin.apk"
echo "Manifest:         https://github.com/mariorht/chalkin/releases/latest/download/version.json"
echo "SHA-256:          $SHA256"
