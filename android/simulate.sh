#!/usr/bin/env bash
# Presses the volume buttons on a simulated phone and checks what the app recorded.
set -uo pipefail
APK="$1"
fail() { echo "::error::$1"; adb logcat -d | grep -E 'AndroidRuntime|TimingTest' | tail -40; adb exec-out screencap -p > screenshot.png; exit 1; }
count() { adb logcat -d -s TimingTest:I | grep -cE "$1"; }
adb install "$APK" || fail "Install failed"
adb logcat -c
adb shell am start -W -n nz.timingtest/.MainActivity
sleep 3
adb shell uiautomator dump /sdcard/ui.xml
XY=$(adb shell cat /sdcard/ui.xml | tr '>' '\n' | grep 'text="Start"' | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}')
[ -n "$XY" ] || fail "Start button not found"
adb shell input tap $XY; sleep 2
[ "$(count 'start,')" = 1 ] || fail "Start was not recorded"
adb shell input keyevent 24 24 24 24 24 24 24 24; adb shell input keyevent 25; sleep 1
L=$(count 'lap,volume,,'); P=$(count 'rep,volume,,')
adb exec-out screencap -p > screenshot.png
echo "::notice::App open: $L of 8 volume up presses recorded as laps, $P of 1 volume down as rep complete"
[ "$L" = 8 ] && [ "$P" = 1 ] || fail "Expected 8 laps and 1 rep complete"
adb shell input keyevent 223; sleep 15
adb shell input keyevent 24; sleep 1; adb shell input keyevent 24; sleep 1; adb shell input keyevent 24; sleep 2
echo "::notice::Screen off: $(count 'lap,volume.*screen off') of 3 volume up presses recorded (simulated, real phones may differ)"
adb logcat -d | grep -q 'FATAL EXCEPTION.*' && adb logcat -d | grep -A3 'FATAL EXCEPTION' | grep -q nz.timingtest && fail "The app crashed"
exit 0
