# Approved version 04 (النسخة المعتمدة رقم 04)

Approved by the user (Telegram 38613360, relayed by the main agent) after he ran app C v25.55 on his phone and said "ممتاز احسنت". Approved versions 01, 02 and 03 are unchanged (tags `approved-v01`, `approved-v02`, `approved-v03`). Anything he did not see on his phone is untested on a phone.

## What it is
- Source: this tag, `approved-v04`, the app source of tag `apk-v25.55-C` (54d9bff06b066b9f86f563255f9c59f4267b42b0) plus this docs folder.
- APK (release asset): `quran-reclone-C-v25.55-private.apk`, package `com.example.quranoffline.apiaudioreclone.c`, label "Quran Memorization Online C", versionName 0.1.0-v25.55.
- APK SHA-256: 43fb2853d4f7b27dee807bd42f848c370ef9b7a313198b4deb7cb64696e28713
- Signing cert SHA-256: D3:40:25:B8:CF:2A:58:CC:5E:7C:AE:47:01:16:2C:98:6F:7E:50:9F:7C:FF:12:95:0D:AC:BC:7F:FC:AD:C9:42
- Not in the repo or the release: the signing keystore and its password (owner's Drive backup only). To build with your own key see BUILD_WITH_NEW_KEY.md.

## Settings and properties (spec)
- Everything in approved-v03 (docs/approved-v03/APPROVED_V03.md) still holds: 8 centered lines (106:4, 108:3, 110:3, 113:5, 114:5, 114:6, 1:1, 1:7, matched by the ayah that ends the line), all other lines justified on all pages, pages 1-2 break like the print, double frame, landscape full width with a 2.5% margin (fit cache `fit8`, key `v8`), tasmee and mic sheet rules.
- Tabs: Surahs, Juz, History, Reading, Khatmas (default order ids 1, 2, 3, 4, 6). The app opens on Surahs. There is no standalone memorization/tasmee tab; memorization and tasmee live in the Reading screen (mic sheet). A saved tab order that still contains the old tab 0 resets to the default.
- Opening any surah, juz or mark goes straight to the full-screen reader (tab 4). The tab Scaffold is not drawn for tab 4, so no old screen flashes first.
- The old MemorizationScreen code is deleted. R8 minify is off in this private build (isMinifyEnabled=false), so code that exists is shipped.
- Phone locale note: use Locale.ROOT in String.format for URLs and file names. Never use BoxWithConstraints inside an IntrinsicSize.Max column.
