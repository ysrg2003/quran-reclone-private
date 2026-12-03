#!/usr/bin/env bash
# Drives the released 1.0.10 APK inside the emulator and captures real states.
# Every step logs TAPPED / NOT FOUND and saves the UI tree, so a failed step is
# visible in the artifacts instead of silently producing a wrong screenshot.
set -u

PKG=com.tarteelak
ACT=com.example.quranoffline.MainActivity
APK=apk/Tarteelak-1.0.10.apk
ART=artifacts
TAKE=audio/tasmee-take.wav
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
for node in root.iter('node'):
    blob = (node.get('text') or '') + ' ' + (node.get('content-desc') or '')
    if label in blob:
        nums = re.findall(r'-?\d+', node.get('bounds') or '')
        if len(nums) == 4:
            x = (int(nums[0]) + int(nums[2])) // 2
            y = (int(nums[1]) + int(nums[3])) // 2
            subprocess.run(['adb', 'shell', 'input', 'tap', str(x), str(y)], check=False)
            print('TAPPED', label, x, y); sys.exit(0)
print('NOT FOUND', label); sys.exit(1)
PY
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

# ---------------------------------------------------------------- probe
echo "== probe: what this image can actually do =="
{
  echo "sdk=$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
  echo "fingerprint=$(adb shell getprop ro.build.fingerprint | tr -d '\r')"
  echo "product=$(adb shell getprop ro.product.name | tr -d '\r')"
  echo "--- packages matching speech/recognition/google app ---"
  adb shell pm list packages | grep -Ei 'quicksearchbox|speech|recognition|tts|google' | sort
  echo "--- recognition services ---"
  adb shell cmd package query-services -a android.speech.RecognitionService 2>&1 | head -40
  echo "--- dumpsys package recognition ---"
  adb shell dumpsys package r 2>/dev/null | grep -i -B2 -A6 'RecognitionService' | head -60
  echo "--- audio input devices in the guest ---"
  adb shell dumpsys media.audio_policy 2>/dev/null | grep -i -E 'input|mic|source' | head -40
  echo "--- pulse on the host ---"
  pactl info 2>&1 | head -20
  pactl list short sources 2>&1
} > "$ART/00-probe.txt" 2>&1
cat "$ART/00-probe.txt"

RECOG_COUNT=$(adb shell cmd package query-services -a android.speech.RecognitionService 2>/dev/null | grep -c 'RecognitionService' || true)
log "PROBE recognition_service_lines=$RECOG_COUNT"
echo "recognition_service_lines=$RECOG_COUNT" >> "$ART/00-probe.txt"

# ---------------------------------------------------------------- install
echo "== install =="
adb install -r "$APK" || { echo "INSTALL FAILED"; adb logcat -d > "$ART/logcat.txt"; exit 1; }
adb shell pm grant $PKG android.permission.RECORD_AUDIO || true
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
for s in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb shell settings put global $s 0 || true
done
adb shell am force-stop $PKG || true

# ---------------------------------------------------------------- video starts at the icon
echo "== one continuous recording, starting at the app icon =="
adb shell input keyevent 3 || true
sleep 3
shot 00-launcher-app-icon
dumpxml 00-launcher-app-icon
adb shell screenrecord --time-limit 170 --bit-rate 6000000 --size 720x1560 /sdcard/tour.mp4 &
REC=$!
VIDEO_T0=$(date +%s.%N)
sleep 2
adb shell am start -W -n $PKG/$ACT || true

echo "== first launch: setup screen and its one-time line =="
sleep 4
shot 01-first-launch
sleep 5
shot 02-setup-line
dumpxml 02-setup-line
sleep 8
shot 03-setup-progress
sleep 14
shot 04-home
dumpxml 04-home
texts

# ---------------------------------------------------------------- reader
echo "== reader on Al-Fatiha =="
tap "الفاتحة" || true
sleep 7
shot 05-reader-fatiha
dumpxml 05-reader-fatiha

echo "== reciter audio playing =="
tap "تشغيل القراءة" || true
sleep 6
shot 06-reciter-playing
dumpxml 06-reciter-playing
tap "إيقاف القراءة" || true
sleep 3

# ---------------------------------------------------------------- tasmee with real audio
echo "== tasmee: start the session on page 1 =="
adb logcat -c || true
tap "بدء التسميع" || true
sleep 4
shot 07-tasmee-scope-sheet
dumpxml 07-tasmee-scope-sheet
tap "تسميع الصفحة" || true
sleep 5
shot 08-tasmee-session-start
dumpxml 08-tasmee-session-start
texts

echo "== tasmee: play the take into the virtual microphone =="
{
  echo "--- pulse sources before playback ---"
  pactl list short sources 2>&1
  echo "--- pulse source outputs (who is recording) ---"
  pactl list short source-outputs 2>&1
} > "$ART/09-pulse-before.txt" 2>&1
cat "$ART/09-pulse-before.txt"

START=$(date +%s)
VIDEO_T1=$(date +%s.%N)
if [ -f "$TAKE" ]; then
  paplay --device=vsink "$TAKE" &
  PLAY=$!
  log "playing $TAKE"
else
  log "TAKE MISSING $TAKE"
  PLAY=""
fi

# Burst of stills across the whole take, plus a pulse snapshot while it plays.
for i in $(seq 1 12); do
  sleep 2
  ELAPSED=$(( $(date +%s) - START ))
  shot "10-tasmee-t${ELAPSED}s"
done
{
  echo "--- pulse source outputs while playing ---"
  pactl list short source-outputs 2>&1
  echo "--- pulse sources while playing ---"
  pactl list short sources 2>&1
} > "$ART/10-pulse-during.txt" 2>&1
cat "$ART/10-pulse-during.txt"
dumpxml 10-tasmee-late
texts
adb logcat -d > "$ART/logcat-tasmee.txt" 2>&1 || true
grep -iE 'SpeechRecognizer|RecognitionService|RecognitionListener|ERROR_|com.tarteelak' "$ART/logcat-tasmee.txt" | tail -80 > "$ART/logcat-tasmee-filtered.txt" 2>&1 || true
cat "$ART/logcat-tasmee-filtered.txt"
[ -n "$PLAY" ] && wait "$PLAY" 2>/dev/null || true

echo "== tasmee: stop the session =="
tap "إيقاف التسميع" || true
sleep 5
shot 11-tasmee-stopped
dumpxml 11-tasmee-stopped
adb shell pkill -INT screenrecord 2>/dev/null || true
sleep 4
kill $REC 2>/dev/null || true
sleep 1
adb pull /sdcard/tour.mp4 "$ART/00-tour-from-app-icon.mp4" >/dev/null 2>&1 || log "screenrecord missing"

# screenrecord never captures sound, so the take that was played into the
# virtual microphone is muxed onto the recording at the offset measured above.
if [ -s "$ART/00-tour-from-app-icon.mp4" ] && [ -f "$TAKE" ]; then
  OFFSET=$(python3 -c "print(round($VIDEO_T1 - $VIDEO_T0, 3))")
  echo "audio starts at ${OFFSET}s into the recording" > "$ART/audio-offset.txt"
  log "muxing audio at offset ${OFFSET}s"
  ffmpeg -v error -y -i "$ART/00-tour-from-app-icon.mp4" -itsoffset "$OFFSET" -i "$TAKE" \
    -map 0:v -map 1:a -c:v copy -c:a aac -b:a 128k "$ART/00-tour-with-sound.mp4" \
    && log "muxed video written" || log "MUX FAILED"
else
  log "no video or no take, nothing to mux"
fi

# ---------------------------------------------------------------- offline behaviour
echo "== tasmee with the connection dropped =="
adb shell svc wifi disable || true
adb shell svc data disable || true
sleep 3
tap "بدء التسميع" || true
sleep 4
tap "تسميع الصفحة" || true
sleep 8
shot 12-tasmee-offline-silent
dumpxml 12-tasmee-offline-silent
texts
adb logcat -d > "$ART/logcat-offline.txt" 2>&1 || true
grep -iE 'لا يوجد اتصال|OFFLINE_NOTICE|SpeechRecognizer|ERROR_' "$ART/logcat-offline.txt" | tail -40 > "$ART/logcat-offline-filtered.txt" 2>&1 || true
cat "$ART/logcat-offline-filtered.txt"
tap "إيقاف التسميع" || true
sleep 3
adb shell svc wifi enable || true
adb shell svc data enable || true
sleep 5

# ---------------------------------------------------------------- tafsir
echo "== tafsir panel under an ayah =="
longpress "بِسْمِ" || true
sleep 3
shot 13-ayah-menu
dumpxml 13-ayah-menu
texts
tap "التفسير" || true
sleep 8
shot 14-tafsir-panel
dumpxml 14-tafsir-panel
texts
adb shell input keyevent 4 || true
sleep 3

# ---------------------------------------------------------------- settings and downloads
echo "== settings and download sizes =="
adb shell input keyevent 4 || true
sleep 3
tap "الإعدادات" || true
sleep 5
shot 15-settings
dumpxml 15-settings
texts
tap "التنزيل" || true
sleep 5
shot 16-downloads
dumpxml 16-downloads
texts
adb shell input swipe 540 1800 540 900 400 || true
sleep 3
shot 17-downloads-scrolled
dumpxml 17-downloads-scrolled
texts

# ---------------------------------------------------------------- closeout
echo "== closeout =="
adb shell am force-stop $PKG || true
adb logcat -d > "$ART/logcat-end.txt" 2>&1 || true
adb shell dumpsys package $PKG | head -40 > "$ART/package.txt" 2>&1 || true
ls -l "$ART"
echo "[drive] done"
