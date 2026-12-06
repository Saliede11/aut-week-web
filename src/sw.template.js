// Offline copy of the app shell. The version string changes with every build.
const CACHE = 'autweek-__VER__';
const FILES = __FILES__;
self.addEventListener('install', e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(FILES)).then(() => self.skipWaiting()));
});
self.addEventListener('activate', e => {
  e.waitUntil(caches.keys().then(ks => Promise.all(ks.filter(k => k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', e => {
  const r = e.request;
  if (r.method !== 'GET' || new URL(r.url).origin !== location.origin) return;
  if (r.mode === 'navigate') {
    e.respondWith(fetch(r, { cache: 'no-cache' }).catch(() => caches.match('index.html')));
    return;
  }
  const path = new URL(r.url).pathname;
  if (path.endsWith('.js') || path.endsWith('.webmanifest')) {
    e.respondWith(fetch(r, { cache: 'no-cache' }).catch(() => caches.match(r)));
    return;
  }
  e.respondWith(caches.match(r).then(hit => hit || fetch(r)));
});
