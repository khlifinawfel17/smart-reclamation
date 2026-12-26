const prefix="smartrec-public-";
const version=prefix+"v2";
const assets=new Set(["/offline.html","/css/pwa.css","/js/pwa.js","/css/style.css","/css/components.css",
    "/images/icons/favicon.png","/images/icons/apple.png","/images/icons/smart-192.png",
    "/images/icons/smart-512.png","/images/icons/maskable.png"]);

self.addEventListener("install",event=>{
    // Wait for existing tabs to close before replacing their worker.
    event.waitUntil(caches.open(version).then(cache=>cache.addAll(
        Array.from(assets,path=>new Request(path,{credentials:"omit",redirect:"error",cache:"reload"})))));
});
self.addEventListener("activate",event=>{
    event.waitUntil((async()=>{
        const keys=await caches.keys();
        await Promise.all(keys.filter(k=>k.startsWith(prefix)&&k!==version).map(k=>caches.delete(k)));
        await self.clients.claim();
    })());
});
self.addEventListener("fetch",event=>{
    const request=event.request,url=new URL(request.url);
    if(request.method!=="GET" || url.origin!==self.location.origin || request.headers.has("Authorization")
        || url.pathname.startsWith("/api/") || url.pathname==="/api")return;
    if(request.mode==="navigate"){
        const offline=async()=> (await caches.open(version)).match("/offline.html");
        event.respondWith(self.navigator.onLine===false?offline():fetch(request).catch(offline));
    }else if(assets.has(url.pathname)&&!url.search){
        event.respondWith(fetch(request).catch(async()=> (await caches.open(version)).match(url.pathname)));
    }
});