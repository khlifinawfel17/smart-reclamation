const {chromium}=require("playwright-core");
const {base,assert,staff,account,signIn}=require("./client-fixtures.cjs");
const {login}=require("./admin-dashboard.cjs");

(async()=>{
    const browser=await chromium.launchPersistentContext("",{executablePath:process.env.CHROME_PATH});
    try{
        const page=await browser.newPage(),ctx=page.context(),errors=[];
        page.setDefaultTimeout(12000);
        page.on("pageerror",e=>errors.push(e.message));
        await page.goto(base+"/css/pwa.css");
        await page.evaluate(()=>caches.open("smartrec-public-v1"));
        await page.goto(base+"/");
        await page.waitForFunction(()=>!!navigator.serviceWorker.controller);
        const cdp=await ctx.newCDPSession(page);
        const manifest=await cdp.send("Page.getAppManifest");
        assert.equal(JSON.parse(manifest.data).display,"standalone");
        assert.deepEqual(manifest.errors,[]);
        const icons=await page.evaluate(async()=>{
            const manifest=await (await fetch("/manifest.webmanifest")).json();
            return Promise.all(manifest.icons.map(async icon=>{
                const img=new Image();img.src=icon.src;await img.decode();return [img.width,img.height];
            }));
        });
        assert.deepEqual(icons,[[192,192],[512,512],[512,512]]);
        console.log("Installation Chrome",await cdp.send("Page.getInstallabilityErrors"));
        const admin=await staff("Leila","ADMIN"),client=await account("Nour");
        const start=Date.now();
        await login(page,admin);
        console.log("Login + dashboard admin",Date.now()-start);
        const status=await page.evaluate(async()=>{
            const auth={headers:{Authorization:"Bearer "+sessionStorage.getItem("sr.token")}};
            const res=await fetch("/api/admin/reports/pdf?type=IA",auth);
            await res.blob();
            return res.status;
        });
        assert.equal(status,200);
        await page.click("#logout");
        await page.waitForURL("**/login.html");
        assert.equal(await page.evaluate(()=>sessionStorage.getItem("sr.token")),null);
        await signIn(page,client);
        assert.equal(await page.evaluate(()=>sessionStorage.getItem("sr.space")),"CLIENT");
        await page.goto(base+"/admin/reports.html");
        await page.waitForURL("**/client/dashboard.html");
        await page.waitForSelector("#welcome:visible");
        await page.setViewportSize({width:375,height:812});
        await ctx.setOffline(true);
        await page.goto(base+"/client/reclamations.html");
        console.log("navigation",await page.title(),await page.evaluate(()=>navigator.onLine));
        await page.waitForSelector("#reconnect");
        assert.ok((await page.innerText("body")).includes("hors connexion"));
        await page.screenshot({path:"docs/screenshots/hors-connexion-375.png",fullPage:true});
        await ctx.setOffline(false);
        await page.waitForSelector("#welcome:visible");
        const cached=await page.evaluate(async()=>{
            const keys=await caches.keys(),requests=await (await caches.open(keys[0])).keys();
            return [keys,requests.map(r=>[new URL(r.url).pathname,r.headers.has("authorization")])];
        });
        assert.deepEqual(cached[0],["smartrec-public-v2"]);
        assert.equal(cached[1].length,10);
        for(const [path,auth] of cached[1]){
            assert.match(path,/^\/(offline\.html|css\/[\w-]+\.css|js\/pwa\.js|images\/icons\/[\w-]+\.png)$/);
            assert.equal(auth,false);
        }
        assert.deepEqual(errors,[]);
        console.log("Cache public",cached[1].length,"nettoyage, rôles, déconnexion, hors ligne et reprise OK");
    }finally{await browser.close();}
})().catch(e=>{console.error(e.stack);process.exitCode=1;});