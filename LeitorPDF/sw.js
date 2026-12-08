const C='leitorpdf-v4',F=['./','index.html','manifest.json','icon-192.png','icon-512.png','lib/pdf.min.mjs','lib/pdf.worker.min.mjs','lib/pdf-lib.min.js'];
self.addEventListener('install',e=>{e.waitUntil(caches.open(C).then(c=>c.addAll(F)));self.skipWaiting()});
self.addEventListener('activate',e=>e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==C&&x!=='shared').map(x=>caches.delete(x)))).then(()=>clients.claim())));
self.addEventListener('fetch',e=>{
  const r=e.request,u=new URL(r.url);
  // PDF recebido pelo "Compartilhar" do Android (WhatsApp, Drive, e-mail...)
  if(r.method==='POST'&&u.pathname.endsWith('/share-target')){
    e.respondWith((async()=>{
      try{const fd=await r.formData();const f=fd.get('pdf');
        if(f){const c=await caches.open('shared');await c.put('shared-pdf',new Response(f,{headers:{'x-name':encodeURIComponent(f.name||'documento.pdf')}}))}}catch(_){}
      return Response.redirect(new URL('index.html?shared=1',self.registration.scope).href,303);
    })());return;
  }
  if(r.method!=='GET')return;
  // rede primeiro (pega atualizações), cache como reserva offline
  e.respondWith(fetch(r).then(x=>{const c=x.clone();caches.open(C).then(k=>k.put(r,c));return x}).catch(()=>caches.match(r,{ignoreSearch:true})));
});
