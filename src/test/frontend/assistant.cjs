const {chromium} = require("playwright-core");
const {account,staff,patch,api,sql,assert,base,layouts} = require("./client-fixtures.cjs");

(async () => {
    const browser = await chromium.launch({executablePath:process.env.CHROME_PATH});
    try {
        const owner = await account("Sami");
        const emp = await staff("Meriem","EMPLOYEE");
        const other = await staff("Ines","EMPLOYEE");
        const admin = await staff("Admin","ADMIN");
        const row = (await api("/api/reclamations",{token:owner.token,body:{
            subject:"Coupure Internet",category:"AUTRE",
            description:"Ma connexion Internet ne fonctionne plus depuis trois jours. Je suis très déçu."
        }})).data;
        assert.ok(Number.isSafeInteger(row.id));
        const path = "/api/reclamations/"+row.id;
        const ai = path+"/ai-analysis";
        assert.equal((await patch(path+"/assignment",admin.token,{employeeId:emp.id})).status,200);
        const page = await browser.newPage();
        const errors = [];
        page.on("pageerror",e=>errors.push(e.message));
        page.setDefaultTimeout(20000);
        await page.goto(base+"/login.html");
        await page.fill("#username",emp.username);
        await page.fill("#password",emp.password);
        await page.click("button.submit");
        await page.click("#recent-rows a");
        await page.waitForSelector("#analysis li");
        const result = (await api(ai,{token:emp.token})).data;
        assert.equal(result.provider,"RULE_BASED");
        assert.ok(result.errorCode && result.summary && result.keywords.length && result.suggestions.length);
        assert.equal(result.state,"COMPLETED");
        const text = await page.innerText("#analysis");
        for (const value of [result.summary,"Fallback","Internet","Haute","Sentiment",...result.keywords,...result.suggestions]) {
            assert.ok(text.includes(value),"Élément absent "+value);
        }
        for (const user of [owner,other]) {
            assert.equal((await api(ai,{token:user.token})).status,403);
            assert.equal((await patch(ai+"/accept",user.token,{analysisId:result.id})).status,403);
        }
        const current = async () => (await api(path,{token:emp.token})).data;
        const before = await current();
        assert.equal(before.category,"AUTRE");
        assert.equal(before.priority,"MEDIUM");
        assert.equal(before.status,"NEW");
        assert.equal(before.assignedEmployeeId,emp.id);
        await layouts(page,"employe-assistant");
        const invalid = await api(ai+"/feedback",{token:emp.token,body:{analysisId:result.id,suggestionIndex:4,useful:true}});
        assert.equal(invalid.status,400);
        await page.locator("#analysis textarea").first().fill("Piste pertinente");
        await page.getByRole("button",{name:"Suggestion utile",exact:true}).first().click();
        await page.waitForSelector('#analysis button[aria-pressed="true"]');
        assert.equal(sql("SELECT useful FROM ai_suggestion_feedback WHERE analysis_id="+result.id+" AND suggestion_index=0 AND author_id="+emp.id),"1");
        await page.getByText("Accepter la suggestion",{exact:true}).click();
        await page.click('dialog[open] button[value="ok"]');
        await page.getByText("Décision enregistrée").waitFor();
        assert.equal(sql("SELECT CONCAT(category,'/',priority,'/',status) FROM reclamations WHERE id="+row.id),"INTERNET/HIGH/NEW");
        assert.equal(sql("SELECT COUNT(*) FROM reclamation_history WHERE event_type='AI_REVIEWED' AND changed_by_id="+emp.id+" AND reclamation_id="+row.id),"1");
        assert.ok((await page.innerText("#timeline")).includes("Validation humaine"));
        await page.route("**/ai-analysis",async route=>{
            const response = await route.fetch();
            const data = await response.json();
            data.summary = "<img src=x onerror=alert(1)>";
            await route.fulfill({response,json:data});
        },{times:1});
        await page.reload();
        await page.getByText("<img src=x onerror=alert(1)>",{exact:true}).waitFor();
        assert.equal(await page.locator("#analysis img").count(),0);
        // Vieillir uniquement la demande fictive créée par cette exécution.
        sql("UPDATE ai_analyses SET created_at=DATE_SUB(NOW(),INTERVAL 2 MINUTE) WHERE reclamation_id="+row.id+" AND id="+result.id);
        await page.getByText("Relancer l’analyse IA",{exact:true}).click();
        const post = page.waitForResponse(r=>r.url().endsWith(ai) && r.request().method()==="POST");
        await page.click('dialog[open] button[value="ok"]');
        const response = await post;
        assert.equal(response.status(),202);
        const next = await response.json();
        assert.notEqual(next.id,result.id);
        await page.waitForSelector('#assistant[aria-busy="true"]');
        assert.ok(await page.locator("#actions button").first().isEnabled());
        const retries = await Promise.all([1,2].map(()=>api(ai,{token:emp.token,body:{}})));
        for (const retry of retries) assert.ok(retry.status===409 || (retry.status===202 && retry.data.id===next.id));
        await page.waitForSelector("#analysis li");
        assert.equal(sql("SELECT COUNT(*) FROM ai_analyses WHERE reclamation_id="+row.id),"2");
        assert.equal((await current()).status,"NEW");
        assert.deepEqual(errors,[]);
        console.log("Fallback",result.errorCode,"dossier",row.id,"analyses",result.id,next.id,"relances",retries.map(r=>r.status),"validation, avis, sécurité, polling, MySQL et largeurs OK");
    } finally { await browser.close(); }
})().catch(e=>{console.error(e.stack);process.exitCode=1;});
