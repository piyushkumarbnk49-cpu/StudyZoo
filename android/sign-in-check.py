"""Runs on the CI emulator: presses 'Sign in with Google' inside the app and prints any crash."""
import json, subprocess, time, urllib.request
import websocket

def adb(*a):
    return subprocess.run(['adb', *a], capture_output=True, text=True).stdout.strip()

print(adb('install', '-g', 'android/app/build/outputs/apk/debug/app-debug.apk'))
adb('logcat', '-c')
adb('shell', 'am', 'start', '-W', '-n', 'com.studyzoo.app/.MainActivity')
time.sleep(30)
pid = adb('shell', 'pidof', 'com.studyzoo.app')
adb('forward', 'tcp:9222', 'localabstract:webview_devtools_remote_' + pid)
page = json.load(urllib.request.urlopen('http://localhost:9222/json'))[0]
ws = websocket.create_connection(page['webSocketDebuggerUrl'], suppress_origin=True, timeout=60)

def js(code):
    ws.send(json.dumps({'id': 1, 'method': 'Runtime.evaluate', 'params': {'expression': code, 'returnByValue': True}}))
    while True:
        m = json.loads(ws.recv())
        if m.get('id') == 1:
            return m['result']['result'].get('value')

print('RESULT before:', js("location.href + ' | native=' + !!window.StudyZooNative + ' | button hidden=' + document.getElementById('auth').hidden"))
js("document.getElementById('auth').click()")
time.sleep(30)
print('RESULT pid before/after:', pid, adb('shell', 'pidof', 'com.studyzoo.app'))
print('RESULT foreground:', [l.strip() for l in adb('shell', 'dumpsys', 'activity', 'activities').splitlines() if 'ResumedActivity' in l][:2])
log = adb('logcat', '-d')
print('RESULT crash:', adb('logcat', '-d', '-b', 'crash')[-3000:] or 'none')
for l in [l for l in log.splitlines() if 'AndroidRuntime' in l or 'CredManProvService' in l or 'GetCredential' in l][-20:]:
    print('RESULT log:', l[:300])
