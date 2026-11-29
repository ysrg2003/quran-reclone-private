# Changelog v25.16 - v25.23

All versions below are UNTESTED ON A PHONE unless a unit test is named. Every APK is signed with the release cert
(SHA-256 e4c456fc66939c6325619cd5013bd599fbf0da679c9a73fbdc18f769fec9ff5e). Tags: apk-v25.16 ... apk-v25.23.

- v25.16 (b945926): word audio file name is built from the word's position. The official API audio numbering is shifted after waqf signs (27,963 of 77,429 words), so the last word of a shifted ayah 404'd. Confirmed with Whisper ASR on 4:70 and 2:111. words_v2 pack added. 7 ayahs whose word counts differ from the API keep the API path.
- v25.17 (ac8f3d5): actions circle placed from window coordinates. Did not fix the circle (misdiagnosis).
- v25.18 (179c32d): real circle fix: circle laid out LTR (RTL child placement pushed it off-screen). Selection tint no longer hides the green/red marks. Word-audio failure falls back to the ayah clip and logs the reason.
- v25.19 (fc00ef5): word clip URL built locally (no API call at play time), 5s/8s timeouts, 6s prepare watchdog, then ayah-clip fallback.
- v25.20 (a55507f): words_v2 pack auto-downloads on every start when incomplete (Wi-Fi-only respected, needs 6 GB free, about 4.4 GB). Old size markers reset once.
- v25.21 (0afdb65): LOCALE-DIGIT FIX. String.format("%03d") on an Arabic (Egypt) phone produced Arabic-Indic digits in word-clip URLs: the root cause of the word-clip failure since v25.16. Now Locale.ROOT. Proven by a JVM test under ar-EG.
- v25.22 (55a7bbd): audit. Locale.ROOT for all audio pack file names plus a one-time migration of Arabic-digit names already on a device. Selection-marks logic extracted and unit-tested (SelectionMarksTest). Basmala rule test (BasmalaRuleTest: none before Al-Fatiha and At-Tawbah). Line-fit cache now precomputes all pages at app start from the saved width. Full unit suite green.
- v25.23 (9bc3172): bars return automatically when an action ends or is stopped. Tap anywhere during an action toggles the bars (standing user decision: stays a toggle).

## Known limits
- Nothing here was run on a phone. UI items (circle position, bars, tint marks) are verified by code reading and, where noted, unit tests only.
- First-ever launch has no saved width, so the line-fit precompute starts after the first measured line.
- Queue basmala insertion and bar behaviour have no automated UI test.

## v25.24
- Muqattaat tip card now shows only when the shown page really contains disjoined letters (not Al-Fatiha or other pages). UI change, untested on a phone.
- Bars: no code change. Return automatically on action end/stop (v25.23); tap during an action toggles by current state (visible -> hides, hidden -> shows), user decisions 31602851 and 33807607.
- Ayah numbers: existing test AyahMarkerDigitsTest asserts all 6236 ayah markers exist in the bundled layout with correct digits. Not checked on a phone.

## v25.25 (all untested on a phone)
- One-time preparation: while the line-fit cache for the current width/density/font scale is not ready, a progress screen shows ("preparing the pages for your screen, one time only") and all pages are fitted and cached on disk. Later launches reuse it. Lines are kept invisible for at most one frame (400 ms safety) until their own fit is applied, so the first page does not snap.
- Short lines (user option b): the 8 short lines (p528 l9, p602 l15, p603 l10, p603 l15, p604 l4, l9, l14, l15) are stretched to full width by widening spaces. Switch: LineFitCache.FORCE_STRETCH_SHORT_LINES (false = old behaviour).
- Bars bug (user 33827275): taps on title/footer/margins did nothing while a selection was held during an action; auto-hide ran only for circle-started actions; bars came back on a brief busy flicker. Now any action start hides the bars, they return after 700 ms of idle, and a tap anywhere during an action toggles by current state. Unit tests: BarsPolicyTest (toggle logic, stretch maths).
