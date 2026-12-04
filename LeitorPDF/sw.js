const C='leitorpdf-v1',F=['./','index.html','manifest.json','icon-192.png','icon-512.png','lib/pdf.min.mjs','lib/pdf.worker.min.mjs','lib/pdf-lib.min.js'];
self.addEventListener('install',e=>{e.waitUntil(caches.open(C).then(c=>c.addAll(F)));self.skipWaiting()});
self.addEventListener('activate',e=>e.waitUntil(clients.claim()));
self.addEventListener('fetch',e=>e.respondWith(caches.match(e.request).then(r=>r||fetch(e.request))));
