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
keep() { cp -f /tmp/ui.xml "$ART/ui-$1.xml" 2>/dev/null || true; }
has_text() { dump && grep -q -- "$1" /tmp/ui.xml 2>/dev/null; }

# Android shows a one-time "Viewing full screen / Got it" hint over the reader; it swallows every tap until dismissed.
gotit() { if has_text "Got it"; then log "dismissing the full-screen hint"; tap "Got it" || true; sleep 2; fi; }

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
      gotit; sleep 8; return 0
    fi
    adb shell input swipe 540 1800 540 600 400 >/dev/null 2>&1
    sleep 2; i=$((i+1))
  done
  log "surah $name not found"; return 1
}

# The reader hides its bars in full screen; a plain tap on the page brings them back.
show_bars() {
  has_text "الانتقال السريع" && return 0
  adb shell input swipe 540 1200 540 1200 350 >/dev/null 2>&1
  sleep 2
  has_text "الانتقال السريع"
}

# Jumps to a page through the quick-jump dialog (page number only, digits are ASCII so adb can type them).
goto_page() {
  local page=$1
  gotit
  show_bars || log "goto: bars still hidden"
  tap "الانتقال السريع" || { log "goto: quick jump icon not found"; keep goto-missing; return 1; }
  sleep 2
  tap "صفحة" || { log "goto: page field not found"; keep goto-field; return 1; }
  sleep 1
  adb shell input keyevent 123 >/dev/null 2>&1
  for _ in 1 2 3 4; do adb shell input keyevent 67 >/dev/null 2>&1; done
  adb shell input text "$page" >/dev/null 2>&1
  sleep 1
  adb shell input keyevent 4 >/dev/null 2>&1
  sleep 1
  tap "اذهب" || { log "goto: confirm not found"; keep goto-confirm; return 1; }
  sleep 6
}

# Taps an ayah (a single tap selects it), then opens التفسير from the action circle.
open_tafsir() {
  local ok=1
  gotit
  # the reader selects an ayah on long press (a plain tap only toggles the bars), and the circle opens at the finger
  for y in 900 1200 1500 700; do
    adb shell input swipe 540 "$y" 540 "$y" 900 >/dev/null 2>&1
    sleep 3
    if tap "التفسير"; then ok=0; break; fi
  done
  if [ "$ok" -ne 0 ]; then log "tafsir action not found"; keep no-tafsir-action; return 1; fi
  sleep 10
  return 0
}

# Takes a still at the top of the tafsir list (where the first ayah's text is), then scrolls until the wanted line shows.
shot_when_visible() {
  local needle=$1 name=$2 i=0
  for _ in 1 2 3 4 5 6; do adb shell input swipe 540 700 540 1700 300 >/dev/null 2>&1; sleep 1; done
  shot "$name-top"
  while [ "$i" -lt 30 ]; do
    if has_text "$needle"; then shot "$name"; return 0; fi
    adb shell input swipe 540 1700 540 700 300 >/dev/null 2>&1
    sleep 2; i=$((i+1))
  done
  log "never saw: $needle"; keep "$name-failed"; shot "$name-failed"
  return 1
}

echo "== settings =="
adb shell settings put global package_verifier_enable 0 || true
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0 || true; done

# The reader keeps its bars hidden after the tafsir sheet closes, so the page jump icon is not reachable.
# A fresh start puts it back to the state the first case uses.
restart_app() {
  adb shell am force-stop $PKG >/dev/null 2>&1 || true
  sleep 2
  adb shell am start -W -n $PKG/$ACT >/dev/null 2>&1 || true
  sleep 10
  gotit
  local p=0; while [ "$p" -lt 30 ]; do
    if has_text "تنزيل صوت الكلمات"; then log "prompt up"; tap "لاحقًا" || true; sleep 3
       has_text "تنزيل صوت الكلمات" || break; fi
    sleep 4; p=$((p+4))
  done
}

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

# 1) covered ayah: page 586, الميسر (default book), ayahs 81:11-14 carry the "covered by the previous ayah" line
log "== covered ayah: page 586, الميسر =="
if goto_page 586; then
  open_tafsir && shot_when_visible "تفسيرها ضمن تفسير الآية السابقة" "tafsir-covered-81-11-14"
fi
shot "tafsir-screen-586"
adb shell input keyevent 4 >/dev/null 2>&1; sleep 3

# 2) missing ayah: page 406 starts at 30:16, which ابن كثير has nothing for
log "== missing ayah: page 406 + ابن كثير =="
restart_app
if goto_page 406; then
  if open_tafsir; then
    tap "كتاب التفسير" || log "book selector not found"
    sleep 2
    tap "تفسير ابن كثير" || log "ibn kathir item not found"
    sleep 12
    shot_when_visible "لا يوجد تفسير لهذه الآية في هذا الكتاب من الخادم" "tafsir-missing-30-16-ibnkathir"
    shot "tafsir-screen-406-ibnkathir"
  fi
fi

adb logcat -d > "$ART/logcat.txt" 2>&1 || true
log done
