const CACHE_NAME = "dulpansr-web-shell-v14";
const OFFLINE_PAGE = "/unavailable.html";
const SHELL_ASSETS = [
  "/", "/active", "/active/", "/styles.css", "/app.js", OFFLINE_PAGE,
  "/docs", "/docs/", "/changelog", "/changelog/",
  "/manifest.webmanifest", "/favicon.png", "/app-icon-192.png", "/app-icon-512.png",
];
const PUBLIC_PAGES = new Map([
  ["/docs", "/docs"],
  ["/docs/", "/docs"],
  ["/changelog", "/changelog"],
  ["/changelog/", "/changelog"],
]);
const UPSTREAM_FAILURES = new Set([502, 503, 504, 520, 521, 522, 523, 524, 525, 526, 527, 530]);

self.addEventListener("install", (event) => {
  event.waitUntil((async () => {
    const cache = await caches.open(CACHE_NAME);
    await cache.addAll(SHELL_ASSETS);
    await self.skipWaiting();
  })());
});

self.addEventListener("activate", (event) => {
  event.waitUntil((async () => {
    const cacheNames = await caches.keys();
    await Promise.all(cacheNames
      .filter((name) => name.startsWith("dulpansr-web-shell-") && name !== CACHE_NAME)
      .map((name) => caches.delete(name)));
    await self.clients.claim();
  })());
});

self.addEventListener("fetch", (event) => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== "GET" || url.origin !== self.location.origin) return;

  if (request.mode === "navigate") {
    event.respondWith((async () => {
      const cachedPublicPage = PUBLIC_PAGES.get(url.pathname);
      try {
        const response = await fetch(request);
        if (UPSTREAM_FAILURES.has(response.status)) {
          if (cachedPublicPage) {
            const cached = await caches.match(cachedPublicPage);
            if (cached) return cached;
          }
          return await caches.match(OFFLINE_PAGE) || response;
        }
        if (cachedPublicPage && response.ok) {
          const cache = await caches.open(CACHE_NAME);
          await cache.put(cachedPublicPage, response.clone());
        }
        return response;
      } catch {
        if (cachedPublicPage) {
          const cached = await caches.match(cachedPublicPage);
          if (cached) return cached;
        }
        return await caches.match(OFFLINE_PAGE) || new Response(
          "Dulpansr Drive belum tersedia. Periksa koneksi dan aktifkan server.",
          { status: 503, headers: { "Content-Type": "text/plain; charset=utf-8" } },
        );
      }
    })());
    return;
  }

  if (!SHELL_ASSETS.includes(url.pathname)) return;
  event.respondWith((async () => {
    try {
      const response = await fetch(request);
      if (response.ok) {
        const cache = await caches.open(CACHE_NAME);
        await cache.put(request, response.clone());
      }
      return response;
    } catch {
      return await caches.match(request) || new Response("", { status: 503 });
    }
  })());
});
