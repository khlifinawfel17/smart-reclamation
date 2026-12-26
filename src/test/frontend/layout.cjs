// Exécuter avec NODE_PATH pointant vers playwright-core et CHROME_PATH vers Chrome.
const {chromium}=require("playwright-core");
const fs=require("node:fs/promises");
const path=require("node:path");
const assert=require("node:assert/strict");

(async()=>{
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH,headless:true});
    const pages=process.argv.slice(2);
    const output=process.env.SCREENSHOT_DIR||"target/frontend";
    await fs.mkdir(output,{recursive:true});
    try {
        for(const pageName of pages){
            for(const width of [320,375,390,768,1024,1440]){
                const page=await browser.newPage({viewport:{width,height:width===375?812:960},deviceScaleFactor:1});
                const errors=[];
                page.on("pageerror",error=>errors.push(error.message));
                page.on("console",message=>{if(message.type()==="error")errors.push(message.text());});
                page.on("response",response=>{if(response.status()>=400)errors.push(response.status()+" "+new URL(response.url()).pathname);});
                const response=await page.goto("http://localhost:8081/"+pageName,{waitUntil:"networkidle"});
                assert.equal(response.status(),200);
                await page.evaluate(()=>document.fonts.ready);
                assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),pageName+" déborde à "+width);
                assert.ok(await page.locator("h1").isVisible());
                await page.keyboard.press("Tab");
                assert.ok(await page.evaluate(()=>document.activeElement.tagName!=="BODY"));
                assert.deepEqual(errors,[]);
                await page.evaluate(()=>document.activeElement.blur());
                if(width===375||width===1440) await page.screenshot({path:path.join(output,(pageName||"accueil").replace(".html","")+"-"+width+".png"),fullPage:true});
                console.log((pageName||"accueil")+" "+width+" px OK");
                await page.close();
            }
        }
    } finally {await browser.close();}
})().catch(error=>{console.error(error.message);process.exitCode=1;});
