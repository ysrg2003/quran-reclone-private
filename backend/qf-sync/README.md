# QF content backend (owner's own, free)

Builds small JSON files from Quran Foundation Content Sync (tafsirs 16, 90, 94, 93, 14 and the mushaf page layout, mushaf 2 = QCF V1, which matches the layout the app used before) and publishes them to the owner's Cloudflare Pages project. The app downloads from there instead of calling the regular API for offline copies, as the QF Developer Terms require.

Rules kept here: no QF content in git or artifacts; secrets only in repository secrets; refresh every 3 days (QF limit is 7); credit "Quran data provided by Quran Foundation".

One-time setup by the owner: repository secrets QF_CLIENT_ID, QF_CLIENT_SECRET, CLOUDFLARE_API_TOKEN (Pages edit), CLOUDFLARE_ACCOUNT_ID; repository variable QF_ENV (prelive or production), CF_PAGES_PROJECT; create the Pages project once (direct upload). Then set the project URL as the app's content base URL when building.

Test: `node --test backend/qf-sync/test/transform.test.mjs`
