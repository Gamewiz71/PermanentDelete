#!/usr/bin/env bash
set -euo pipefail
pkg=com.permanentdelete.app
adb install -r TraceLess-2.0.apk
adb shell input keyevent 82
api=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
if (( api >= 33 )); then adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS; fi
adb shell am start -W -n "$pkg/.MainActivity"
sleep 2
adb shell uiautomator dump /sdcard/traceless-window.xml
adb pull /sdcard/traceless-window.xml /tmp/traceless-window.xml
python3 - <<'PY'
import xml.etree.ElementTree as ET
tree = ET.parse('/tmp/traceless-window.xml')
texts = [n.get('text','') for n in tree.iter('node')]
assert any('TraceLess' in t for t in texts), texts
assert any('diagnostic trial' in t for t in texts), texts
assert any('Emergency recovery' in t for t in texts), texts
PY
adb shell am force-stop "$pkg"
adb shell am start -W -n "$pkg/.MainActivity"
sleep 2
adb shell uiautomator dump /sdcard/traceless-window.xml
adb pull /sdcard/traceless-window.xml /tmp/traceless-window.xml
grep -q TraceLess /tmp/traceless-window.xml
echo "Startup, dashboard, controls and restart smoke test passed on API $api"
