#!/usr/bin/env bash
# =============================================================================================
# build.sh — build Debug + Release APKs and copy them, renamed, into dist/.
#
#   scripts/build.sh                 # debug + release
#   scripts/build.sh --debug-only
#   scripts/build.sh --release-only
#
# Release signing (optional) — export these before running; otherwise the release APK is UNSIGNED:
#   KEYSTORE_PATH       absolute path to the .jks/.keystore file
#   KEYSTORE_PASSWORD   keystore password
#   KEY_ALIAS           key alias inside the keystore
#   KEY_PASSWORD        key password
#
# Create a keystore once with:
#   keytool -genkeypair -v -keystore release.jks -alias release -keyalg RSA -keysize 4096 -validity 10000
# =============================================================================================
set -euo pipefail

cd "$(dirname "$0")/.."

BUILD_DEBUG=1
BUILD_RELEASE=1
for arg in "$@"; do
  case "$arg" in
    --debug-only) BUILD_RELEASE=0 ;;
    --release-only) BUILD_DEBUG=0 ;;
    -h|--help) sed -n '2,18p' "$0"; exit 0 ;;
    *) echo "Unknown option: $arg"; exit 2 ;;
  esac
done

chmod +x ./gradlew 2>/dev/null || true

# ---------- Signing check ---------------------------------------------------------------------
SIGNED=0
if [[ $BUILD_RELEASE -eq 1 ]]; then
  missing=()
  for v in KEYSTORE_PATH KEYSTORE_PASSWORD KEY_ALIAS KEY_PASSWORD; do
    [[ -z "${!v:-}" ]] && missing+=("$v")
  done
  if [[ ${#missing[@]} -eq 0 && -f "$KEYSTORE_PATH" ]]; then
    SIGNED=1
    echo "✓ Release signing configured (keystore: $KEYSTORE_PATH)"
  else
    echo "⚠ Release will be UNSIGNED. Missing: ${missing[*]:-keystore file at \$KEYSTORE_PATH}"
    echo "  (Unsigned APKs cannot be installed until signed with apksigner.)"
  fi
fi

# ---------- Build -----------------------------------------------------------------------------
TASKS=()
[[ $BUILD_DEBUG -eq 1 ]] && TASKS+=("assembleDebug")
[[ $BUILD_RELEASE -eq 1 ]] && TASKS+=("assembleRelease")

echo "▶ ./gradlew ${TASKS[*]}"
./gradlew --console=plain "${TASKS[@]}"

# ---------- Collect outputs -------------------------------------------------------------------
# Read versionName from the app build file so artifact names track releases.
VERSION="$(grep -m1 -oE 'versionName *= *"[^"]+"' app/build.gradle.kts | sed -E 's/.*"([^"]+)"/\1/')"
VERSION="${VERSION:-0.0.0}"
APP_NAME="android-template"
SHA="$(git rev-parse --short HEAD 2>/dev/null || echo nogit)"

mkdir -p dist
copied=()

if [[ $BUILD_DEBUG -eq 1 ]]; then
  src="app/build/outputs/apk/debug/app-debug.apk"
  dst="dist/${APP_NAME}-${VERSION}-${SHA}-debug.apk"
  cp "$src" "$dst" && copied+=("$dst")
fi

if [[ $BUILD_RELEASE -eq 1 ]]; then
  if [[ $SIGNED -eq 1 ]]; then
    src="app/build/outputs/apk/release/app-release.apk"
    dst="dist/${APP_NAME}-${VERSION}-${SHA}-release.apk"
  else
    src="app/build/outputs/apk/release/app-release-unsigned.apk"
    dst="dist/${APP_NAME}-${VERSION}-${SHA}-release-unsigned.apk"
  fi
  cp "$src" "$dst" && copied+=("$dst")
fi

echo
echo "═════════════ Build summary ═════════════"
for f in "${copied[@]}"; do
  printf '  %-60s %s\n' "$f" "$(du -h "$f" | cut -f1)"
done
echo "✓ BUILD SUCCEEDED"
