# Rules for release notes

Written after 1.0.11 (approved-015) shipped a false claim about typed tasmee.

1. A release note claims only what the shipped code reaches from the UI. A string in the APK, a settings card, a doc, a dead composable or a ViewModel function is not evidence that a user can do the thing.
2. Before writing a claim about a feature, name the route: entry point, tab or button, the composable that draws the control, and the state that has to be true for it to compose. If the route cannot be written down, the claim does not go in the notes.
3. Settings or help text is not a source. It can be stale; it is exactly what went wrong here.
4. Check the claim against the same commit the APK was built from, not against the branch tip. A fix committed on another branch is not in the build.
5. Dead code does not count as a feature. If the only screen that uses it is never composed, the feature does not exist for the user.
6. When a false claim ships, record it in the release notes under "Known issues / leftover text" with the commit that would fix it, and in docs/approved-NNN/. Do not quietly drop it from the notes.

Precedent: 1.0.11's settings note said typed tasmee works in both builds. The typed card sits in ReaderScreen, which tab 4 stopped composing at a477e3d (v20 full-bleed reader); the sentence stayed, and 1.0.10 shipped with it too. Removal is commit 929e0a3 on tafsir-v06.
