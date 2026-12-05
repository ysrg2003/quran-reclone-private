# approved-018 (Tarteelak 1.0.11 line, versionCode 38, online flavour)

Approved by the owner in Telegram on 5 Dec 2026, in his words: "الان اعتمده ك نسخة معتمدة رقم 18 مع الملاحظات والتوثيق".
He tested this exact APK on his phone at 15:18 and confirmed again at 15:19 ("ممتاز يعمل بشكل سليم"). His phone checks are
his; nothing beyond what he reported is claimed here.

## Identity
- Package: com.example.quranoffline.apiaudioreclone (the online flavour of this tree, see app/build.gradle.kts)
- Application label: "Quran Memorization Online"
- versionCode 38, versionName 1.0.11
- Signing cert SHA-256 (public): e4c456fc66939c6325619cd5013bd599fbf0da679c9a73fbdc18f769fec9ff5e
- APK sha256: b1ce31344cf3f85b4560af234e92dd20b345730018f29ec7c200cf5004e6a492 (6,111,906 bytes)
- classes.dex sha256: 076eb34f34616b58b7c7fcf67cb03aef8d6915ac96042daff98270e872b958f4
- Built by CI with the content host URL and key baked in (the key is a repository secret; its value is never printed or
  committed). CI run 47521194536 on app repo main.

Note on identity: this is NOT the same app identity as approved-016. approved-016 was package com.tarteelak, label
"ترتيلك: اقرأ وارتق ورتل", cert 9991c42a..., built locally. This build is the CI online flavour: package
com.example.quranoffline.apiaudioreclone, label "Quran Memorization Online", cert e4c456fc.... The two install side by
side and neither replaces the other. The owner tested and approved this APK as it is.

## Source
- Repo ysrg2003/tarteelak, main, build commit de023f2 (parent 2ccc86e, parent 8379b45).
- 2ccc86e: recitation files host-first for per-word timings and for the per-surah audio list.
- de023f2: single-ayah audio URL host-first.
- Host side: private repo ysrg2003/quran-memorization-online-v2, main 8b51a6c (the sync that publishes the recitation
  files), deployed to https://quran-content.pages.dev.

## What changed in this build
Four app files, no parser changed anywhere:
1. ContentBackend.kt - recitationUrl(reciter, surah) = <host>/recitation/<reciter>/<surah>.json.
2. WordTimingRepository.kt - fetchSurah asks hostSurah first and apiSurah second; both feed one shared parseVerses, so
   the segments parsing is byte-for-byte the code that read the API response before. /verses/by_chapter stays as the net.
3. AudioDownloader.kt - listUrls asks hostUrls first and the API second; same rows, same QuranComAudio.media handling.
   /recitations/<id>/by_chapter stays as the net.
4. QuranComAudio.kt - resolveAyahViaApi asks hostAyahUrl first (the surah file's verses[].audio.url for that ayah) and
   keeps /recitations/<id>/by_ayah as the net.

Host data behind it: /recitation/<reciter>/<surah>.json, one file per reciter and surah, 12 reciters x 114 surahs =
1,368 files, 30,434,947 bytes in total. Each file carries `reciter`, `surah`, `verses[]` with verse_number, verse_key
and audio{url, segments}, and `audio_files[]` with verse_key and url - the two shapes the app already parsed, which is
why no parser had to move. The sync asks for each recitation in its own bootstrap call: several resources of the same
group in one request answer 422.

## What did not move, and why
- Word alignment for the seven ayahs whose word count disagrees (2:181, 8:6, 13:37, 15:7, 27:20, 36:22, 37:130) still
  calls /verses/by_key?words=true. That call returns, per ayah, the ordered words with position, char_type_name,
  audio_url (for example wbw/002_181_001.mp3) and both text_uthmani and text_imlaei, and the code needs the audio path
  and both texts to prove the word identity before using it. The host carries per-word timings but no word text and no
  word audio paths, so this is missing data, not a shape to transform. It stays on the old API as instructed.
- Measured word counts for those ayahs, API vs the host forms file: 2:181 13 vs 14, 8:6 11 vs 11, 13:37 19 vs 20,
  15:7 8 vs 8, 27:20 12 vs 12, 36:22 8 vs 8, 37:130 3 vs 4. For at least 2:181, 13:37 and 37:130 the old call already
  refuses with "Word count differs; refusing guessed alignment", so keeping it there costs nothing: those ayahs play the
  ayah file with the segments highlight, which now comes from the host.

## Verification behind this copy
- Published and live: 12 recitations, 114 surahs each, 6,236 ayahs each, segments on every ayah except 32:24 of
  reciters 8 and 10 where Quran Foundation's own API has none either. Not public: none. Records skipped: 0.
- Diff against api.quran.com, value by value: reciter 6 and reciter 8, all 114 surahs, 6,236 ayahs each - 0 differences
  in segments, 0 in audio URLs, 0 ayahs missing, 0 extra, and the /recitations/<id>/by_chapter audio list identical.
  Spot checks on reciters 1, 3 and 12: 394 ayahs, 0 differences.
- Single-ayah URLs: all 7 mismatch ayahs on reciters 6 and 1, plus 7 sampled ayahs across reciters 6, 1, 3, 12, 11 and
  8 (including 32:24): 21 of 21 identical to /recitations/<id>/by_ayah.
- The host path itself answers: GET https://quran-content.pages.dev/recitation/6/1.json with the access key returns 200
  with 7 verses and segments on all 7.
- Phone: the owner's own test at 15:18 and 15:19 on this APK.
- Unit tests: the sync suite is 9 of 9 in the private repo; the app's JVM suite ran in CI before the release build.

## What is not claimed
- No phone result is claimed beyond the owner's approval and his two messages.
- The host-first path cannot be proven from a phone run: when the host fails the app falls back silently to the API, so a
  clean phone run proves no regression, not which source served. The host path is proven separately by the 200 above and
  by the 6,236-ayah diff.
- Nothing was removed: both api.quran.com calls are still in the code as the net, per the owner's rule that the old
  server is always the fallback.

## Archive note
Approved numbers recorded in this repo: v01 to v06, 010, 011, 012, 013 (1.0.10), 015 and 016 (1.0.11). The owner's number
for this copy is 18; there is no approved-017 record in the repo. Every earlier approved document, tag and published APK
is untouched.

No git tag and no release asset were created for this copy: the standing instruction for this work is not to touch tags
or published APKs. The APK itself is archived outside git at
/downloads/qs/backup/api-migration-2026-12-05/tarteelak-ayah-url-host.apk, and its sha256 is in SHA256SUMS.txt next to
this file. If the owner wants a tag and a release page like 016 has, that is a separate, explicit step.

## Host access control, checked 5 Dec 2026

Quran Foundation's letter of 5 Dec 2026 allows a shared per-app key header provided it is injected at build time, never
committed, rotated if it leaks, and provided the host is never a public mirror. Checked live on that day:

- Without the key every path answers 403: `/meta.json`, `/recitation/6/1.json`, `/forms/1.json`, `/tafsir/16/1.json`,
  `/mushaf/2/1.json`, and also `/`, `/index.html`, `/privacy.html` and `/robots.txt`.
- With the key the same paths answer 200. The key value that the host accepts is present in this build's classes.dex
  (checked by byte presence; the value is never printed or committed).
- The gate is a Cloudflare Pages worker (`quran-content/site/_worker.js`). It enforces when the Pages variable
  `TARTEELAK_ENFORCE` is "1" and compares the request header `x-tarteelak-key` with the Pages secret
  `TARTEELAK_CONTENT_KEY`, which the sync workflow writes from the repository secret.

So the 1,368 recitation files are not readable by anyone who has the URL, and this is not a public mirror.
**`TARTEELAK_ENFORCE` is load-bearing: if it is unset in a deploy, the whole host becomes public.** Never deploy the host
without it set to "1".

## Deliberate difference from Quran Foundation's letter (recorded 5 Dec 2026)

Their letter asks for the recogniser table to be built at build time from a synced `quran_core` copy. This project does
not do that, on purpose:

- `quran_core` carries `text_uthmani` only. The snapshot (31,984,007 bytes, 90,345 records) has no imlaei text, so it
  cannot supply the comparison spelling at all.
- Instead the backend sync writes `forms/<surah>.json` from the Content API's `/quran/verses/imlaei` on the same host and
  token, and the app fetches a surah's file, keeps it locally and refreshes anything older than 7 days.
- The effect their letter is after is met and then some: nothing derived is committed to the repository and nothing
  derived is shipped in the APK. The merge rule that turns their tokens into comparison forms is this app's own code
  (`RecognizerForms.kt`) and is never published as data.
- What was verified when the table left the tree: the generated forms matched the old committed table for all 6,226
  ayahs it contained (0 different, same order) and the generated set has 3 more ayahs the old file lacked (37:130, 60:1,
  71:2). It is identical where comparable, with three additions, not byte-identical as a file.

## Pending for the next copy (NOT in this build)

See PENDING-NEXT-COPY.md next to this file. It lists what is already in the tree but deliberately absent from
approved-018, so the next build carries it and the owner is told before it appears.
