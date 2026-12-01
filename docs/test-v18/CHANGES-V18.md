# Test build v18 (tafsir15, vc18). Not approved, not released.

Built 2026-12-01 on the owner's request after the viral-load study (Telegram 45179240, 45282318, 45296844). This is a separate test version. approved-011 is untouched.

## Identity
- Package com.tarteelak.quran, versionCode 18, versionName 0.1.0-v25.61-v06-tafsir15-original-api-audio-reclone-private
- Cert SHA-256 9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958 (same key as approved-011, installs over it)
- APK sha256 81ba34a26278479f03cd3a19ff6b7e4491972619f09d86e6a01d69aa2ff3bc94, 16,446,898 bytes
- UNTESTED ON A PHONE.

## What changed against approved-011
1. Ayah audio no longer asks Quran Foundation where the file is. Each reciter's ayah files sit at a fixed directory plus SSSAAA.mp3 (checked live for all 12 reciters on 2026-12-01), so the app builds the URL itself: zero API calls to play an ayah. This removes the per-ayah metadata request that would have collapsed under a viral load.
2. Quran Foundation stays as the automatic fallback. If a direct file fails to play, the player resolves that ayah through the API once (QuranComAudio.resolveViaApi) and plays it, with no user action. A second failure shows "الصوت غير متاح الآن. تحقق من الإنترنت وحاول مجددًا."
3. 429/503 on the API is now retried with Retry-After (up to two retries, capped at 20 s) instead of failing the play.
4. The word pack is no longer downloaded automatically. New setting in Settings > Download settings: "تنزيل صوت الكلمات تلقائيًا في الخلفية", default off. The manual per-surah and whole-pack buttons are unchanged.
5. First launch only: a dialog advises the word pack (about 4 GB) and explains the benefit (faster correction on slow internet, works offline), with "اذهب إلى إعدادات التنزيل" opening Settings > Download settings scrolled to the word section, and "لاحقًا". Shown once, tracked in the pref quran_first_run/word_pack_prompt_done.

## Not done, and why
- Word timings still come from the API per surah (one call per surah for non-Husary reciters). Serving them as static files from the owner's host needs a Content Sync build of the recitation records on the backend; building that pack from regular API responses is what the Developer Terms forbid. Needs the QF Content Sync credentials in the private repo's workflow.
- No proxy or cache tier in front of QF audio. The terms allow a server copy for at most one week, and a Worker at viral scale costs more than it saves.

## Evidence behind the change
- Viral-load study reported to main 2026-12-01 18:26: metadata call per ayah, word pack 3.75 GB/77,430 files auto-downloaded per device, APK on a private GitHub repo, Pages static assets free and unlimited, Workers free 100k/day.
