# Running your own content server

The app can take tafsir text and mushaf page layout from a small static host
that you run yourself, instead of calling Quran Foundation for every offline
copy. This document explains what that host serves, how it is built, how it is
refreshed, how the app points at it, and how to add the access key that 1.0.2
uses. It is written so that someone who has never seen this project can build
one.

Written 2026-12-02.

## 1. Why the host exists

Three reasons, in order of weight:

1. **The Quran Foundation Developer Terms require it for offline copies.**
   Content that the app keeps on the device has to be obtained through the
   Content Sync APIs and refreshed at least every 7 days. Prepackaged bundles
   are not allowed. A backend that syncs through Content Sync and serves the
   app's devices is the permitted shape.
2. **The Quran Foundation client secret must not ship in an app.** Content Sync
   needs a client id and secret. They live in the sync job's secrets; the app
   only ever sees the static files.
3. **It is faster and kinder to their API.** One sync every three days serves
   every user, instead of each device calling Quran Foundation for the same
   surahs. It also keeps the app working when Quran Foundation is slow or down.

## 2. What the app expects

The app builds URLs as `{base}/tafsir/{book}/{surah}.json` and
`{base}/mushaf/2/{page}.json`. Files are small JSON documents.

```
/                         plain HTML page: what this host is, credit, privacy link
/privacy                  privacy page
/robots.txt               "User-agent: * / Disallow: /"
/tafsir/16/1.json         tafsir 16, surah 1
/tafsir/16/2.json         … one file per surah, per tafsir book
/tafsir/90/114.json
/mushaf/2/1.json          mushaf 2 (QCF V1 layout), page 1
/mushaf/2/604.json        … one file per page
/forms/1.json             plain (imlaei) words of surah 1, used for speech comparison
/forms/114.json           … one file per surah
/meta.json                syncedAt, environment, missing resources, forms outcome, credit
/_headers                 cache header (Cloudflare Pages)
/_worker.js               optional access gate, see section 7
```

Tafsir file:

```json
{"rows":[{"from":"1:1","to":"1:1","text":"…"}],"syncedAt":"2026-12-02T09:00:00.000Z"}
```

One row covers one ayah or a range of ayahs inside one surah. A row with empty
text is dropped; the row that carries the text covers the range.

Mushaf file:

```json
{"page":1,"verses":[{"key":"1:1","words":[[2,0],[2,0],[2,0],[2,1]]}],"syncedAt":"…"}
```

`words` are in reading order; each entry is `[line_number, is_verse_end]`.

Forms file (added 2026-12-05):

```json
{"surah":1,"verses":{"1:1":["بِسْمِ","ٱللَّهِ","ٱلرَّحْمَٰنِ","ٱلرَّحِيمِ"]},"syncedAt":"…"}
```

Each ayah is its plain (imlaei) text split into words, exactly as the
`quran_core` snapshot carries it, in reading order, with nothing removed or
added. The app turns these into its own comparison forms on the device: the
rule that joins a standalone particle to the following word is the app's, not
the server's, so the host serves the text as it came and never a derived table.
Only a field whose name says imlaei is accepted; if the snapshot has none, the
sync publishes no forms and `meta.json` says so (`forms.published: false` with
the verse record's field names).

## 3. What you need

- A Cloudflare account with Pages (the free plan is enough; the site is a few
  megabytes of JSON).
- Quran Foundation API credentials with Content Sync access
  (`https://api-docs.quran.foundation`). The client id and secret are used by
  the sync job only.
- A Git repository with GitHub Actions, or any machine that can run Node 20 and
  `wrangler`.
- The resource ids you want: tafsirs `16,90,94,93,14` and mushaf `2` are what
  this app uses.

## 4. The sync job

Two small Node files do the work. Both live in the backend repository, not in
the app repository, and no Quran Foundation content is ever committed to git:
the output directory is built at run time and thrown away after publishing.

`transform.mjs` holds the pure transforms:

- `tafsirBySurah(snapshot)` groups the tafsir snapshot into rows per surah,
  drops empty-text rows, keeps `from`/`to` ranges, skips (loudly) any range that
  crosses a surah boundary, and sorts by ayah.
- `verseKeyById(coreSnapshot)` maps verse ids to `surah:ayah` keys from the
  `quran_core:1` snapshot.
- `imlaeiWordsBySurah(coreSnapshot)` groups the plain (imlaei) text of each
  verse into words per surah, for `forms/<surah>.json`. It accepts only a field
  whose name contains `imlaei`; another text (uthmani, indopak) is not a
  substitute, so a snapshot without it publishes nothing.
- `mushafPages(snapshot, keyById)` turns `mushaf_word` records into pages:
  sorted by line then position, grouped into verses, each word reduced to
  `[line, is_end]`.

`sync.mjs` drives it:

1. Gets an OAuth token with the client credentials
   (`https://oauth2.quran.foundation/oauth2/token`, scope `content`), and calls
   the Content API (`https://apis.quran.foundation/content/api/v4`) with
   `x-auth-token` and `x-client-id`.
2. Calls `/resources/sync?bootstrap=true&resources=tafsirs:16,90,94,93,14;mushafs:2;quran_core:1`
   and collects each resource's `snapshot_url`. Anything not public is printed
   as missing and skipped, never guessed.
3. Downloads each snapshot, transforms it, and writes the files in section 2.
   The output directory is wiped first, so a resource that disappears upstream
   disappears from the host too.
4. Writes `meta.json` with `syncedAt`, the environment, the missing resources
   and the credit line "Quran data provided by Quran Foundation".
5. Retries 429 and 5xx responses with backoff, and re-authenticates once on a
   401.

Environment for a run:

```
QF_ENV=production            # or prelive
QF_CLIENT_ID=…               # from secrets
QF_CLIENT_SECRET=…           # from secrets
QF_TAFSIRS=16,90,94,93,14    # optional, this is the default
QF_MUSHAF=2                  # optional, this is the default
node sync.mjs ../out
```

## 5. The schedule

A GitHub Actions workflow runs the sync and the deploy on a cron:

```yaml
on:
  schedule:
    - cron: '17 3 */3 * *'   # every 3 days, 03:17 UTC
  workflow_dispatch:          # and on demand
```

Three days is deliberately inside the 7-day limit in the Developer Terms, which
requires a sync at least every 7 days when connectivity allows. Running it more
often is fine; running it less often is not.

The job then copies the static pages (`index.html`, `privacy.html`,
`robots.txt`, `_headers`, `_worker.js`) into the output directory and publishes
with Wrangler:

```yaml
- run: cp quran-content/site/* quran-content/out/
- run: npx --yes wrangler@3 pages deploy out --project-name quran-content --branch main --commit-dirty=true
  env:
    CLOUDFLARE_API_TOKEN: ${{ secrets.CLOUDFLARE_PAGES_TOKEN }}
    CLOUDFLARE_ACCOUNT_ID: …
```

Secrets used by the workflow: `QF_PRODUCTION_CLIENT_ID`,
`QF_PRODUCTION_CLIENT_SECRET`, `CLOUDFLARE_PAGES_TOKEN` (Pages edit),
`CLOUDFLARE_ACCOUNT_ID`, and from 1.0.2 `TARTEELAK_CONTENT_KEY` (section 7).

## 6. Pointing the app at your host

The base URL is a build-time value, not a runtime setting:

- `app/build.gradle.kts` reads the environment variable `RECLONE_CONTENT_URL`
  into `BuildConfig.CONTENT_BASE_URL`.
- `ContentBackend.kt` trims it and, when it is not empty, uses it for every
  tafsir and mushaf file. When it is empty, the app falls back to the Quran
  Foundation API.

So a build for your own host is:

```sh
RECLONE_CONTENT_URL=https://your-project.pages.dev ./gradlew :app:assembleOnlineRelease
```

Nothing else changes. The host must be HTTPS and must serve the paths in
section 2 exactly.

## 7. The access key (from 1.0.2)

Open public access to the host is not what the Developer Terms grant: the
permission is to serve this app's devices. 1.0.2 adds a key header, and the host
starts rejecting requests without it once 1.0.2 is confirmed working on a phone.
The rollout order matters, because a build in someone's hand must never break:

1. Deploy the host with the gate **off** (it accepts requests with and without
   the key). Nothing changes for anyone.
2. Ship the app build that sends the key. It works whether the gate is off or
   on.
3. Only after that build is confirmed working, turn the gate **on**.

### The worker

`_worker.js` sits in the deployed directory and runs on every request. In
advanced mode Cloudflare Pages does not apply `_headers`, so the worker sets the
response headers itself:

```js
const HEADERS = {
  'access-control-allow-origin': '*',
  'cache-control': 'public, max-age=3600',
  'x-robots-tag': 'noindex, nofollow',
};

function withHeaders(res) {
  const out = new Response(res.body, res);
  for (const [k, v] of Object.entries(HEADERS)) out.headers.set(k, v);
  return out;
}

export default {
  async fetch(request, env) {
    const enforce = String(env.TARTEELAK_ENFORCE || '').trim() === '1';
    if (enforce) {
      const key = String(env.TARTEELAK_CONTENT_KEY || '').trim();
      const got = String(request.headers.get('x-tarteelak-key') || '').trim();
      if (key.length === 0 || got !== key) {
        return new Response('forbidden\n', {
          status: 403,
          headers: { 'content-type': 'text/plain; charset=utf-8', 'cache-control': 'no-store', 'x-robots-tag': 'noindex, nofollow' },
        });
      }
    }
    const res = await env.ASSETS.fetch(request);
    return withHeaders(res);
  },
};
```

### The key and the switch

- `TARTEELAK_CONTENT_KEY` is a Pages **secret**. Generate one with
  `openssl rand -hex 32` or any 32 random bytes. Keep it out of git.
- `TARTEELAK_ENFORCE` is `"0"` while the gate is off and `"1"` once it is on.

Both are pushed to the Pages project by the deploy workflow, which reads them
from a repository secret and a repository variable, so the value never appears
in the repository or in the workflow file:

```yaml
- name: Set the content key on the Pages project
  working-directory: quran-content
  env:
    CLOUDFLARE_API_TOKEN: ${{ secrets.CLOUDFLARE_PAGES_TOKEN }}
    CLOUDFLARE_ACCOUNT_ID: …
    TARTEELAK_CONTENT_KEY: ${{ secrets.TARTEELAK_CONTENT_KEY }}
    TARTEELAK_ENFORCE: ${{ vars.TARTEELAK_ENFORCE }}
  run: |
    printf '%s' "$TARTEELAK_CONTENT_KEY" | npx --yes wrangler@3 pages secret put TARTEELAK_CONTENT_KEY --project-name quran-content
    printf '%s' "${TARTEELAK_ENFORCE:-0}" | npx --yes wrangler@3 pages secret put TARTEELAK_ENFORCE --project-name quran-content
```

Turning the gate on is then one change to the repository variable
`TARTEELAK_ENFORCE` (`0` → `1`) and one run of the workflow. No code change, no
dashboard work.

On the app side the same value is a build input, `RECLONE_CONTENT_KEY`, read
into `BuildConfig.CONTENT_KEY` and sent as the `x-tarteelak-key` header on every
tafsir and mushaf request. It is not written into the repository: the build
machine supplies it.

### What the key does and does not do

It stops casual access, search-engine crawling and mirroring of the host by
anyone who finds the URL. It does not make the content secret: the key is
inside the APK, and the APK is published, so anyone who downloads it and
unpacks it can read the key. Treat this as a door that is closed to passers-by,
not a lock against someone determined.

## 8. Checking your host

```sh
curl -s -o /dev/null -w '%{http_code} %{content_type}\n' https://your-project.pages.dev/tafsir/16/1.json
curl -s https://your-project.pages.dev/tafsir/16/1.json | head -c 200
curl -s -o /dev/null -w '%{http_code}\n' https://your-project.pages.dev/mushaf/2/1.json
curl -s -o /dev/null -D - https://your-project.pages.dev/mushaf/2/1.json | grep -i 'access-control\|x-robots\|cache-control'
# with the gate on:
curl -s -o /dev/null -w '%{http_code}\n' https://your-project.pages.dev/tafsir/16/1.json                     # 403
curl -s -o /dev/null -w '%{http_code}\n' -H "x-tarteelak-key: $KEY" https://your-project.pages.dev/tafsir/16/1.json  # 200
```

A wrong path on Cloudflare Pages returns the site's 404 handling, so check the
body as well as the status code when you are verifying content.

## 9. Load and limits

Facts from Cloudflare's docs (Pages limits, Pages Functions pricing, Workers
limits), read 2026-12-02.

- With `_worker.js` deployed, every request invokes a Pages Function, and Pages
  Functions requests count against the Workers request quota. Static requests
  without a Function are free and unlimited; ours are not static any more.
- Free plan: 100,000 Function requests per day, reset at midnight UTC; 10 ms CPU
  per request; 20,000 files per site. Over the cap, requests fail until the
  reset; nothing is billed.
- Workers Paid ($5/month): no request limit; 30 million CPU-ms per month; $0.30
  per extra million requests. A spending limit can reject invocations.
- Per device, from the app code: the page layout is 604 requests (one per page,
  then cached on the phone), a tafsir book is 114 requests, a single surah of
  tafsir is 1 request. Files are 4 KB (tafsir) and 443 bytes (page).
- So the Free plan is roughly 165 full page-layout downloads a day, or about
  100,000 single-surah tafsir fetches a day.
- Measured latency, 12 samples each from one machine: gate off 0.108 s to first
  byte, gate on 0.105 s. The check is a string compare, well under 1 ms of CPU,
  and runs on every request; there is no cache in front of the worker.
- If traffic ever outgrows this, move the check out of the Worker: put the
  project on a custom domain in a Cloudflare zone and block on a missing header
  with a WAF custom rule. WAF rules are not Workers requests, so serving goes
  back to free unlimited static.

## 9. Credit and terms

Every deployment carries the credit line "Quran data provided by Quran
Foundation" in `meta.json` and on the index page. The host serves this app's
devices; it is not a public mirror of Quran Foundation content. Keep the sync at
3 days or less, keep the client secret out of the app, and do not commit synced
content to git.
