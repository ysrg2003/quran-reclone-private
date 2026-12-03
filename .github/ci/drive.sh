#!/usr/bin/env bash
# Drives the released 1.0.10 APK inside the emulator and captures real states.
# Every step logs TAPPED / NOT FOUND and saves the UI tree, so a failed step is
# visible in the artifacts instead of silently producing a wrong screenshot.
set -u

PKG=com.tarteelak
ACT=com.example.quranoffline.MainActivity
APK=${APK_PATH:-apk/Tarteelak-1.0.11.apk}
ART=artifacts
TAKE=audio/tasmee-take.wav
MODE="${TASMEE_MODE:-live}"
mkdir -p "$ART"
export XDG_RUNTIME_DIR="${XDG_RUNTIME_DIR:-/tmp/pa-runtime}"

log() { echo "[drive] $*"; }

shot() {
  if adb exec-out screencap -p > "$ART/$1.png" 2>/dev/null; then
    log "shot $1 ($(stat -c%s "$ART/$1.png" 2>/dev/null || echo 0) bytes)"
  else
    log "SHOT FAILED $1"
  fi
}

dumpxml() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  if adb pull /sdcard/ui.xml "$ART/$1.xml" >/dev/null 2>&1; then
    log "dump $1"
  else
    log "DUMP FAILED $1"
  fi
}

# has_text <label>: reads the screen and reports whether the label is there,
# without pressing anything.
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

# tap <label>: taps the first node whose text or content description contains it.
# On a miss it prints what is actually on screen, so the log explains itself.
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
# An exact match beats a substring: "فتح" also appears inside "لفتح" in a
# heading, and tapping that heading did nothing for three runs.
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
        subprocess.run(['adb', 'shell', 'input', 'tap', str(x), str(y)], check=False)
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

# A starved emulator sometimes throws "Pixel Launcher isn't responding" over
# everything. It is dismissed before each step so it cannot eat a capture.
dismiss_anr() {
  local tries=0
  while [ $tries -lt 3 ]; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || return 0
    if grep -q "isn.t responding" /tmp/ui.xml 2>/dev/null; then
      log "ANR dialog on screen, dismissing"
      tap "Wait" >/dev/null 2>&1 || true
      sleep 3
      tries=$((tries + 1))
    else
      return 0
    fi
  done
}

# Android's own full-screen tooltip ("Viewing full screen ... Got it") covers
# the reader the first time immersive mode is entered.
dismiss_tooltip() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || return 0
  if grep -q "Got it" /tmp/ui.xml 2>/dev/null; then
    log "full-screen tooltip on screen, dismissing"
    tap "Got it" || true
    sleep 2
  fi
}

# tap_last <label>: like tap, but takes the last match. A bottom sheet repeats
# its first row's text in its own header, so the row is the later node.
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

# press_at <x> <y>: a genuine long press. A zero-length `input swipe` is
# delivered as a tap on this image (it only hides the reader bars), so the press
# is injected as a real DOWN, held, then UP.
# scroll_top: put the page at its very top so the surah banner is not left
# clipped under the reciter bar in a capture.
scroll_top() {
  for i in 1 2 3; do adb shell input swipe 540 900 540 1950 220 >/dev/null 2>&1 || true; sleep 1; done
  sleep 1
  log "page scrolled to top"
}

press_at() {
  adb shell input motionevent DOWN "$1" "$2" >/dev/null 2>&1 || return 1
  sleep 1.3
  adb shell input motionevent UP "$1" "$2" >/dev/null 2>&1 || return 1
  log "pressed $1,$2"
}

# nodes <name>: list every node that accepts a press, with its bounds, so a
# gesture target is read from the tree instead of guessed.
nodes() {
  python3 - "$ART/$1.xml" <<'PYNODES'
import sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1]).getroot()
except Exception as exc:
    print('nodes: unreadable', exc); raise SystemExit(0)
for n in root.iter('node'):
    if n.get('clickable') == 'true' or n.get('long-clickable') == 'true':
        print('NODE %s clk=%s lclk=%s %s text=%r desc=%r' % (
            (n.get('class') or '').split('.')[-1], n.get('clickable'), n.get('long-clickable'),
            n.get('bounds'), (n.get('text') or '')[:30], (n.get('content-desc') or '')[:30]))
PYNODES
}

longpress() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || { log "LONGPRESS: no ui xml"; return 1; }
  python3 - "$1" <<'PY'
import re, subprocess, sys, xml.etree.ElementTree as ET
label = sys.argv[1]
try:
    root = ET.parse('/tmp/ui.xml').getroot()
except Exception as exc:
    print('LP xml unreadable:', exc); sys.exit(1)
for node in root.iter('node'):
    blob = (node.get('text') or '') + ' ' + (node.get('content-desc') or '')
    if label in blob:
        nums = re.findall(r'-?\d+', node.get('bounds') or '')
        if len(nums) == 4:
            x = (int(nums[0]) + int(nums[2])) // 2
            y = (int(nums[1]) + int(nums[3])) // 2
            subprocess.run(['adb', 'shell', 'input', 'swipe', str(x), str(y), str(x), str(y), '900'], check=False)
            print('LONGPRESSED', label, x, y); sys.exit(0)
print('NOT FOUND', label); sys.exit(1)
PY
}

open_reader() {
  # The surah row opens through its own button, not by tapping the title.
  dismiss_anr
  tap "فتح" || tap "سورة الفاتحة" || tap "الفاتحة" || true
  sleep 6
  dismiss_tooltip
  sleep 3
}

start_tasmee() {
  dismiss_tooltip
  # The reader hides its bars after any action; a tap on the page brings them back.
  if ! has_text "بدء التسميع"; then
    log "bars hidden, tapping the page to bring them back"
    adb shell input tap 540 1200 || true
    sleep 3
  fi
  tap "بدء التسميع" || true
  sleep 4
  dumpxml "$1-scope"
  tap_last "تسميع الصفحة" || true
  sleep 6
  # Proof that the session is really live: the mic control flips to stop.
  # This only reads the screen; it must not press anything.
  if has_text "إيقاف التسميع"; then
    log "SESSION LIVE: stop control present"
  else
    log "SESSION NOT LIVE"
  fi
}

mux() { # mux <video-in> <offset-seconds> <video-out>
  if [ -s "$1" ] && [ -f "$TAKE" ]; then
    ffmpeg -v error -y -i "$1" -itsoffset "$2" -i "$TAKE" \
      -map 0:v -map 1:a -c:v copy -c:a aac -b:a 128k "$3" \
      && log "muxed $3 at ${2}s" || log "MUX FAILED $3"
  else
    log "nothing to mux for $3"
  fi
}

# ---------------------------------------------------------------- probe
echo "== probe: what this image can actually do =="
sleep 10
dismiss_anr
{
  echo "sdk=$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
  echo "fingerprint=$(adb shell getprop ro.build.fingerprint | tr -d '\r')"
  echo "--- recognition services ---"
  adb shell cmd package query-services -a android.speech.RecognitionService 2>&1 | grep -E 'name=|packageName=' | head -20
  echo "--- audio input devices in the guest ---"
  adb shell dumpsys media.audio_policy 2>/dev/null | grep -i -E 'Built-In Mic|input device|AUDIO_DEVICE_IN' | head -20
  echo "--- emulator audio flags on this runner ---"
  "$ANDROID_SDK_ROOT/emulator/emulator" -help-all 2>&1 | grep -i -E 'audio|mic' | head -30
  echo "--- pulse on the host ---"
  pactl info 2>&1 | head -12
  pactl list short sources 2>&1
} > "$ART/00-probe.txt" 2>&1
cat "$ART/00-probe.txt"

# ---------------------------------------------------------------- install
echo "== install =="
# A debug-signed install makes Play Protect and the Play Store put their own
# screens over the app (a "No harmful apps found" page and a system-update
# progress card took over a whole capture run). Turn the verifier off, disable
# the store and the setup wizard, and collapse the shade.
adb shell settings put global package_verifier_enable 0 || true
adb shell settings put global verifier_verify_adb_installs 0 || true
adb shell settings put secure package_verifier_user_consent -1 || true
adb shell pm disable-user --user 0 com.android.vending || true
adb shell pm disable-user --user 0 com.google.android.setupwizard || true
adb shell am force-stop com.android.vending || true
adb shell cmd statusbar collapse || true
adb install -r "$APK" || { echo "INSTALL FAILED"; adb logcat -d > "$ART/logcat.txt"; exit 1; }
adb shell cmd statusbar collapse || true
adb shell am force-stop com.android.vending || true
adb shell pm grant $PKG android.permission.RECORD_AUDIO || true
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
for s in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb shell settings put global $s 0 || true
done
adb shell am force-stop $PKG || true
log "recogniser mode=$MODE"

# ---------------------------------------------------------------- video starts at the icon
echo "== one continuous recording, starting at the app icon =="
adb shell input keyevent 3 || true
sleep 2
# The app was just installed, so open the drawer and start from its icon.
adb shell input swipe 540 1900 540 700 300 || true
sleep 3
shot 00-launcher-app-icon
dumpxml 00-launcher-app-icon
adb shell screenrecord --time-limit 170 --bit-rate 6000000 --size 720x1560 /sdcard/tour.mp4 &
REC=$!
VIDEO_T0=$(date +%s.%N)
sleep 2
tap "ترتيلك" || true
sleep 4
if ! adb shell dumpsys window 2>/dev/null | grep -q "mCurrentFocus.*$PKG"; then
  log "icon tap did not open the app, launching it directly"
  adb shell am start -W -n $PKG/$ACT || true
fi

echo "== first launch: setup screen and its one-time line =="
sleep 4
shot 01-first-launch
sleep 5
shot 02-setup-line
dumpxml 02-setup-line
sleep 8
shot 03-setup-progress
sleep 16
shot 04-home
dumpxml 04-home
texts

echo "== dismiss the optional word-pack prompt =="
dismiss_anr
tap "لاحقًا" || true
sleep 3
shot 05-home-clean
dumpxml 05-home-clean
texts

# ---------------------------------------------------------------- reader
echo "== reader on Al-Fatiha =="
open_reader
scroll_top
shot 06-reader-fatiha
dumpxml 06-reader-fatiha
texts

echo "== reciter audio playing =="
tap "تشغيل القراءة" || true
sleep 4
tap "صفحة 1" || true
sleep 6
shot 07-reciter-playing
dumpxml 07-reciter-playing
tap "إيقاف القراءة" || true
sleep 3

# ---------------------------------------------------------------- tasmee, live recogniser
echo "== tasmee: live recogniser fed by the virtual microphone =="
adb logcat -c || true
start_tasmee 08-tasmee-live
shot 09-tasmee-live-start
dumpxml 09-tasmee-live-start
texts

{
  echo "--- pulse sources before playback ---"
  pactl list short sources 2>&1
  echo "--- pulse source outputs (who is recording) ---"
  pactl list short source-outputs 2>&1
} > "$ART/10-pulse-before.txt" 2>&1
cat "$ART/10-pulse-before.txt"

START=$(date +%s)
VIDEO_T1=$(date +%s.%N)
if [ -f "$TAKE" ]; then
  paplay --device=vsink "$TAKE" &
  PLAY=$!
  log "playing $TAKE into the virtual microphone"
else
  log "TAKE MISSING $TAKE"
  PLAY=""
fi

for i in $(seq 1 12); do
  sleep 2
  shot "11-live-t$(( $(date +%s) - START ))s"
done
{
  echo "--- pulse source outputs while playing ---"
  pactl list short source-outputs 2>&1
} > "$ART/11-pulse-during.txt" 2>&1
cat "$ART/11-pulse-during.txt"
dumpxml 11-live-late
texts
adb logcat -d > "$ART/logcat-live.txt" 2>&1 || true
grep -iE 'SpeechRecognizer|RecognitionService|ERROR_|com.tarteelak' "$ART/logcat-live.txt" | tail -60 > "$ART/logcat-live-filtered.txt" 2>&1 || true
cat "$ART/logcat-live-filtered.txt"
[ -n "$PLAY" ] && wait "$PLAY" 2>/dev/null || true

tap "إيقاف التسميع" || true
sleep 4
shot 12-live-stopped
dumpxml 12-live-stopped

adb shell pkill -INT screenrecord 2>/dev/null || true
sleep 4
kill $REC 2>/dev/null || true
sleep 1
adb pull /sdcard/tour.mp4 "$ART/00-tour-from-app-icon.mp4" >/dev/null 2>&1 || log "screenrecord missing"
OFFSET=$(python3 -c "print(round($VIDEO_T1 - $VIDEO_T0, 3))")
echo "audio starts at ${OFFSET}s into 00-tour-from-app-icon.mp4" > "$ART/audio-offset.txt"
mux "$ART/00-tour-from-app-icon.mp4" "$OFFSET" "$ART/00-tour-with-sound.mp4"

# ---------------------------------------------------------------- stand-in recogniser
if { [ "$MODE" = "standin" ] || [ "$MODE" = "both" ]; } && [ -f fake-recognizer.apk ]; then
  echo "== stand-in recogniser: the same states without a live one =="
  adb install -r fake-recognizer.apk || log "FAKE RECOGNIZER INSTALL FAILED"
  adb shell settings put secure voice_recognition_service com.tarteelak.fakerecognizer/.FakeRecognitionService
  log "voice_recognition_service=$(adb shell settings get secure voice_recognition_service | tr -d '\r')"
  # RecognitionService refuses a caller without RECORD_AUDIO, and the check also
  # consults the app-op, so both are set explicitly and read back.
  adb shell pm grant $PKG android.permission.RECORD_AUDIO || log "GRANT FAILED"
  adb shell pm grant com.tarteelak.fakerecognizer android.permission.RECORD_AUDIO || log "STANDIN GRANT FAILED"
  adb shell appops set $PKG RECORD_AUDIO allow || log "APPOP FAILED app"
  adb shell appops set com.tarteelak.fakerecognizer RECORD_AUDIO allow || log "APPOP FAILED standin"
  adb shell dumpsys package com.tarteelak.fakerecognizer | grep -A1 "android.permission.RECORD_AUDIO" | head -3 | tee -a "$ART/record-audio-state.txt"
  adb shell dumpsys package $PKG | grep -A1 "RECORD_AUDIO:" | head -4 | tee -a "$ART/record-audio-state.txt"
  { echo "appop app: $(adb shell appops get $PKG RECORD_AUDIO | tr -d '\r')"; echo "appop standin: $(adb shell appops get com.tarteelak.fakerecognizer RECORD_AUDIO | tr -d '\r')"; } | tee -a "$ART/record-audio-state.txt"

  # Pass 1, stills. No screenrecord here: on this image screencap returns a stale
  # frame while screenrecord is running, which produced identical pictures for
  # every turn. Each still is taken when the stand-in logs that its turn landed,
  # so picture N is tied to turn N and not to a clock.
  adb shell am force-stop $PKG || true
  adb logcat -c || true
  adb shell am start -W -n $PKG/$ACT || true
  sleep 8
  shot 20-standin-home
  open_reader
  shot 21-standin-reader
  dumpxml 21-standin-reader
  start_tasmee 22-standin
  shot 23-standin-session-start
  dumpxml 23-standin-session-start
  texts
  for want in 1 2 3 4 5; do
    landed=no
    for i in $(seq 1 25); do
      if adb logcat -d -s FakeRecognizer:I 2>/dev/null | grep -q "turn=$want "; then landed=yes; break; fi
      sleep 1
    done
    sleep 1
    log "stand-in turn $want landed=$landed"
    shot "24-standin-turn$want"
    dumpxml "24-standin-turn$want"
    texts
  done
  # The error notice is drawn in the bottom bar, and tasmee hides the bars, so
  # the error turn alone leaves nothing on screen. Bring the bars back and read
  # what the app says about the failure.
  adb shell input tap 540 1200 || true
  sleep 2
  shot 24-standin-turn5-bars
  dumpxml 24-standin-turn5-bars
  texts
  dumpxml 24-standin-late
  texts
  adb logcat -d > "$ART/logcat-standin.txt" 2>&1 || true
  grep -iE 'FakeRecognizer|SpeechRecognizer|com.tarteelak' "$ART/logcat-standin.txt" | tail -60 > "$ART/logcat-standin-filtered.txt" 2>&1 || true
  cat "$ART/logcat-standin-filtered.txt"
  tap "إيقاف التسميع" || true
  sleep 4
  shot 25-standin-stopped

  # Pass 2, the same session recorded, for the moving picture. Stills are not
  # taken while this runs.
  adb shell am force-stop $PKG || true
  sleep 2
  adb shell screenrecord --time-limit 100 --bit-rate 6000000 --size 720x1560 /sdcard/standin.mp4 &
  REC2=$!
  VIDEO2_T0=$(date +%s.%N)
  sleep 2
  adb shell am start -W -n $PKG/$ACT || true
  sleep 8
  open_reader
  start_tasmee 26-standin-video-scope
  VIDEO2_T1=$(date +%s.%N)
  sleep 40
  adb shell pkill -INT screenrecord 2>/dev/null || true
  sleep 4
  kill $REC2 2>/dev/null || true
  sleep 1
  adb pull /sdcard/standin.mp4 "$ART/20-standin-tour.mp4" >/dev/null 2>&1 || log "standin recording missing"
  OFFSET2=$(python3 -c "print(round($VIDEO2_T1 - $VIDEO2_T0, 3))")
  echo "audio starts at ${OFFSET2}s into 20-standin-tour.mp4" >> "$ART/audio-offset.txt"
  mux "$ART/20-standin-tour.mp4" "$OFFSET2" "$ART/20-standin-tour-with-sound.mp4"
fi

# ---------------------------------------------------------------- offline behaviour
echo "== tasmee with the connection dropped =="
adb shell svc wifi disable || true
adb shell svc data disable || true
sleep 3
start_tasmee 30-offline
scroll_top
shot 31-offline-silent
dumpxml 31-offline-silent
texts
adb logcat -d > "$ART/logcat-offline.txt" 2>&1 || true
grep -iE 'SpeechRecognizer|ERROR_|لا يوجد اتصال' "$ART/logcat-offline.txt" | tail -40 > "$ART/logcat-offline-filtered.txt" 2>&1 || true
cat "$ART/logcat-offline-filtered.txt"
tap "إيقاف التسميع" || true
sleep 3
adb shell svc wifi enable || true
adb shell svc data enable || true
sleep 5

# ---------------------------------------------------------------- tafsir
echo "== tafsir panel under an ayah =="
# The ayah text carries Quranic diacritics, so labels never match and the ayah
# text nodes are not clickable: the whole reader page is one long-clickable
# view. Read the tree, then press inside the second ayah line.
scroll_top
dumpxml 40-reader-tree
nodes 40-reader-tree
: > "$ART/tafsir-attempt.txt"
press_at 540 900
sleep 3
shot 40-ayah-menu
dumpxml 40-ayah-menu
nodes 40-ayah-menu
if tap "التفسير"; then
  log "TAFSIR opened from the long-press circle"
  echo "long press at 540,900 -> circle -> التفسير" >> "$ART/tafsir-attempt.txt"
else
  log "no circle after the long press; trying a single tap on the same line"
  adb shell input tap 540 900 || true
  sleep 4
  shot 40b-ayah-tap
  dumpxml 40b-ayah-tap
  nodes 40b-ayah-tap
  if tap "التفسير"; then
    log "TAFSIR opened from a single tap"
    echo "single tap at 540,900 -> circle -> التفسير" >> "$ART/tafsir-attempt.txt"
  else
    log "neither gesture opened the panel"
    echo "long press and single tap at 540,900 both failed to open a circle" >> "$ART/tafsir-attempt.txt"
  fi
fi
sleep 8
shot 41-tafsir-panel
dumpxml 41-tafsir-panel
texts
adb shell input keyevent 4 || true
sleep 3

# ---------------------------------------------------------------- grouped ayah tafsir
echo "== tafsir for a grouped ayah (2:48 on page 7) =="
# 2:48 is on page 7, but a page fetch of book 16 returns no entry for it: the API
# groups it with the ayah before. The app asks by_ayah, so this checks at runtime
# that a grouped member still shows its tafsir instead of an empty row.
# Bars are hidden after the panel closed, and the page buttons live in them, so
# each step makes sure the button is on screen before pressing it.
for i in 1 2 3 4 5 6; do
  if ! has_text "الصفحة التالية"; then
    adb shell input tap 540 1200 || true
    sleep 2
  fi
  if tap "الصفحة التالية"; then log "page step $i"; else log "PAGE STEP $i: button not found"; fi
  sleep 2
done
sleep 3
if has_text "صفحة 7"; then log "ON PAGE 7"; else log "NOT ON PAGE 7"; fi
scroll_top
shot 42-page7
dumpxml 42-page7
texts
press_at 540 900
sleep 3
shot 42b-page7-circle
dumpxml 42b-page7-circle
nodes 42b-page7-circle
tap "التفسير" || true
sleep 8
shot 43-grouped-tafsir-top
dumpxml 43-grouped-tafsir-top
texts
for i in 1 2 3 4 5; do adb shell input swipe 540 1800 540 700 300 || true; sleep 1; done
sleep 2
shot 44-grouped-tafsir-bottom
dumpxml 44-grouped-tafsir-bottom
texts
adb shell input keyevent 4 || true
sleep 3

# ---------------------------------------------------------------- settings and downloads
echo "== settings and download sizes =="
# Land on a known screen first: relaunch the app, then open settings from home.
# The old path tapped blind after leaving the reader and captured the launcher drawer.
adb shell am force-stop $PKG || true
sleep 2
adb shell am start -n "$PKG/$ACT" >/dev/null 2>&1 || true
sleep 10
dumpxml 49-home-before-settings
nodes 49-home-before-settings
for label in "الإعدادات" "إعدادات" "الضبط" "المزيد"; do
  if tap "$label"; then log "SETTINGS opened via $label"; break; fi
done
sleep 5
shot 50-settings
dumpxml 50-settings
texts
tap "التنزيل" || true
sleep 5
shot 51-downloads
dumpxml 51-downloads
texts
adb shell input swipe 540 1800 540 900 400 || true
sleep 3
shot 52-downloads-scrolled
dumpxml 52-downloads-scrolled
texts

# ---------------------------------------------------------------- closeout
echo "== closeout =="
adb shell am force-stop $PKG || true
adb logcat -d > "$ART/logcat-end.txt" 2>&1 || true
adb shell dumpsys package $PKG | head -40 > "$ART/package.txt" 2>&1 || true
ls -l "$ART"
echo "[drive] done"
