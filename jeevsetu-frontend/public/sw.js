// JeevSetu service worker: makes the site installable and keeps it usable with no internet.
// Plain browser code, no library. It lives next to index.html, so it works at "/" on a PC and
// under "/JeevSetu-FullStack/" on GitHub Pages (every address here is worked out from its own place).
//
// The rules:
//   1. The page itself (HTML) is always asked from the internet first, so a new deploy is never
//      stuck behind an old copy. The saved copy is used only when there is no internet.
//   2. Files in /assets/ have a hash in their name and never change: saved once, then served from
//      the saved copy (fast, and they work offline).
//   3. The API is on another server and is never touched or saved here. Nothing with a login
//      token (Authorization header) is ever saved.
//   4. A new version takes over the next time the app is opened (skipWaiting + clients.claim).
//      It never reloads a page by itself.
//
// Change VERSION to throw away the old saved page (the hashed assets stay: they are still valid).
const VERSION = 'v1';
const SHELL = 'jeevsetu-shell-' + VERSION;
const ASSETS = 'jeevsetu-assets';
const FONTS = 'jeevsetu-fonts';
const MAX_ASSETS = 150;
// A saved file is the right one whenever its address is the same. Without this, a "Vary" header from the
// server (for example Vary: Origin) makes the browser miss the saved copy, and the app is blank offline.
const SAME_FILE = { ignoreVary: true };

const ROOT = new URL('./', self.location).href; // ".../" or ".../JeevSetu-FullStack/"
const SHELL_FILES = ['./', 'paw.svg', 'snapshot.json', 'manifest.webmanifest', 'icons/icon-192.png', 'icons/icon-512.png'];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(SHELL)
      // one by one: a missing file must not stop the install
      .then((cache) => Promise.all(SHELL_FILES.map((f) => cache.add(new Request(new URL(f, ROOT).href, { cache: 'reload' })).catch(() => {}))))
      .then(() => self.skipWaiting()),
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((names) => Promise.all(names
        .filter((n) => n.startsWith('jeevsetu-shell-') && n !== SHELL)
        .map((n) => caches.delete(n))))
      .then(() => self.clients.claim()),
  );
});

// keep the assets store small: the oldest files go first
async function trim(cache) {
  const keys = await cache.keys();
  for (let i = 0; i < keys.length - MAX_ASSETS; i += 1) await cache.delete(keys[i]);
}

async function save(cacheName, request, response) {
  if (!response || !response.ok) return;
  const cache = await caches.open(cacheName);
  await cache.put(request, response);
  if (cacheName === ASSETS) await trim(cache);
}

// The page: internet first; with no internet, the saved page (the app then shows the right screen itself).
async function page(request) {
  try {
    const response = await fetch(request);
    // only a real page is saved (GitHub Pages answers deep links with 404.html: shown, not saved)
    if (response.ok) save(SHELL, ROOT, response.clone());
    return response;
  } catch (e) {
    const saved = await caches.match(ROOT);
    if (saved) return saved;
    throw e;
  }
}

// Hashed files: saved copy first, else the internet (and keep it).
async function asset(request) {
  const saved = await caches.match(request, SAME_FILE);
  if (saved) return saved;
  const response = await fetch(request);
  save(ASSETS, request, response.clone());
  return response;
}

// Small files that can change (snapshot.json, icons, manifest): internet first, saved copy when offline.
async function freshFirst(request) {
  try {
    const response = await fetch(request);
    save(SHELL, request, response.clone());
    return response;
  } catch (e) {
    const saved = await caches.match(request, SAME_FILE);
    if (saved) return saved;
    throw e;
  }
}

// Fonts: the saved copy at once, and a fresh copy is fetched for next time.
async function font(request) {
  const saved = await caches.match(request, SAME_FILE);
  const fresh = fetch(request).then((response) => {
    if (response.ok || response.type === 'opaque') caches.open(FONTS).then((c) => c.put(request, response.clone()));
    return response.clone();
  });
  if (saved) {
    fresh.catch(() => {});
    return saved;
  }
  return fresh;
}

self.addEventListener('fetch', (event) => {
  const request = event.request;
  if (request.method !== 'GET') return;
  if (request.headers.has('Authorization')) return; // never save anything sent with a login token
  const url = new URL(request.url);

  if (url.origin === 'https://fonts.googleapis.com' || url.origin === 'https://fonts.gstatic.com') {
    event.respondWith(font(request));
    return;
  }
  // everything else on another server (the API, map pictures, photos) goes straight to the internet
  if (url.origin !== self.location.origin || !url.href.startsWith(ROOT)) return;

  if (request.mode === 'navigate') event.respondWith(page(request));
  else if (url.pathname.includes('/assets/')) event.respondWith(asset(request));
  else event.respondWith(freshFirst(request));
});

// The page tells us which files it has already loaded (they were fetched before this worker took
// over on the first visit), so they are saved too and the app works offline from the very first visit.
self.addEventListener('message', (event) => {
  const data = event.data || {};
  if (data.type !== 'save-files' || !Array.isArray(data.urls)) return;
  event.waitUntil((async () => {
    const cache = await caches.open(ASSETS);
    for (const href of data.urls) {
      if (!href.startsWith(ROOT) || !href.includes('/assets/')) continue;
      if (await cache.match(href, SAME_FILE)) continue;
      try {
        const response = await fetch(href);
        if (response.ok) await cache.put(href, response);
      } catch {
        // offline: try again on the next visit
      }
    }
    await trim(cache);
  })());
});
