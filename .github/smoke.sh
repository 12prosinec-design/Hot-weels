#!/usr/bin/env bash
# Installs the APK, opens the camera scanner and presses random buttons. Any crash fails the build.
set -euo pipefail
A=sk.peghunter.app
adb install -g PegHunter.apk
adb logcat -c
adb shell am start -W -n $A/.MainActivity
sleep 12
adb shell pidof $A
W=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1); X=${W%x*}; Y=${W#*x}
adb shell input tap $((X / 2)) $((Y - Y / 14))
sleep 15
adb shell pidof $A
adb shell dumpsys media.camera | grep -iE "Client package|$A" | head -3 || true
adb shell monkey -p $A --pct-syskeys 0 --throttle 120 -s 7 500 | tail -3
sleep 3
adb logcat -d > logcat.txt
if grep -A25 "FATAL EXCEPTION" logcat.txt | grep -A25 "$A"; then echo "The app crashed"; exit 1; fi
if grep -E "ANR in $A" logcat.txt; then echo "The app froze"; exit 1; fi
echo "Smoke test passed"
