#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
for f in settings.gradle.kts build.gradle.kts app/build.gradle.kts app/src/main/AndroidManifest.xml app/src/main/java/com/mikhaildezprofi/opentune/MainActivity.kt app/src/main/java/com/mikhaildezprofi/opentune/data/AudiusApi.kt app/src/main/java/com/mikhaildezprofi/opentune/data/LocalMusicRepository.kt app/src/main/java/com/mikhaildezprofi/opentune/player/PlaybackService.kt; do
  test -s "$f" || { echo "MISSING: $f"; exit 1; }
done
if grep -R -E 'play-services-ads|audience-network-sdk|appsflyer|adjust-android' app/build.gradle.kts app/src/main; then
  echo "Unexpected advertising/attribution dependency found."
  exit 1
fi
echo "OK: required source files present."
echo "OK: no known advertising SDK dependency declarations."
echo "NOTE: source compilation has not yet been verified; Android SDK is required."