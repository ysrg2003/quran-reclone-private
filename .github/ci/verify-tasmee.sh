#!/usr/bin/env bash
# v1.0.12 verification: the tasmee must mark and correct ONE word for a mistake, keep the whole-ayah red
# for a real skipped ayah, and obey the two switches. Every still is tied to a stand-in turn, and the
# correction the app actually started is read from its own log line (TasmeeCorrection).
set -u

PKG=com.tarteelak
ACT=com.example.quranoffline.MainActivity
APK=${APK_PATH:-branch.apk}
ART=artifacts
mkdir -p "$ART"

log() { echo "[verify] $*"; }

shot() {
  if adb exec-out screencap -p > "$ART/$1.png" 2>/dev/null; then
    log "shot $1 ($(stat -c%s "$ART/$1.png" 2>/dev/null || echo 0) bytes)"
  else
    log "SHOT FAILED $1"
  fi
}

dumpxml() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$ART/$1.xml" >/dev/null 2>&1 && log "dump $1" || log "DUMP FAILED $1"
}

has_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || return 1
  grep -q -- "$1" /tmp/ui.xml
}

texts() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || { log "texts: no ui xml"; return 1; }
  python3 - <<'PY'
import xml.etree.ElementTree as ET
try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception as exc:
    print('xml unreadable:', exc); raise SystemExit(0)
for node in root.iter('node'):
    t = (node.get('text') or '').strip()
    d = (node.get('content-desc') or '').strip()
    if t or d:
        print('TEXT %r DESC %r %s' % (t, d, node.get('bounds')))
PY
}

tap() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || { log "TAP $1: no ui xml"; return 1; }
  python3 - "$1" <<'PY'
import re, subprocess, sys, xml.etree.ElementTree as ET
label = sys.argv[1]
try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception as exc:
    print('TAP xml unreadable:', exc); sys.exit(1)
exact, contains = [], []
for node in root.iter('node'):
    t = (node.get('text') or '').strip()
    d = (node.get('content-desc') or '').strip()
    if t == label or d == label:
        exact.append(node)
    elif label in t or label in d:
        contains.append(node)
for node in exact + contains:
    nums = re.findall(r'-?\d+', node.get('bounds') or '')
    if len(nums) == 4:
        x = (int(nums[0]) + int(nums[2])) // 2
        y = (int(nums[1]) + int(nums[3])) // 2
        subprocess.run(['adb', 'shell', 'input', 'swipe', str(x), str(y), str(x), str(y), '350'], check=False)
        print('TAPPED', label, x, y, 'exact' if node in exact else 'substring'); sys.exit(0)
print('NOT FOUND', label)
seen = []
for node in root.iter('node'):
    t = (node.get('text') or '').strip()
    d = (node.get('content-desc') or '').strip()
    if t or d:
        seen.append(t or d)
print('ON SCREEN:', ' | '.join(seen[:25]))
sys.exit(1)
PY
}

tap_last() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || { log "TAP_LAST $1: no ui xml"; return 1; }
  python3 - "$1" <<'PY'
import re, subprocess, sys, xml.etree.ElementTree as ET
label = sys.argv[1]
try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception as exc:
    print('TAP_LAST xml unreadable:', exc); sys.exit(1)
exact, contains = [], []
for node in root.iter('node'):
    t = (node.get('text') or '').strip()
    d = (node.get('content-desc') or '').strip()
    if t == label or d == label:
        exact.append(node)
    elif label in t or label in d:
        contains.append(node)
for node in reversed(exact or contains):
    nums = re.findall(r'-?\d+', node.get('bounds') or '')
    if len(nums) == 4:
        x = (int(nums[0]) + int(nums[2])) // 2
        y = (int(nums[1]) + int(nums[3])) // 2
        subprocess.run(['adb', 'shell', 'input', 'tap', str(x), str(y)], check=False)
        print('TAPPED_LAST', label, x, y); sys.exit(0)
print('NOT FOUND', label); sys.exit(1)
PY
}

dismiss_anr() {
  local tries=0
  while [ $tries -lt 3 ]; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || return 0
    if grep -q "isn.t responding" /tmp/ui.xml 2>/dev/null; then
      log "ANR dialog, dismissing"
      tap "Wait" >/dev/null 2>&1 || true
      sleep 3
      tries=$((tries+1))
    else
      return 0
    fi
  done
}

dismiss_tooltip() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || return 0
  if grep -q "Got it" /tmp/ui.xml 2>/dev/null; then
    log "full-screen tooltip, dismissing"
    tap "Got it" || true
    sleep 2
  fi
}

swipe_up() { adb shell input swipe 540 1700 540 600 300 >/dev/null 2>&1 || true; sleep 1; }

# scroll_to <label>: swipe the settings list until the label is on screen.
scroll_to() {
  local i
  for i in $(seq 1 15); do
    if has_text "$1"; then log "found on screen: $1"; return 0; fi
    swipe_up
  done
  log "NOT ON SCREEN after scrolling: $1"
  return 1
}

# toggle_row <label>: press the switch on the same row as the label. The row's switch is the
# toggleable node whose vertical band contains the label's centre; a right-edge press is the fallback.
toggle_row() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || { log "TOGGLE $1: no ui xml"; return 1; }
  python3 - "$1" <<'PY'
import re, subprocess, sys, xml.etree.ElementTree as ET
label = sys.argv[1]
try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception as exc:
    print('TOGGLE xml unreadable:', exc); sys.exit(1)
def box(node):
    nums = re.findall(r'-?\d+', node.get('bounds') or '')
    return tuple(int(n) for n in nums) if len(nums) == 4 else None
target = None
for node in root.iter('node'):
    t = (node.get('text') or '').strip()
    d = (node.get('content-desc') or '').strip()
    if label in t or label in d:
        target = node
        break
if target is None:
    print('TOGGLE NOT FOUND', label); sys.exit(1)
b = box(target)
cy = (b[1] + b[3]) // 2
best = None
for node in root.iter('node'):
    if node is target:
        continue
    nb = box(node)
    if nb is None:
        continue
    clickable = node.get('clickable') == 'true' or node.get('checkable') == 'true'
    if not clickable:
        continue
    if nb[1] <= cy <= nb[3]:
        # RTL: the switch is to the LEFT of its label, so pick the nearest toggleable node on the row.
        gap = min(abs(nb[0] - b[2]), abs(b[0] - nb[2]))
        if best is None or gap < best[0]:
            best = (gap, node)
if best is not None:
    nb = box(best[1])
    x = (nb[0] + nb[2]) // 2
    y = (nb[1] + nb[3]) // 2
    subprocess.run(['adb', 'shell', 'input', 'swipe', str(x), str(y), str(x), str(y), '350'], check=False)
    print('TOGGLED switch on row', label, x, y, 'checked=%s' % best[1].get('checked')); sys.exit(0)
x = 990
subprocess.run(['adb', 'shell', 'input', 'swipe', str(x), str(cy), str(x), str(cy), '350'], check=False)
print('TOGGLED by right-edge fallback', label, x, cy); sys.exit(0)
PY
}

# put_script <turns>: the stand-in recogniser reads its turns from this global setting.
put_script() {
  adb shell "settings put global ci_tasmee_turns '$1'" >/dev/null 2>&1 || true
  log "script: $(adb shell settings get global ci_tasmee_turns | tr -d '\r')"
}

wait_turn() { # wait_turn <n> <seconds>
  local waited=0
  while [ "$waited" -lt "$2" ]; do
    if adb logcat -d -s FakeRecognizer:I 2>/dev/null | grep -q "turn=$1 "; then
      log "stand-in turn $1 landed after ${waited}s"
      return 0
    fi
    sleep 2
    waited=$((waited+2))
  done
  log "stand-in turn $1 NOT seen after $2 s"
  return 1
}

# The first launch after an install puts a word-audio download prompt over the reader.
dismiss_word_audio_prompt() {
  if has_text "تنزيل صوت الكلمات"; then
    log "word-audio prompt on screen, dismissing with لاحقًا"
    tap "لاحقًا" || tap_last "لاحقًا" || true
    sleep 3
  fi
}

start_app() {
  adb shell am force-stop $PKG >/dev/null 2>&1 || true
  sleep 2
  adb logcat -c >/dev/null 2>&1 || true
  adb shell am start -W -n $PKG/$ACT >/dev/null 2>&1 || true
  sleep 8
  dismiss_word_audio_prompt
}

open_reader() {
  dismiss_anr
  tap "فتح" || tap "سورة الفاتحة" || tap "الفاتحة" || true
  sleep 6
  dismiss_tooltip
  sleep 3
  # The text and timings load from the content host on a fresh install; wait for the reader's own control.
  local waited=0
  while [ "$waited" -lt 90 ]; do
    if has_text "بدء التسميع"; then log "reader ready after ${waited}s"; return 0; fi
    sleep 5
    waited=$((waited+5))
  done
  log "READER NOT READY after 90s"
  shot reader-not-ready
  texts
  return 1
}

start_tasmee() {
  dismiss_tooltip
  if ! has_text "بدء التسميع"; then
    log "bars hidden, tapping the page"
    adb shell input tap 540 1200 || true
    sleep 3
  fi
  tap "بدء التسميع" || true
  sleep 4
  dumpxml "$1-scope"
  tap_last "تسميع الصفحة" || true
  sleep 6
  if has_text "إيقاف التسميع"; then log "SESSION LIVE"; else log "SESSION NOT LIVE"; fi
}

# wait_correction <seconds>: waits for a correction line since the last logcat clear, so the still is taken
# while the marks of that correction are on screen and not after it finished.
wait_correction() {
  local waited=0
  while [ "$waited" -lt "$1" ]; do
    if adb logcat -d -s TasmeeCorrection:I 2>/dev/null | grep -q TasmeeCorrection; then
      log "correction seen after ${waited}s"
      return 0
    fi
    sleep 1
    waited=$((waited+1))
  done
  log "no correction within $1 s"
  return 1
}

corrections() {
  adb logcat -d -s TasmeeCorrection:I 2>/dev/null | grep TasmeeCorrection > "$ART/$1-correction.txt" || true
  adb logcat -d -s TasmeeInput:I 2>/dev/null | grep TasmeeInput > "$ART/$1-input.txt" || true
  log "--- corrections during $1 ---"
  cat "$ART/$1-correction.txt"
  log "--- tokens that reached the tracker during $1 (last 20) ---"
  tail -20 "$ART/$1-input.txt"
}

# run_take <name> <script>: one tasmee session, stills at the last turn, correction log.
run_take() {
  local name=$1 script=$2
  put_script "$script"
  start_app
  open_reader
  adb logcat -c >/dev/null 2>&1 || true
  start_tasmee "$name"
  shot "$name-start"
  wait_turn 1 40 || true
  if wait_correction 60; then sleep 2; else wait_turn 2 40 || true; sleep 3; fi
  shot "$name"
  dumpxml "$name"
  sleep 3
  shot "$name-3s"
  corrections "$name"
  tap "إيقاف التسميع" || true
  sleep 3
  shot "$name-stopped"
}

echo "== install =="
adb shell settings put global package_verifier_enable 0 || true
adb shell settings put global verifier_verify_adb_installs 0 || true
adb shell settings put secure package_verifier_user_consent -1 || true
adb install -r "$APK" || { echo "INSTALL FAILED"; adb logcat -d > "$ART/logcat.txt"; exit 1; }
adb shell pm grant $PKG android.permission.RECORD_AUDIO || true
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
adb install -r fake-recognizer.apk || log "FAKE RECOGNIZER INSTALL FAILED"
adb shell settings put secure voice_recognition_service com.tarteelak.fakerecognizer/.FakeRecognitionService
adb shell pm grant com.tarteelak.fakerecognizer android.permission.RECORD_AUDIO || true
adb shell appops set $PKG RECORD_AUDIO allow || true
adb shell appops set com.tarteelak.fakerecognizer RECORD_AUDIO allow || true
for s in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb shell settings put global $s 0 || true
done

# A: one wrong word. Three unmatched words where ayah 2's first word is due: under 1.0.11 the
# skipped-position counter reached the whole-ayah threshold on this single mistake.
echo "== A: one wrong word =="
run_take 01-wrong-word "بسم الله الرحمن الرحيم|4000;كتاب قلم ورقة|9000"

# E: the same words as A, delivered as finished utterances only (no partial results), so the two feeds can be compared.
echo "== E: finals only =="
run_take 05-finals-only "FINAL|بسم الله الرحمن الرحيم|4000;FINAL|كتاب قلم ورقة|9000"

# B: a real skipped ayah. Two words that open ayah 5 while ayah 2 is due.
echo "== B: skipped ayah =="
run_take 02-skipped-ayah "بسم الله الرحمن الرحيم|4000;إياك نعبد|9000"

# C: the jump switch off, same take as B.
echo "== C: jump switch off =="
start_app
tap "الإعدادات" || tap "إعدادات" || true
sleep 4
tap "الحفظ والتسميع والتصحيح" || true
sleep 4
scroll_to "تصحيح القفز بين الآيات" || true
dumpxml 03-jump-switch-before
shot 03-jump-switch-before
toggle_row "تصحيح القفز بين الآيات" || true
sleep 2
dumpxml 03-jump-switch-after
shot 03-jump-switch-after
adb shell input keyevent KEYCODE_BACK || true
sleep 2
adb shell input keyevent KEYCODE_BACK || true
sleep 2
run_take 03-jump-off "بسم الله الرحمن الرحيم|4000;إياك نعبد|9000"

# D: only-spoken off, same take as A: the whole ayah being recited is drawn.
echo "== D: only-spoken off =="
start_app
tap "الإعدادات" || tap "إعدادات" || true
sleep 4
tap "الحفظ والتسميع والتصحيح" || true
sleep 4
scroll_to "إظهار الكلمات التي نُطقت فقط" || true
dumpxml 04-only-spoken-before
shot 04-only-spoken-before
toggle_row "إظهار الكلمات التي نُطقت فقط" || true
sleep 2
dumpxml 04-only-spoken-after
shot 04-only-spoken-after
adb shell input keyevent KEYCODE_BACK || true
sleep 2
adb shell input keyevent KEYCODE_BACK || true
sleep 2
run_take 04-only-spoken-off "بسم الله الرحمن الرحيم|4000;كتاب قلم ورقة|9000"

adb logcat -d > "$ART/logcat-all.txt" 2>&1 || true
grep -E "TasmeeCorrection|FakeRecognizer" "$ART/logcat-all.txt" | tail -80 > "$ART/logcat-filtered.txt" 2>&1 || true
log "done"
