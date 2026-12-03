// ATLAS LION — High-Performance Streaming Platform Service Worker
// Version: 1.0.0
// Brand: ATLAS LION (Gold: #D4AF37, Violet: #8050A9, Black: #08080B)

const CACHE_NAME = 'atlas-lion-shell-v1';

// Static assets for the offline application shell
const APP_SHELL = [
  '/',
  '/index.html',
  '/manifest.json'
];

// URLs and extensions that must NEVER be cached (real-time video and sensitive auth data)
const NETWORK_ONLY_PATTERNS = [
  /\.m3u8$/i,
  /\.ts$/i,
  /\.mpd$/i,
  /\.mp4$/i,
  /\.mkv$/i,
  /firestore\.googleapis\.com/,
  /identitytoolkit\.googleapis\.com/,
  /firebase/,
  /\/api\//
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => {
      return cache.addAll(APP_SHELL).catch((err) => {
        console.warn('[ATLAS LION SW] Pre-caching partial shell:', err);
      });
    }).then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((cacheNames) => {
      return Promise.all(
        cacheNames
          .filter((name) => name !== CACHE_NAME)
          .map((name) => caches.delete(name))
      );
    }).then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const request = event.request;
  const url = new URL(request.url);

  // 1. Only handle GET requests
  if (request.method !== 'GET') {
    return;
  }

  // 2. Strict bypass: Do NOT cache media streams, tokens, or live APIs
  const isNetworkOnly = NETWORK_ONLY_PATTERNS.some((pattern) => pattern.test(url.href) || pattern.test(url.pathname));
  if (isNetworkOnly) {
    event.respondWith(fetch(request));
    return;
  }

  // 3. For navigation requests (HTML pages): Network-first with offline shell fallback
  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          if (response.ok) {
            const responseClone = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(request, responseClone));
          }
          return response;
        })
        .catch(() => caches.match('/index.html') || caches.match('/'))
    );
    return;
  }

  // 4. For static assets (CSS, JS, WebFonts, SVGs): Stale-While-Revalidate
  event.respondWith(
    caches.match(request).then((cachedResponse) => {
      const fetchPromise = fetch(request)
        .then((networkResponse) => {
          if (networkResponse && networkResponse.status === 200) {
            const responseClone = networkResponse.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(request, responseClone));
          }
          return networkResponse;
        })
        .catch(() => cachedResponse);

      return cachedResponse || fetchPromise;
    })
  );
});
