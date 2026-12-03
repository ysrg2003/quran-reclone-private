#!/usr/bin/env bash
# Bisect: the same stand-in recogniser take against 1.0.8, 1.0.9 and 1.0.10, on the real tasmee screen.
# Each APK is built from its own tag with only two log lines added (ci/tasmee-logging.py), so the words that
# reach RecitationProgressTracker and the correction the app starts are recorded for every build.
set -u

PKG=com.tarteelak
ACT=com.example.quranoffline.MainActivity
ART=artifacts
mkdir -p "$ART"

log() { echo "[bisect] $*"; }

shot() { adb exec-out screencap -p > "$ART/$1.png" 2>/dev/null && log "shot $1 ($(stat -c%s "$ART/$1.png" 2>/dev/null || echo 0) bytes)" || log "SHOT FAILED $1"; }
dumpxml() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml "$ART/$1.xml" >/dev/null 2>&1 && log "dump $1" || log "DUMP FAILED $1"; }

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
        print('TAPPED', label, x, y); sys.exit(0)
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
      log "ANR dialog, dismissing"; tap "Wait" >/dev/null 2>&1 || true; sleep 3; tries=$((tries+1))
    else return 0; fi
  done
}

dismiss_tooltip() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || return 0
  if grep -q "Got it" /tmp/ui.xml 2>/dev/null; then log "tooltip, dismissing"; tap "Got it" || true; sleep 2; fi
}

put_script() { adb shell "settings put global ci_tasmee_turns '$1'" >/dev/null 2>&1 || true; log "script: $(adb shell settings get global ci_tasmee_turns | tr -d '\r')"; }

wait_turn() {
  local waited=0
  while [ "$waited" -lt "$2" ]; do
    if adb logcat -d -s FakeRecognizer:I 2>/dev/null | grep -q "turn=$1 "; then log "turn $1 landed after ${waited}s"; return 0; fi
    sleep 2; waited=$((waited+2))
  done
  log "turn $1 NOT seen after $2 s"; return 1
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
  local waited=0
  while [ "$waited" -lt 90 ]; do
    if has_text "بدء التسميع"; then log "reader ready after ${waited}s"; return 0; fi
    sleep 5; waited=$((waited+5))
  done
  log "READER NOT READY after 90s"; shot reader-not-ready; texts; return 1
}

start_tasmee() {
  dismiss_tooltip
  if ! has_text "بدء التسميع"; then log "bars hidden, tapping the page"; adb shell input tap 540 1200 || true; sleep 3; fi
  tap "بدء التسميع" || true
  sleep 4
  dumpxml "$1-scope"
  tap_last "تسميع الصفحة" || true
  sleep 6
  if has_text "إيقاف التسميع"; then log "SESSION LIVE"; else log "SESSION NOT LIVE"; fi
}

# wait_correction <seconds>: waits for a correction line since the last logcat clear.
wait_correction() {
  local waited=0
  while [ "$waited" -lt "$1" ]; do
    if adb logcat -d -s TasmeeCorrection:I 2>/dev/null | grep -q TasmeeCorrection; then log "correction seen after ${waited}s"; return 0; fi
    sleep 1; waited=$((waited+1))
  done
  log "no correction within $1 s"; return 1
}

logs() {
  adb logcat -d -s TasmeeCorrection:I 2>/dev/null | grep TasmeeCorrection > "$ART/$1-correction.txt" || true
  adb logcat -d -s TasmeeInput:I 2>/dev/null | grep TasmeeInput > "$ART/$1-input.txt" || true
  adb logcat -d -s FakeRecognizer:I 2>/dev/null | grep FakeRecognizer > "$ART/$1-turns.txt" || true
  log "--- $1 corrections ---"; cat "$ART/$1-correction.txt"
  log "--- $1 tokens reaching the tracker (last 12) ---"; tail -12 "$ART/$1-input.txt"
}

# run_case <version> <take-name> <script> <last-turn>
run_case() {
  local v=$1 name=$2 script=$3 last=$4
  put_script "$script"
  adb uninstall $PKG >/dev/null 2>&1 || true
  adb install -r "apk/$v.apk" || { log "INSTALL FAILED $v"; return 1; }
  adb shell pm grant $PKG android.permission.RECORD_AUDIO || true
  adb shell appops set $PKG RECORD_AUDIO allow || true
  start_app
  open_reader || true
  adb logcat -c >/dev/null 2>&1 || true
  start_tasmee "$name"
  shot "$name-start"
  local t=1
  while [ "$t" -lt "$last" ]; do wait_turn "$t" 45 || true; t=$((t+1)); done
  if wait_correction 60; then sleep 2; else wait_turn "$last" 45 || true; sleep 3; fi
  shot "$name"
  dumpxml "$name"
  logs "$name"
  tap "إيقاف التسميع" || true
  sleep 3
  shot "$name-stopped"
}

echo "== install stand-in recogniser =="
adb shell settings put global package_verifier_enable 0 || true
adb shell settings put global verifier_verify_adb_installs 0 || true
adb shell settings put secure package_verifier_user_consent -1 || true
adb install -r fake-recognizer.apk || log "FAKE RECOGNIZER INSTALL FAILED"
adb shell settings put secure voice_recognition_service com.tarteelak.fakerecognizer/.FakeRecognitionService
adb shell pm grant com.tarteelak.fakerecognizer android.permission.RECORD_AUDIO || true
adb shell appops set com.tarteelak.fakerecognizer RECORD_AUDIO allow || true
for s in window_animation_scale transition_animation_scale animator_duration_scale; do adb shell settings put global $s 0 || true; done

# Take 1: the same words in all three builds. Basmala, then three unmatched words where ayah 2's first word is due.
TAKE_WRONG="بسم الله الرحمن الرحيم|4000;كتاب قلم ورقة|9000"
for v in 1.0.8 1.0.9 1.0.10; do
  echo "== wrong word on $v =="
  run_case "$v" "wrong-word-$v" "$TAKE_WRONG" 2
done

# Take 2, what a real recogniser adds: a recoverable error (ERROR_NO_MATCH) that restarts the provider segment,
# the same ayah fed again after that restart, then the wrong words.
TAKE_REAL="بسم الله الرحمن الرحيم|4000;الحمد لله رب العالمين|6000;ERR|7;الحمد لله رب العالمين|6000;كتاب قلم ورقة|9000"
for v in 1.0.8 1.0.10; do
  echo "== restart and repeat on $v =="
  run_case "$v" "restart-$v" "$TAKE_REAL" 5
done

adb logcat -d > "$ART/logcat-all.txt" 2>&1 || true
log "done"

# trigger
