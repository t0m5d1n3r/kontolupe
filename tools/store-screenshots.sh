#!/usr/bin/env bash
# Bildschirmfotos für F-Droid/GitHub aus dem Demo-Modus (Test StoreScreenshots, Variante „mock“).
# Erwartet ein laufendes Gerät/Emulator (adb). Ergebnis: ./store-screenshots/<de-DE|en-US>/*.png
# Läuft absichtlich außerhalb von connectedMockAndroidTest: das deinstalliert die App am Ende
# und würde die Bilder mitlöschen.
set -euo pipefail

./gradlew :app:installMock :app:installMockAndroidTest

# Instrumentierung der Testvariante suchen, z. B.
# instrumentation:io.github.t0m5d1n3r.kontolupe.mock.test/androidx.test.runner.AndroidJUnitRunner (target=io.github.t0m5d1n3r.kontolupe.mock)
line=$(adb shell pm list instrumentation | tr -d '\r' | grep 'kontolupe' | head -n 1)
runner=$(echo "$line" | sed -E 's/^instrumentation:([^ ]+) .*/\1/')
target=$(echo "$line" | sed -E 's/.*\(target=([^)]+)\).*/\1/')
echo "Runner: $runner, App: $target"

out=$(adb shell am instrument -w -r \
  -e class io.github.t0m5d1n3r.kontolupe.StoreScreenshots \
  -e storeScreenshots true \
  "$runner" | tr -d '\r')
echo "$out" | tail -n 30
# am instrument liefert auch bei Fehlschlägen Exit-Code 0
if echo "$out" | grep -qE 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed'; then
  echo "StoreScreenshots fehlgeschlagen" >&2
  exit 1
fi

rm -rf store-screenshots
adb pull "/sdcard/Android/data/$target/files/store-screenshots" store-screenshots
find store-screenshots -name '*.png' | sort
test "$(find store-screenshots -name '*.png' | wc -l)" -eq 12
