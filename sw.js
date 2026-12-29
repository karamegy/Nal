const CACHE_NAME = 'eidco-v31-cache';
const assetsToCache = [
  './index.html',
  './auth.html',
  './dashboard.html',
  './invoices.html',
  './batch-invoices.html',
  './inventory.html',
  './clients.html',
  './chat.html',
  './profile.html',
  './users.html',
  './admin-reports.html',
  './admin-accounts.html',
  './vault.html',
  './map.html',
  './settings.html',
  './tv.html',
  './documents.html',
  './intelligence.html',
  './accounts-tree.html',
  './privacy.html',
  './terms.html',
  './remote.html',
  './eidco-core.js',
  './firebase-config.js',
  './manifest.json',
  './icon-new-192.png',
  './icon-new-512.png'
];

self.addEventListener('install', (e) => {
  e.waitUntil(
    caches.open(CACHE_NAME).then((cache) => {
      return Promise.allSettled(
        assetsToCache.map(url => cache.add(url).catch(err => console.log('Failed to cache:', url)))
      );
    })
  );
  self.skipWaiting();
});

self.addEventListener('activate', (e) => {
  e.waitUntil(
    caches.keys().then((cacheNames) => {
      return Promise.all(
        cacheNames.map((cacheName) => {
          if (cacheName !== CACHE_NAME) {
            return caches.delete(cacheName);
          }
        })
      );
    })
  );
  self.clients.claim();
});

self.addEventListener('fetch', (e) => {
  const requestURL = new URL(e.request.url);

  // تجاوز طلبات غير GET أو الطلبات الخارجية (Firebase / Vercel / APIs)
  if (e.request.method !== 'GET'
      || requestURL.origin !== self.location.origin
      || requestURL.hostname.includes('vercel.app')
      || requestURL.pathname.startsWith('/api/')) {
    return;
  }

  if (e.request.mode === 'navigate'
      || requestURL.pathname.endsWith('.html')
      || requestURL.pathname === '/Nal/'
      || requestURL.pathname === '/Nal'
      || requestURL.pathname === '/') {
    e.respondWith(
      fetch(e.request)
        .then(networkResponse => {
          if (networkResponse && networkResponse.ok) {
            const clone = networkResponse.clone();
            caches.open(CACHE_NAME).then(cache => cache.put(e.request, clone));
          }
          return networkResponse;
        })
        .catch(() => caches.match(e.request).then(cached => cached || caches.match('./index.html')))
    );
  } else {
    e.respondWith(
      caches.match(e.request).then((response) => {
        if (response) return response;
        return fetch(e.request).then(networkResponse => {
          if (networkResponse && networkResponse.ok) {
            const clone = networkResponse.clone();
            caches.open(CACHE_NAME).then(cache => cache.put(e.request, clone));
          }
          return networkResponse;
        });
      })
    );
  }
});
