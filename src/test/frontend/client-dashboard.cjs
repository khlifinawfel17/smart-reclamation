const {chromium}=require("playwright-core");
const {account,signIn,layouts,base,api,sql,assert}=require("./client-fixtures.cjs");
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROME_PATH,headless:true});
 try{
    const page=await browser.newPage();const errors=[];page.on("pageerror",e=>errors.push(e.name));
    await page.goto(base+"/client/dashboard.html");await page.waitForURL("**/login.html");
    const client=await account("Sarra"),other=await account("Amine");
    await signIn(page,client);assert.equal(await page.locator("#first-name").textContent(),"Sarra");
    assert.equal(await page.locator("#total").textContent(),"0");assert.ok(await page.locator("#empty").isVisible());
    const ids=[];
    for(let i=1;i<=13;i++){
        const owner=i===13?other:client;
        const row=await api("/api/reclamations",{token:owner.token,body:{subject:i===13?"Dossier autre client":"Connexion fibre "+i,description:"Mon accès Internet est instable depuis hier.",category:"INTERNET"}});
        assert.equal(row.status,201);assert.ok(Number.isSafeInteger(row.data.id));ids.push(row.data.id);
    }
    sql("UPDATE reclamations SET status=CASE id WHEN "+ids[0]+" THEN 'WAITING' WHEN "+ids[1]+" THEN 'IN_PROGRESS' WHEN "+ids[2]+" THEN 'RESOLVED' ELSE 'CLOSED' END WHERE id IN ("+ids.slice(0,4).join(",")+")");
    await page.reload();await page.locator("#welcome:visible").waitFor();
    for(const [id,n] of [["total",12],["pending",9],["progress",1],["resolved",1]])assert.equal(await page.locator("#"+id).textContent(),String(n));
    assert.equal(await page.locator("#rows tr").count(),5);
    assert.ok((await page.locator("#rows tr").first().textContent()).includes("Connexion fibre 12"));
    await layouts(page,"client-dashboard");
    await page.locator("#all-link").click();await page.waitForFunction(()=>document.querySelectorAll("#rows tr").length===10);
    await page.locator("#next").click();await page.waitForFunction(()=>document.querySelectorAll("#rows tr").length===2);
    await page.locator(".view-case").first().click();await page.locator("#timeline li").first().waitFor();
    await page.locator("#profile-nav").click();await page.locator("#profile-form:visible").waitFor();assert.equal(await page.locator("#username").textContent(),client.username);
    await signIn(page,other);assert.equal(await page.locator("#total").textContent(),"1");
    await page.route("**/api/reclamations?**",r=>r.abort());await page.reload();await page.locator("#retry:visible").waitFor();
    assert.equal(await page.locator("#welcome").isVisible(),false);await page.unroute("**/api/reclamations?**");await page.locator("#retry").click();
    await page.locator("#welcome:visible").waitFor();await page.locator("#logout").click();await page.waitForURL("**/login.html");
    assert.deepEqual(errors,[]);console.log("Dashboard : deux propriétaires, 12 + 1 dossiers, compteurs 12/9/1/1, pagination, profil, reprise réseau et six largeurs validés.");
 }finally{await browser.close();}
})().catch(e=>{console.error(e.message);process.exitCode=1;});
