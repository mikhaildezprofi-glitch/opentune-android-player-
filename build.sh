#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"
SDK="$(printenv ANDROID_SDK_ROOT 2>/dev/null || true)"
if [ -z "$SDK" ]; then SDK="$(printenv ANDROID_HOME 2>/dev/null || true)"; fi
if [ -z "$SDK" ] || [ ! -d "$SDK/platforms/android-36" ]; then
  echo "Android SDK Platform 36 не найден."
  echo "Нужны Android SDK Platform 36 и Build Tools 36.0.0."
  echo "В текущей Termux-среде Android SDK не обнаружен."
  exit 2
fi
if ! command -v gradle >/dev/null 2>&1; then
  echo "Gradle не найден в PATH."
  exit 2
fi
gradle assembleDebug
echo "APK: app/build/outputs/apk/debug/app-debug.apk"