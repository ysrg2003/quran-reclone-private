# approved-012 (Tarteelak 1.0.9)

Approved by the user in Telegram (relayed by main, 2026-12-02). His designation: this build is an approved release, and the release notes should say that everything works 100%. The number he first named was 011; 011 is already the tafsir14 build (versionCode 17, tag approved-011), so he was told that and confirmed 012 as the number for this build.

Testing: per the owner's testing on his phone, Dec 2, 2026, everything works 100%. That is his report, recorded as he gave it. Nothing beyond what he said is claimed here.

## Identity
- App name: ترتيلك: اقرأ وارتق ورتل
- Package: com.tarteelak
- versionCode 29, versionName 1.0.9
- Signing cert SHA-256 (public): 9991c42af435d983bf1b47a4ff0e95f02fb92d2998e6ba71dae3d8b55b08a958 (alias "reclone")
- APK sha256: a02b18cb7d4ae04275b87f066d7ca1bcc81c3bced7faa0f235953d2cec3ba74a (16,346,822 bytes)
- Installs over the earlier 1.0.x builds: same package and same key.

## Source
- Repo ysrg2003/tarteelak, branch tafsir-v06, commit 3f5a3c6bf10e5afbe7f23920549b454c1802016e.
- Tag tarteelak-v1.0.9. Release: https://github.com/ysrg2003/tarteelak/releases/tag/tarteelak-v1.0.9
- Drive copy: https://drive.google.com/file/d/1pHJHlicu9dYa8h75yqXkUC9qoOqJZ7Cx/view
- Unit suite at build time: 419 tests, 0 failures, 6 skipped.

## What this build contains
The 1.0.x line up to this approval:

- 1.0.4: first-open setup screen with real progress, entrance animation, streamed Basmala.
- 1.0.5: the setup screen can no longer hang, and it is redrawn.
- 1.0.6: the screen covers the local load, the layout download and the line-fit pass, with a 20 s cap and a 25 s watchdog behind it; the line-fit pass starts after the entrance animation and runs at background priority.
- 1.0.7: the "screen already shown" marker lives in noBackupFilesDir, so an Android auto-backup restore can no longer hide the setup screen; the old backed-up preference key is removed wherever it is found.
- 1.0.8: the microphone cannot blank the page. An offline tap shows a notice and starts no session; network errors end the session instead of being retried forever; a session that fails restores the text.
- 1.0.9: every exit from a recitation action restores the page. System back ends a running action (recitation, playback, correction, an open sheet) and reveals the text; stopping a session restores the page to how it was before the microphone was tapped; leaving the reading tab ends the action; an action that never starts releases the ayah selection and brings the bars back.

## What is not claimed
- Anything the owner did not exercise on his phone is untested on a phone.
- Known and open, not fixed here: installed size (the APK is 15.6 MiB, and Android reports a much larger installed footprint because the dex is unminified, 41.5 MiB). A size proposal exists but is not shipped.

## Archive note
Approved numbers so far: v01 to v06, 010 (versionCode 10, tafsir7), 011 (versionCode 17, tafsir14), and this one, 012 (versionCode 29, Tarteelak 1.0.9). The 011 tag and folder are unchanged by this build.
