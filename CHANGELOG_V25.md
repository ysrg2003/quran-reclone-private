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

## v25.26 (all untested on a phone)
- Prep screen on every page (user 33923125): the "full pass needed" check used the exact measured width as part of the key, so any pixel difference re-ran the pass and its progress screen. Now a persisted ready flag (config + width, tolerance 2% / 6 px) decides; the progress screen shows only on the very first launch, later config changes refit silently. Test: PrepGateTest. Root cause is inferred from code (not reproduced); the app now logs "LineFit full pass needed" with the widths.
- Short lines: option (a) restored (FORCE_STRETCH_SHORT_LINES=false). New flag CENTER_SHORT_LINES=true centers the lines the fit cannot fill (the 8 short ones); set false for the old look.
- Stop button hid all ayahs (user 33939524/33950678): tasmee start sets hidden=true and stop never cleared it. The Reading tab's stop now reveals the text (stopListening(revealText=true)), and the page scrolls back to the top so the surah header is not clipped. Test: StopRevealTest. Hifz-tab stop is unchanged.
- Masks over more than the selected ayah (user 33948541): lines were masked by searching each word with indexOf over the whole line, so words of ayah 3 ("الذين", "يؤمنون") also matched inside ayah 4 on the same line (p2 line 6). New lineWordSpans cuts the line by its ayah markers and aligns tokens to the ayah's own words. Test: LineWordSpansTest. A scan of the bundled data: 3 of ~13,300 line segments cannot be aligned (they stay unmasked) and 12 are ambiguous (first match used).

## v25.27 (user 34058785): page fitting reverted to the v25.14 behaviour
- WordReferenceLineView fit block restored exactly from apk-v25.14 (runtime width-adaptive fit: boost, sx 0.92..1.12, font shrink, word-space widening up to total 1.8, right-anchored, no centering, no alpha gate, no cache).
- Removed: LineFitCache (cache, prep/progress screen, short-line centering flag, stretch flag), prep overlay in ImmersiveReader, warmFromSaved in QuranViewModel, PrepGateTest and the fit tests.
- Kept (not layout): exact word masks (lineWordSpans), selection tint around marks, stop-reveal, bars policy, tap handling, circle placement, audio fixes.
- Untested on a phone.

## v25.28 (user 34131536, 34135760): no per-page snap, same v25.14 layout
- Root cause of "loads every page": in v25.14 each line view started with unfitted values (font 1, stretch 1, no spacing) and only got its fit after the first layout pass, so every page open (and every return to a page) drew unfitted then snapped.
- Fix: the exact v25.14 formula (FitMemo.compute) now runs before the first frame (text measured synchronously once per line, result memoised in memory per width/density/font scale/text scale). No prep screen, no alpha gate, no centering, no stretch flag, no disk cache. onTextLayout still applies the same v25.14 values.
- Audit vs apk-v25.14: no asset/data/layout JSON changed; no leftover LineFitCache, prep, centering, stretch, alpha-gate code anywhere in app/src.
- Untested on a phone.

## v25.29 (user 34213827): fitting baseline = v25.15
- WordReferenceLineView fit block and LineFitCache.kt restored byte-identical from apk-v25.15 (cache lookup for initial values, background precompute, no prep screen, no alpha gate, no centering, no stretch flag). Replaces the v25.28 memo.
- Removed: FitMemo (v25.28). v25.15 itself has no warm-up call, no prep overlay.
- Kept: masks, selection tint, stop reveal, audio, bars, muqattaat, circle fixes.
- Untested on a phone.

## v25.30 (user 34365837): v25.15 fit + one-time prep gate, cache key fixed
- Fit block unchanged from v25.15 (plus one Log.w "LineFit visible correction" line when a cached fit has to be corrected on screen).
- Likely causes of page-by-page loading in v25.29 (from code reading, not seen on a device): (1) the cache key had the exact line width, so a few px of jitter between lines started new key/pass and missed the lookup; (2) v25.25-era disk files used the same key (fit1) with stretched short-line values. Fixes: tolerance of 2% (min 6 px) from v25.26 needsPrep, only one pass at a time, ALGO fit1 -> fit2.
- First-launch-only progress screen (persisted flag gate2Done), reader covered until all pages are cached; warm start from saved width.
- No stretch, no centering (CENTER_SHORT_LINES=false), no alpha gate.
- Untested on a phone.

## v25.31 (user 34522796, 34530625): fit computed once ever, one saved table read once, no per-page work
- Real reasons v25.30 still loaded per page (from code reading, not seen on a device): (1) every line's onTextLayout recomputed its own fit from its measured layout and overwrote the table (put), and applied it when it differed by >1.2% from the cached value. The "natural" width was derived by dividing the laid-out ink by the font multiplier, which is not exactly linear, so lines were visibly corrected page by page even with a cache; (2) the table was built with Android Paint.measureText, a different measurer from Compose's, so cached and live values differed; (3) cache key with exact width (jitter) and stale v25.25 files with the same key.
- Fix: LineFitCache rewritten: one pass measures all ayah lines with Compose's own TextMeasurer (same font/size/text as the view), same v25.15 formula, saves ONE file (linefit3.txt); later launches read it once into memory. Lines are invisible until the table is ready; a line with a table value is never recomputed or corrected. Width tolerance 2% (min 6 px); one pass at a time. Prep screen only while the pass runs (first run, or real config change). No stretch, no centering.
- Untested on a phone.

## v25.32 (user 34742415): no prep screen, pass keyed per page scale, pages never hidden
- Root cause of the pass restarting per page: MainActivity computes a PER-PAGE scale (effectiveScale = fit * textScale, where fit comes from that page's widest lines). The v25.31 table/config key used that per-page scale, so each page looked like a "config change", restarted the pass and showed the screen. Also the table values were valid for only one page's scale.
- Fix: key is (density, font scale, USER text scale, width +-2%), constant across pages. The pass now replicates the per-page scale for every page (same formula as MainActivity) and stores values per (page, line). One pass, one saved file (fit4).
- Prep/progress overlay removed completely. No alpha gate: lines show with the live v25.14 fit until the table exists; a shown line is never re-fitted when the table arrives; newly shown lines take table values.
- Untested on a phone.

## v25.33 (user 34814011, 34820379, 34824511): final fit before first frame; launch-time pass independent of entry path
- Why v25.32 showed a post-draw fit: lines started unfitted (font 1, stretch 1) and the table was only a hint; when the table missed (pass not finished, pass started only from a rendered line's layout, so never from the Juz tab, or a key mismatch) the line fitted itself AFTER drawing.
- Fix: each line is fitted BEFORE its first frame: BoxWithConstraints gives the width, the table value is used if present, else the natural width is measured right now with Compose's TextMeasurer and the same v25.15 formula, then memoised. onTextLayout no longer changes the fit (fallback only if measuring was impossible).
- Table key = full (width, density, font scale, drawn scale, text); the one-time pass pre-fills the same memory for all pages 3+ and saves one file.
- The pass starts at app launch from the ViewModel (saved width, else screen estimate; first real width corrects it silently), so Juz/surah/search/bookmark/last-position entry makes no difference. All pages render through one composable (MainActivity 2057).
- Debug log per line: "LineFit page=N table=hit|miss(computed before draw)".
- No overlay, no alpha gate. Untested on a phone.

## v25.34 (user 34881175, 34888202): crash fix (A+ then crash on every launch)
- Root cause (code evidence, not a device log): v25.33 wrapped each line in BoxWithConstraints (a SubcomposeLayout). When the text is enlarged (A+ above 1.02) MainActivity lays the page in a Column with IntrinsicSize.Max (sideways mode). Compose throws IllegalStateException for intrinsic measurement of a SubcomposeLayout, so tapping A+ crashed, and because the enlarged scale is persisted, every launch that drew a page crashed again.
- Fix: new parameter preMeasure (MainActivity passes !sideways). BoxWithConstraints only when preMeasure; sideways pages use a plain Box and fit from their own layout, as before v25.28. No scale reset needed: the persisted scale no longer crashes.
- Hardening of the fit file: every read/parse/write in try/catch(Throwable), atomic temp+rename, size and entry caps, NaN/garbage/truncated/empty files are deleted and ignored; a leftover pass marker twice in a row disables the background pass for good; the pass runs under a CoroutineExceptionHandler and any failure disables it; memo map capped; no screen-width estimate pass.
- Tests: FitFileSafetyTest (empty, truncated, garbage, NaN, bad header, marker rules, round trip), NoSubcomposeInIntrinsicTest.
- Untested on a phone.

## v25.34-B (user 35269019, 35271826): independent app build of the v25.34 code
- Same code as v25.34. Build-time only: applicationId suffix `.apiaudioreclone.b` (env RECLONE_ID_SUFFIX), launcher label "Quran Memorization Online B" (env RECLONE_APP_LABEL, manifest placeholder), signed with a NEW key (keys/reclone-new.jks, alias reclone; never in the repo). Script: /downloads/qs/build-b.sh.
- Default build (no env) is unchanged: old id, old label, old key.
- FileProvider authority is ${applicationId}.exports, so it follows the new id. No API keys in the code are bound to the package or cert.
- Untested on a phone.

## v25.35 (on top of approved-v01; fit spec unchanged)
- Enlarged text (A+): the page width is now fixed up front (widest line at the drawn scale) instead of IntrinsicSize.Max. The old intrinsic width depended on each line's own fit, which depended on its width, so lines re-fitted on every layout (shaking). Lines now get their final fit before the first frame, like unzoomed pages.
- Any non-default text scale (A+ and A-) no longer starts a whole-Quran background pass per zoom step (it ran after each button press and competed with the UI). Lines are fitted synchronously and memoised.
- Untested on a phone.

## v25.36
- One-time reset of the saved text scale to the default 1.0 (flag textScaleResetV36). The Reading screen has no scale of its own: it uses the one saved setting, whose default is 1.0. A leftover value from zoom testing made it larger. A-/A+ work as before afterwards. Fit unchanged. Untested on a phone.

## v25.37
- 12dp margin on the left and right (reader and page card), text block centered.
- All lines centered (text align center, stretch anchored at the centre). Pages 1-2 unchanged.
- Short lines (natural width under 80% of the row, i.e. total stretch needed above 1.25): natural size and spacing, no stretch, centered. Lines needing up to 1.25 still fit the row as before (sx up to 1.12 plus spacing). Before, lines needing up to 1.8 were stretched with extra spacing.
- Saved fit table invalidated (cfg fit5, key prefix v5), rebuilt silently once. Untested on a phone.

## v25.38
- Page frame: thin double border (gold outer 1.5dp, green inner 1dp) around the text block of pages 3+, drawn inside the 12dp margin with 3dp/5dp insets. Lines are measured inside the frame, so fit is unchanged. Pages 1-2 keep their own border. Untested on a phone.

## v25.39
- = v25.36 code plus ONLY the page frame (double thin border, gold 1.5dp outside and green 1dp inside, pages 3+). The 12dp margin change, centering of all lines and the short-line cap of v25.37 are reverted. Lines are measured inside the frame, fit logic unchanged. Untested on a phone.

## v25.40 (on v25.39)
- Containment: each line is measured again at its FINAL font size before its first frame; if its drawn ink would exceed the inner width of the frame (minus 2 px) only its horizontal stretch is reduced. Applies to table values too (the pass clears the verified set). New test LineContainmentTest.
- Short lines only (natural width under 80% of the row, SHORT_TOTAL 1.25): natural size and spacing, no stretch, centered. All other lines exactly as v25.39 (right-aligned, fit as before; extra spacing now applies up to the short threshold instead of 1.8).
- Fit table invalidated (cfg fit5, key prefix v5), rebuilt silently once. Untested on a phone.

## v25.40-C
- Same code as v25.40, built as an independent app C: package com.example.quranoffline.apiaudioreclone.c, label "Quran Memorization Online C", NEW signing key (not in the repo). Fresh app data: nothing from B or the old apps carries over. Untested on a phone.

## v25.41 (app C)
- Every line is justified to the frame as in v25.39 (stretch, spacing, fit), with the containment check kept.
- Centered, natural size, no stretch: ONLY an explicit list of six lines from the user's mushaf photos, keyed by ayah (LineFitCache.CENTERED_LINE_AYAHS): Quraysh 106:4 (page 602 line 5), Al-Kawthar 108:3 (602:15), An-Nasr 110:3 (603:10), Al-Falaq 113:5 (604:9), An-Nas 114:5 (604:14) and 114:6 (604:15). Replaces the "<5 words at the end of a surah" heuristic.
- Fit table invalidated (fit6, key v6), rebuilt silently once. Untested on a phone.
- v25.42-C: frame on pages 1-2; landscape page uses portrait reading width centered (no scroll at scale 1.0); unit suite passes; untested on phone.
- v25.43-C: landscape uses full screen width, lines justified across it, no sideways scroll in landscape; untested on phone.
- v25.44-C: bottom-bar mic range sheet (tasmee range) hides only the range's ayahs, rest of page stays visible; unit suite passes; untested on phone.
- v25.45-C: landscape page scale 1 (line fit/boost only, no page fit x boost), bottom-bar mic sheet = page / whole surah / Quran from page start / custom for the current page, stop clears selection and stops action; unit suite passes; untested on phone.
- v25.46-C: landscape page scale back to page fit (opening pages 0.92 of it), fit shrink no longer overflows the row (fit7), 113:5 centered by the ayah that ends the line (phone uses quran.com layout), selection clears when tasmee range completes; unit suite passes; untested on phone.
- v25.47-C: opening pages fill width in landscape (fit cap 4), centred short lines sized like neighbours and contained, nothing stays hidden after tasmee range ends; unit suite passes; untested on phone.
- v25.48-C: tasmee marks (green/red, transcript) and tasmee-mode view dropped at end of range and on stop in Reading screen; unit suite passes; untested on phone.
- v25.49-C: page 2 (first Al-Baqara page) bundled line data re-broken to match the printed mushaf (6 lines, last line 'هدى من ربهم ... المفلحون ٥'); data fix in word_reference_layout.json + preview json; test Page2PrintLinesTest; untested on phone.
- v25.50-C: very short justified lines (Baqarah p1 line 3) stretched to full row by word spacing (removed the 1.8 cap in fitFor); landscape keeps 2.5% margin so signs/numbers stay inside the frame; fit cache fit8/v8; tests ShortLineJustifyTest; untested on phone.
- v25.51-C: ROOT CAUSE of unstretched Baqarah p1 line 3: pages 1-2 were drawn with centered=(page<=2) (natural size, centred, no fit). Now justified like all pages; landscape opening-page special scale removed; versionName 0.1.0-v25.51 (visible in Android app info); test OpeningPageJustifyTest; untested on phone.
- v25.52-C: Al-Fatiha page 1 line breaks match the user's print (7 lines, number after its ayah: bismillah ١ / الحمد.. ٢ الرحمن / الرحيم ٣ مالك.. ٤ / إياك.. ٥ / اهدنا.. ٦ صراط / الذين.. المغضوب / عليهم.. ٧); page 2 already matched; tests Page2PrintLinesTest Fatiha; untested on phone.
- v25.53-C: centred set is now 8 lines: previous 6 + Fatiha 1:1 (first line) and 1:7 (last line) (user 38420579/38423534); everything else justified; versionName 0.1.0-v25.53; tests updated (LineContainmentTest); untested on phone.
- v25.54-C: app opens on the Surahs tab; standalone memorization/tasmee tab (tab 0, MemorizationScreen call) removed from the tab row and navigation; default tab order 1,2,3,4,6 (old saved orders reset); Reading screen untouched; versionName 0.1.0-v25.54; tests updated (TabOrderDefaultTest, AppearanceTest); untested on phone.
- v25.55-C: removed the unused old MemorizationScreen code and 7 unused helper composables (-4 KB APK, R8 is off so dead code was shipped); fixed the flash when opening a surah: tab 4 drew the Scaffold with the old reader page until the LaunchedEffect turned immersive on, now the full-screen reader draws at once; tests NoReaderFlashTest; untested on phone.
v25.56 (C): reminder channel with explicit default sound; swipe-at-edge tracker; auto-save last read page; history adds records (no overwrite); export split hifz/read/errors. Untested on a phone.
v25.57 (C): reminder channel s57 + direct-play safety net + channel status; history rows setting (default 4) + show-all; full-history export; backup v5 includes marks, restore added. Untested on a phone.
v25.58 (C): history is a RETENTION cap N (default 4, stepper): marks per kind and sessions per group trimmed on next save only; data-dropping rule. Untested on a phone.
v25.59 (C): corrected words grouped by surah, tap a surah to see its words; N surahs kept (default 4, stepper), older surahs dropped on next record. Untested on a phone.
v25.60 (C): corrected-word store merge made pure and guaranteed to keep just-recorded words; newest surah starts open; regression tests. Untested on a phone.
v25.61 (C): muqatta'at letter-by-letter recognition (stop on the expected letter, restart for the next), bare letter or spoken name both correct; madd deferred. Untested on a phone.
v25.62: muqatta'at per-letter fix. Tracker held letters were committed, so next letter's suffix did not combine with pending prefix -> false correction/ayah restart. Now held letters are not committed. New LetterRestartSequenceTest (3 of 4 fail on old tracker). Untested on a phone.
v25.63: real cause of muqatta'at 2nd letter dropped: ViewModel feeds tracker only providerText; per-letter finals carried just the newest letter, so tracker never saw letters together. Session now sends accumulated spelled phrase (LetterSpelling). Added on-screen letter log (notice, 'حروف:'). LetterVmPathTest replays real path. Untested on a phone.
v25.64: letter mode: restart delay 120->20ms, back-to-back letters accepted greedily (140ms grace before cancel). Dagger alif + bare waw (ٱلصَّلَٰوةَ) now matches spoken alif (الصلاة) for the whole class; waqf ta marbuta/ha tested. Untested on a phone.
v25.65: waqf ta marbuta->ha was missing in the real matcher path (PronunciationSpeechMatcher), fixed; letter mode stays on after correction/resume (awaitingResume); no double restart; version shown in settings. Untested on a phone.
v25.65-D: identical code (d18f68f), new id .apiaudioreclone.d, new key. Untested on a phone.
