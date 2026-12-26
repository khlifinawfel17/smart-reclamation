const {chromium}=require("playwright-core");
const {account,layouts,base,api,sql,assert}=require("./client-fixtures.cjs");

const {staff,patch}=require("./client-fixtures.cjs");
(async()=>{
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH,headless:true});
    try{
        const page=await browser.newPage(),errors=[];page.on("pageerror",e=>errors.push(e.message));
        const owner=await account("Sami"),emp=await staff("Meriem","EMPLOYEE"),other=await staff("Nabil","EMPLOYEE"),admin=await staff("Admin","ADMIN");
        await page.goto(base+"/login.html");await page.fill("#username",emp.username);await page.fill("#password",emp.password);
        await page.locator("button.submit").click();await page.waitForURL("**/employee/dashboard.html");await page.locator("#welcome:visible").waitFor();
        assert.equal(await page.locator("#total").textContent(),"0");assert.ok(await page.locator("#priority-rows-empty").isVisible());
        const ids=[];
        for(let i=0;i<13;i++){
            const row=(await api("/api/reclamations",{body:{subject:"Ligne de test "+i,description:"Ma connexion Internet est instable depuis hier.",category:"INTERNET"},token:owner.token})).data;
            assert.ok(Number.isSafeInteger(row.id));ids.push(row.id);
            assert.equal((await patch("/api/reclamations/"+row.id+"/assignment",admin.token,{employeeId:i===12?other.id:emp.id})).status,200);
        }
        sql("UPDATE reclamations SET priority=CASE WHEN id="+ids[1]+" THEN 'CRITICAL' ELSE 'HIGH' END WHERE id IN ("+ids.slice(0,3).join(",")+")");
        await page.locator("#refresh").click();await page.waitForFunction(()=>document.querySelector("#total")?.textContent==="12");
        for(const [id,v] of [["fresh","12"],["inprogress","0"],["waiting","0"],["resolved","0"],["urgent","3"]])assert.equal(await page.locator("#"+id).textContent(),v);
        assert.ok((await page.locator("#priority-rows tr").first().textContent()).includes("Critique"));
        assert.ok((await page.locator("#recent-rows tr").first().textContent()).includes("Ligne de test 11"));
        assert.equal(await page.locator("#recent-rows tr").count(),5);
        await layouts(page,"employe-dashboard");await page.locator("#staff-profile").click();assert.ok((await page.locator("dialog").textContent()).includes(emp.username));await page.keyboard.press("Escape");
        await page.locator('.staff-recent a[href="reclamations.html"]').click();
        await page.locator("#welcome:visible").waitFor();
        assert.equal(await page.locator("#rows tr").count(),10);
        await page.locator("#next").click();await page.waitForFunction(()=>document.querySelectorAll("#rows tr").length===2);
        await page.selectOption("[name=sort]","priority,desc");await page.waitForFunction(()=>document.querySelector("#rows tr")?.textContent.includes("Critique"));
        await page.fill("[name=keyword]","Sami Portail");await page.selectOption("[name=priority]","HIGH");await page.selectOption("[name=status]","NEW");
        await page.waitForFunction(()=>document.querySelector("#count").textContent==="2 résultats");await layouts(page,"employe-liste");
        await page.route("**/api/reclamations?**",r=>r.abort());await page.locator("#filters button[type=reset]").click();await page.locator("#list-error:visible").waitFor();await page.unroute("**/api/reclamations?**");
        const forbidden="/api/reclamations/"+ids[12];
        assert.equal((await api(forbidden,{token:emp.token})).status,403);
        assert.equal((await patch(forbidden+"/assignment",emp.token,{employeeId:emp.id})).status,403);
        assert.equal((await api("/api/reclamations/assigned-to-me/recent",{token:owner.token})).status,403);
        assert.equal((await api("/api/reclamations?size=1",{token:other.token})).data.totalElements,1);
        assert.equal((await api("/api/reclamations/"+ids[0]+"/ai-analysis",{token:emp.token})).status,200);
        await page.goto(base+"/admin/dashboard.html");await page.waitForURL("**/employee/dashboard.html");
        await page.locator("#welcome:visible").waitFor();await page.locator("#logout").click();await page.waitForURL("**/login.html");
        await page.fill("#username",owner.username);await page.fill("#password",owner.password);await page.locator("button.submit").click();await page.waitForURL("**/client/dashboard.html");
        await page.goto(base+"/employee/dashboard.html");await page.waitForURL("**/client/dashboard.html");
        assert.deepEqual(errors,[]);
        console.log("Deux employés isolés : 12 et 1 dossiers. Prioritaires 3, affectations datées, recherche, tri, pagination, profil, refus inter-rôle, API IA et six largeurs OK.");
    }finally{await browser.close();}
})().catch(e=>{console.error(e.message);process.exitCode=1;});
