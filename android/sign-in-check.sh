#!/bin/bash
# Opens the app on an emulator, taps Friends > Sign in with Google, and prints any crash.
adb install StudyZoo.apk
adb logcat -c
adb shell am start -W -n com.studyzoo.app/.MainActivity
sleep 25
tap() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  adb pull /sdcard/ui.xml ui.xml >/dev/null
  xy=$(python3 -c "
import re,sys
for n in re.findall(r'<node [^>]*>',open('ui.xml').read()):
    if re.search(r'(text|content-desc)=\"'+sys.argv[1],n):
        a,b,c,d=map(int,re.search(r'bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',n).groups());print((a+c)//2,(b+d)//2);break
" "$1")
  echo "tap $1 at: $xy"
  [ -n "$xy" ] && adb shell input tap $xy
}
tap "Allow"; sleep 2
tap "Skip"; sleep 2
tap "Friends"; sleep 8
tap "Sign in with Google"; sleep 25
echo "PID after sign-in: $(adb shell pidof com.studyzoo.app)"
echo "--- crash log"
adb logcat -d -b crash | tail -40
echo "--- app messages"
adb logcat -d | grep -iE "studyzoo|credential|GoogleId" | grep -E " [EWF] " | tail -25
