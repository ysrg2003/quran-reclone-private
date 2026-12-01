// Quran Foundation Content Sync -> static JSON for the app. Needs QF_CLIENT_ID and QF_CLIENT_SECRET (never printed, never written to output).
// Usage: node sync.mjs OUT_DIR   (env: QF_ENV=prelive|production, QF_SCOPE, QF_TAFSIRS="16,90,94,93,14", QF_MUSHAF=2)
import { mkdir, writeFile, rm } from 'node:fs/promises';
import { tafsirBySurah, verseKeyById, mushafPages } from './transform.mjs';

const ENVS = {
  prelive: { oauth: 'https://prelive-oauth2.quran.foundation', api: 'https://apis-prelive.quran.foundation/content/api/v4' },
  production: { oauth: 'https://oauth2.quran.foundation', api: 'https://apis.quran.foundation/content/api/v4' },
};
const env = ENVS[process.env.QF_ENV || 'prelive'];
if (!env) throw new Error('QF_ENV must be prelive or production');
const id = process.env.QF_CLIENT_ID, secret = process.env.QF_CLIENT_SECRET;
if (!id || !secret) throw new Error('QF_CLIENT_ID and QF_CLIENT_SECRET are required');
const out = process.argv[2] || 'out';
const tafsirs = (process.env.QF_TAFSIRS || '16,90,94,93,14').split(',').map((x) => x.trim()).filter(Boolean);
const mushaf = process.env.QF_MUSHAF || '2';

async function token() {
  const scopes = process.env.QF_SCOPE ? [process.env.QF_SCOPE] : ['content', 'content.sync.read content.tafsirs.read content.quran.read'];
  let last = 'no attempt';
  for (const scope of scopes) {
    const r = await fetch(`${env.oauth}/oauth2/token`, {
      method: 'POST',
      headers: { 'User-Agent': 'quran-reclone-sync/1.0', Authorization: 'Basic ' + Buffer.from(`${id}:${secret}`).toString('base64'), 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({ grant_type: 'client_credentials', scope }),
    });
    if (r.ok) return (await r.json()).access_token;
    last = `HTTP ${r.status}`;
  }
  throw new Error('token request failed: ' + last);
}

let access;
async function api(path, tries = 4) {
  for (let i = 0; i < tries; i++) {
    const r = await fetch(env.api + path, { headers: { 'User-Agent': 'quran-reclone-sync/1.0', 'x-auth-token': access, 'x-client-id': id } });
    if (r.status === 401 && i === 0) { access = await token(); continue; }
    if (r.status === 429 || r.status >= 500) { await new Promise((ok) => setTimeout(ok, Number(r.headers.get('retry-after') || 2 ** i) * 1000)); continue; }
    if (!r.ok) throw new Error(`${path} -> HTTP ${r.status} ${(await r.text()).slice(0, 300)}`);
    return r.json();
  }
  throw new Error(`${path} -> gave up`);
}

access = await token();
// Content Sync bootstrap confirms which of the wanted resources are public right now; each returns a snapshot_url (the full current copy).
const wanted = [...tafsirs.map((t) => `tafsirs:${t}`), `mushafs:${mushaf}`, 'quran_core:1'];
const filter = `tafsirs:${tafsirs.join(',')}%3Bmushafs:${mushaf}%3Bquran_core:1`;
const snaps = {};
let url = `/resources/sync?bootstrap=true&resources=${filter}&per_page=100`;
while (url) {
  const page = await api(url);
  for (const m of page.sync?.mutations || page.mutations || []) if (m.snapshot_url) snaps[`${m.resource_group}:${m.resource_id}`] = m.snapshot_url.replace(/^\/api\/v4/, '');
  url = page.sync?.has_more || page.has_more ? (page.sync?.next_page_url || page.next_page_url || '').replace(/^\/api\/v4/, '') : null;
}
const missing = wanted.filter((w) => !snaps[w]);
if (missing.length) console.error('not public or not returned by bootstrap: ' + missing.join(', '));

await rm(out, { recursive: true, force: true });
let files = 0;
const write = async (p, o) => { await mkdir(p.substring(0, p.lastIndexOf('/')), { recursive: true }); await writeFile(p, JSON.stringify(o)); files++; };
const syncedAt = new Date().toISOString();

for (const t of tafsirs) {
  const key = `tafsirs:${t}`; if (!snaps[key]) continue;
  const by = tafsirBySurah(await api(snaps[key]));
  for (const [s, v] of Object.entries(by)) await write(`${out}/tafsir/${t}/${s}.json`, { ...v, syncedAt });
}
const mk = `mushafs:${mushaf}`;
if (snaps[mk] && snaps['quran_core:1']) {
  const keyById = verseKeyById(await api(snaps['quran_core:1']));
  const pages = mushafPages(await api(snaps[mk]), keyById);
  for (const [n, p] of Object.entries(pages)) await write(`${out}/mushaf/${mushaf}/${n}.json`, { ...p, syncedAt });
}
await write(`${out}/meta.json`, { syncedAt, env: process.env.QF_ENV || 'prelive', missing, credit: 'Quran data provided by Quran Foundation' });
// Cloudflare Pages: CORS not needed for the app; stop caches from keeping old copies past a day.
await writeFile(`${out}/_headers`, '/*\n  Cache-Control: public, max-age=3600\n');
console.log(`wrote ${files} files, ${missing.length} resources missing`);
