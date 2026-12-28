#!/bin/bash
# Opens the app on an emulator, taps Friends > Sign in with Google, and prints any crash.
adb install -g StudyZoo.apk
adb logcat -c
adb shell am start -W -n com.studyzoo.app/.MainActivity
sleep 25
mkdir -p shots
n=0
look() {
  n=$((n+1))
  adb exec-out screencap -p > shots/$n.png
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  adb pull /sdcard/ui.xml ui.xml >/dev/null 2>&1
  echo "screen $n: $(grep -oE '(text|content-desc)="[^"]+"' ui.xml | tr '\n' ' ' | cut -c1-600)"
}
tap() {
  look
  xy=$(python3 -c "
import re,sys
for n in re.findall(r'<node [^>]*>',open('ui.xml').read()):
    if re.search(r'(text|content-desc)=\"(?i:'+sys.argv[1]+')',n):
        a,b,c,d=map(int,re.search(r'bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n).groups());print((a+c)//2,(b+d)//2);break
" "$1")
  echo "tap $1 at: $xy"
  [ -n "$xy" ] && adb shell input tap $xy
  sleep 5
}
tap "Wait"
tap "Allow"
tap "Skip"
tap "Friends"
sleep 10
tap "Sign in with Google"
sleep 25
look
echo "PID after sign-in: $(adb shell pidof com.studyzoo.app)"
echo "--- crash log"
adb logcat -d -b crash | tail -40
echo "--- app messages"
adb logcat -d | grep -iE "studyzoo|credential|GoogleId" | grep -E " [EWF] " | tail -25
