#!/usr/bin/env bash
# Captures the tafsir screen on the candidate: one still where an ayah's text is covered by a neighbour,
# one where the book has no tafsir for the ayah, and one of the tafsir screen itself with no global note.
set -u
PKG=com.tarteelak
ACT=com.example.quranoffline.MainActivity
ART=artifacts
mkdir -p "$ART"
log() { echo "[tafsir] $*"; }
shot() { adb exec-out screencap -p > "$ART/$1.png" 2>/dev/null && log "shot $1 ($(stat -c%s "$ART/$1.png" 2>/dev/null || echo 0) bytes)" || log "SHOT FAILED $1"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1; }
has_text() { dump && grep -q -- "$1" /tmp/ui.xml 2>/dev/null; }

tap() {
  dump || { log "TAP $1: no ui xml"; return 1; }
  python3 - "$1" <<'PY'
import re, subprocess, sys, xml.etree.ElementTree as ET
label = sys.argv[1]
root = ET.parse('/tmp/ui.xml').getroot()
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

# Opens a surah by name from the list, scrolling until its row is on screen.
open_surah() {
  local name=$1 i=0
  while [ "$i" -lt 40 ]; do
    dump
    if grep -q -- "$name" /tmp/ui.xml 2>/dev/null; then
      python3 - "$name" <<'PY'
import re, subprocess, sys, xml.etree.ElementTree as ET
name=sys.argv[1]
root=ET.parse('/tmp/ui.xml').getroot()
row=None
for node in root.iter('node'):
    t=(node.get('text') or '').strip()
    if t==name: row=node; break
if row is None: print('NO ROW'); sys.exit(1)
n=[int(x) for x in re.findall(r'-?\d+', row.get('bounds'))]
y=(n[1]+n[3])//2
# the فتح button sits on the same row, left of the title in RTL
best=None
for node in root.iter('node'):
    t=(node.get('text') or '').strip()
    if t=='فتح':
        m=[int(x) for x in re.findall(r'-?\d+', node.get('bounds'))]
        if abs(((m[1]+m[3])//2)-y)<60: best=m; break
if best is None: print('NO OPEN BUTTON'); sys.exit(1)
x=(best[0]+best[2])//2; y2=(best[1]+best[3])//2
subprocess.run(['adb','shell','input','swipe',str(x),str(y2),str(x),str(y2),'350'],check=False)
print('OPENED',name,x,y2)
PY
      sleep 8; return 0
    fi
    adb shell input swipe 540 1800 540 600 400 >/dev/null 2>&1
    sleep 2; i=$((i+1))
  done
  log "surah $name not found"; return 1
}

open_tafsir() {
  # long-press the first ayah, then take التفسير from the action circle
  adb shell input swipe 540 700 540 700 900 >/dev/null 2>&1
  sleep 3
  tap "التفسير" || { log "tafsir action not found, dumping"; dump; return 1; }
  sleep 6
}

echo "== settings =="
adb shell settings put global package_verifier_enable 0 || true
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0 || true; done

adb uninstall $PKG >/dev/null 2>&1 || true
adb install -r apk/candidate.apk || log "INSTALL FAILED"
adb shell pm grant $PKG android.permission.RECORD_AUDIO >/dev/null 2>&1 || true
adb shell am start -W -n $PKG/$ACT >/dev/null 2>&1 || true
sleep 12
p=0; while [ "$p" -lt 40 ]; do
  if has_text "تنزيل صوت الكلمات"; then log "prompt up"; tap "لاحقًا" || true; sleep 3
     has_text "تنزيل صوت الكلمات" || break; fi
  sleep 4; p=$((p+4))
done

# 1) covered ayah: سورة التكوير, الميسر (default book)
log "== covered ayah: التكوير =="
open_surah "سورة التكوير" && open_tafsir && shot "tafsir-covered-81-11-14"
adb shell input keyevent 4 >/dev/null 2>&1; sleep 3; adb shell input keyevent 4 >/dev/null 2>&1; sleep 3

# 2) missing ayah: سورة المدثر, then switch the book to ابن كثير
log "== missing ayah: المدثر + ابن كثير =="
if open_surah "سورة المدثر"; then
  open_tafsir
  tap "كتاب التفسير" || true
  sleep 2
  tap "تفسير ابن كثير" || true
  sleep 6
  shot "tafsir-missing-74-ibnkathir"
fi

adb logcat -d > "$ART/logcat.txt" 2>&1 || true
log done
