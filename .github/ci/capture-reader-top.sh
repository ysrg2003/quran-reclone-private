#!/usr/bin/env bash
# Captures the top of the reader for two APKs in the same emulator: the released 1.0.10 and the candidate.
# One still with the bars shown (what the user complained about) and one with the bars hidden (a tasmee-like screen).
set -u
PKG=com.tarteelak
ACT=com.example.quranoffline.MainActivity
ART=artifacts
mkdir -p "$ART"
log() { echo "[capture] $*"; }
shot() { adb exec-out screencap -p > "$ART/$1.png" 2>/dev/null && log "shot $1 ($(stat -c%s "$ART/$1.png" 2>/dev/null || echo 0) bytes)" || log "SHOT FAILED $1"; }

dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1; }
has_text() { dump && grep -q -- "$1" /tmp/ui.xml 2>/dev/null; }

tap() {
  dump || { log "TAP $1: no ui xml"; return 1; }
  python3 - "$1" <<'PY'
import re, subprocess, sys, xml.etree.ElementTree as ET
label = sys.argv[1]
try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception as exc:
    print('TAP xml unreadable:', exc); sys.exit(1)
exact, contains = [], []
for node in root.iter('node'):
    t = (node.get('text') or '').strip(); d = (node.get('content-desc') or '').strip()
    if t == label or d == label: exact.append(node)
    elif label in t or label in d: contains.append(node)
for node in exact + contains:
    n = re.findall(r'-?\d+', node.get('bounds') or '')
    if len(n) == 4:
        x = (int(n[0]) + int(n[2])) // 2; y = (int(n[1]) + int(n[3])) // 2
        subprocess.run(['adb', 'shell', 'input', 'swipe', str(x), str(y), str(x), str(y), '350'], check=False)
        print('TAPPED', label, x, y); sys.exit(0)
print('NOT FOUND', label); sys.exit(1)
PY
}

run_case() {
  local label=$1 apk=$2
  log "== $label =="
  adb uninstall $PKG >/dev/null 2>&1 || true
  adb install -r "$apk" || { log "INSTALL FAILED $label"; return 1; }
  adb shell pm grant $PKG android.permission.RECORD_AUDIO >/dev/null 2>&1 || true
  adb shell am start -W -n $PKG/$ACT >/dev/null 2>&1 || true
  sleep 12
  # First launch puts a word-audio prompt over the list. Wait for it, then dismiss it, up to 40 s.
  local p=0
  while [ "$p" -lt 40 ]; do
    if has_text "تنزيل صوت الكلمات"; then
      log "word-audio prompt up, dismissing with لاحقًا"
      tap "لاحقًا" || true
      sleep 3
      if has_text "تنزيل صوت الكلمات"; then log "prompt still up, tapping again"; adb shell input tap 458 1061 >/dev/null 2>&1; sleep 3; fi
      if ! has_text "تنزيل صوت الكلمات"; then log "prompt gone"; break; fi
    fi
    sleep 4; p=$((p+4))
  done
  # The surah list must be reachable before anything else is tapped.
  local l=0
  while [ "$l" -lt 40 ]; do
    if has_text "اختر السورة"; then log "surah list up"; break; fi
    sleep 4; l=$((l+4))
  done
  tap "فتح" || true
  sleep 10
  if has_text "Got it"; then tap "Got it" || true; sleep 2; fi
  local waited=0
  while [ "$waited" -lt 90 ]; do
    if has_text "بدء التسميع"; then log "reader ready after ${waited}s"; break; fi
    sleep 5; waited=$((waited+5))
  done
  sleep 2
  shot "reader-top-$label-bars-shown"
  adb shell input tap 540 1200 >/dev/null 2>&1 || true
  sleep 3
  shot "reader-top-$label-bars-hidden"
  adb shell am force-stop $PKG >/dev/null 2>&1 || true
  sleep 2
}

echo "== settings =="
adb shell settings put global package_verifier_enable 0 || true
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0 || true; done

run_case "before-1.0.10" apk/before.apk
run_case "after-candidate" apk/candidate.apk
adb logcat -d > "$ART/logcat.txt" 2>&1 || true
log done
