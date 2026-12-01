# v20 (tafsir17, versionCode 20) - test build, untested on a phone

Base: v19 (tag tarteelak-v19). Same package and signing key.

## Changes vs v19
- Start dialog (word-pack tip): added "if the internet is fast and good there is no need to download it" and a guidance paragraph: put the phone on silent during recitation, because the app opens and closes the microphone repeatedly and the on/off sounds are annoying.
- Icon wording (About and CREDITS.md): the icon is not restricted to the app; it may be changed and reused; it is sadaqah jariyah like the app and the repository.
- Package id changed from com.tarteelak.quran to com.tarteelak (same signing key). This installs as a separate app and does not update v19; settings and downloads do not carry over. File provider and startup authorities follow the id (com.tarteelak.exports, checked in the built manifest).
- Settings: a leftover reader message (for example "أُلغي تحديد الآيات.") no longer follows the user into the settings screen. The text was the global notice shown at the bottom of every settings section; it is cleared when settings open.
