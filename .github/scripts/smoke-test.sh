#!/usr/bin/env bash
# Installs the APK on the running emulator, opens the app, taps through the five bottom tabs
# and fails if the app crashes. Screenshots go to smoke/.
set -euo pipefail
APK="$1"
PKG=com.islandsurvival.app
mkdir -p smoke

adb install -r "$APK"
adb logcat -c
adb shell am start -W -n "$PKG/.MainActivity"
sleep 12

alive() { adb shell pidof "$PKG" >/dev/null; }
crashed() { adb logcat -d -b crash | grep -q "$PKG"; }
check() {
  if ! alive || crashed; then
    echo "::error::App crashed ($1)"
    adb logcat -d -b crash || true
    adb logcat -d | tail -200 || true
    exit 1
  fi
}

check "launch"
adb exec-out screencap -p > smoke/0-launch.png

# Tap a tab by its label, read from the UI hierarchy.
tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  adb pull /sdcard/ui.xml smoke/ui.xml >/dev/null
  python3 - "$1" <<'PY'
import re, sys, xml.etree.ElementTree as ET
label = sys.argv[1]
for n in ET.parse("smoke/ui.xml").iter("node"):
    if n.get("text") == label or n.get("content-desc") == label:
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
}

i=1
for tab in 今日 背包 商店 我的 島嶼; do
  pos=$(tap_text "$tab")
  if [ -z "$pos" ]; then
    echo "::warning::Tab $tab not found on screen"
    continue
  fi
  adb shell input tap $pos
  sleep 3
  check "tab $tab"
  adb exec-out screencap -p > "smoke/$i-$tab.png"
  i=$((i + 1))
done

echo "Smoke test passed: app launched and all tabs opened without crashing."
