const {chromium}=require("playwright-core");
const {base,assert}=require("./client-fixtures.cjs");

(async()=>{
    const ctx=await chromium.launchPersistentContext("",{executablePath:process.env.CHROME_PATH});
    const manifestId=base+"/";
    const cdp=await ctx.newCDPSession(ctx.pages()[0]);
    let installed=false;
    try{
        const page=ctx.pages()[0];
        await page.goto(manifestId);
        await page.waitForFunction(()=>!!navigator.serviceWorker.controller);
        assert.deepEqual((await cdp.send("Page.getInstallabilityErrors")).installabilityErrors,[]);
        await cdp.send("PWA.install",{manifestId,installUrlOrBundleUrl:manifestId});
        installed=true;
        await cdp.send("PWA.changeAppUserSettings",{manifestId,displayMode:"standalone"});

        const {targetId}=await cdp.send("PWA.launch",{manifestId});
        console.log("Installation réussie, lancement demandé");


        await new Promise(resolve=>setTimeout(resolve,2200));
        const pages=ctx.pages().filter(p=>p!==page && p.url().startsWith(base));
        for(const candidate of pages){
            console.log(await candidate.evaluate(()=>["standalone","browser","minimal-ui","window-controls-overlay"].filter(mode=>matchMedia("(display-mode: "+mode+")").matches)));
        }
        assert.ok(targetId && pages.length);
        const app=pages.at(-1);
        await app.waitForSelector("h1");
        assert.equal(await app.evaluate(()=>matchMedia("(display-mode: standalone)").matches),true);
        await app.screenshot({path:"docs/screenshots/standalone.png"});
        console.log("Installation et lancement standalone validés");
        await app.close();
    }finally{
        try{if(installed)await cdp.send("PWA.uninstall",{manifestId});}
        finally{await ctx.close();}
    }
})().catch(e=>{console.error(e.stack);process.exitCode=1;});