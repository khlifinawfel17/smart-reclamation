const {chromium}=require("playwright-core");
const {account,signIn,layouts,base,api,sql,assert}=require("./client-fixtures.cjs");
(async()=>{
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH,headless:true});
    try{
        const page=await browser.newPage(),errors=[];page.on("pageerror",e=>errors.push(e.message));
        const client=await account("Inès"),other=await account("Ali");
        await signIn(page,client);
        await page.goto(base+"/client/reclamations.html");await page.locator("#empty:visible").waitFor();
        const created=[];
        for(const [category,subject] of [["INTERNET","Coupure Internet"],["FACTURATION","Montant facturé"]]){
            await page.goto(base+"/client/new-reclamation.html");await page.locator("#claim:visible").waitFor();
            await page.locator("#send").click();
            assert.ok(await page.locator("#subject-error").textContent());assert.ok(await page.locator("#category-error").textContent());
            await page.fill("#subject",subject);await page.selectOption("#category",category);
            await page.fill("#description","court");await page.locator("#send").click();assert.ok(await page.locator("#description-error").textContent());
            await page.fill("#description","Ma connexion Internet est interrompue depuis trois jours malgré plusieurs redémarrages du modem.");
            if(category==="INTERNET")await layouts(page,"client-depot");
            const response=page.waitForResponse(r=>r.url()===base+"/api/reclamations"&&r.request().method()==="POST");
            await page.locator("#claim").evaluate(form=>{form.requestSubmit();form.requestSubmit();});
            const result=await response;assert.equal(result.status(),201);const row=await result.json();created.push(row);
            await page.locator("#receipt:visible").waitFor();assert.ok((await page.locator("#receipt").textContent()).includes(row.reference));
            assert.equal(row.status,"NEW");assert.equal(row.priority,"MEDIUM");
            await page.locator("#follow").click();await page.locator("#timeline li").first().waitFor();assert.equal(await page.locator("#ref").textContent(),row.reference);
        }
        const row=created[0];assert.notEqual(row.reference,created[1].reference);
        const profile=(await api("/api/clients/me",{token:client.token})).data;
        const provider=process.env.EXPECTED_AI_PROVIDER || "RULE_BASED";
        assert.ok(["LLM","RULE_BASED"].includes(provider));
        for(const item of created){
            assert.ok(Number.isSafeInteger(item.id));assert.ok(Number.isSafeInteger(profile.id));
            let state="";
            for(let i=0;i<120;i++){
                state=sql("SELECT CONCAT(r.client_id,'/',r.status,'/',r.priority,'/',a.provider,'/',a.job_state) FROM reclamations r JOIN ai_analyses a ON a.reclamation_id=r.id WHERE r.id="+item.id);
                if(state.endsWith("/"+provider+"/COMPLETED"))break;
                await new Promise(resolve=>setTimeout(resolve,1000));
            }
            assert.equal(state,profile.id+"/NEW/MEDIUM/"+provider+"/COMPLETED");
            assert.equal(sql("SELECT COUNT(*) FROM reclamation_history WHERE event_type='CREATED' AND reclamation_id="+item.id),"1");
        }
        await page.goto(base+"/client/dashboard.html");await page.locator("#welcome:visible").waitFor();assert.equal(await page.locator("#total").textContent(),"2");
        await page.locator("#all-link").click();await page.locator("#welcome:visible").waitFor();
        await page.fill("[name=keyword]",row.reference);await page.waitForFunction(()=>document.querySelectorAll("#rows tr").length===1);
        assert.ok((await page.locator("#rows").textContent()).includes(row.subject));
        await page.fill("[name=keyword]","Montant facturé");await page.selectOption("[name=category]","FACTURATION");await page.selectOption("[name=status]","NEW");
        await page.waitForFunction(()=>document.querySelector("#rows").textContent.includes("Montant facturé"));
        await layouts(page,"client-liste");
        await page.locator(".view-case").click();await page.locator("#timeline li").first().waitFor();
        await page.fill("#content","   ");await page.locator("#send").click();await page.locator("#notice:visible").waitFor();
        await page.fill("#content","Merci de vérifier le montant <test>.");await page.locator("#send").click();
        await page.locator(".note").filter({hasText:"<test>"}).waitFor();assert.equal(await page.locator("test").count(),0);
        await page.locator("#refresh").click();await layouts(page,"client-suivi");
        const scope="/api/reclamations/"+row.id;
        for(const suffix of ["","/history","/notes","/ai-analysis"])assert.equal((await api(scope+suffix,{token:other.token})).status,403);
        assert.equal((await api(scope+"/notes",{body:{visibility:"INTERNAL",content:"Privé"},token:client.token})).status,403);
        assert.equal((await api(scope)).status,401);
        await page.goto(base+"/client/profile.html");await page.locator("#profile-form:visible").waitFor();await page.fill("#firstName","Lina");
        await page.locator("#profile-form button").click();await page.waitForFunction(()=>document.querySelector("#full-name").textContent.includes("Lina"));
        assert.equal((await api("/api/clients/me",{token:client.token})).data.firstName,"Lina");
        await layouts(page,"client-profil");assert.deepEqual(errors,[]);
        console.log("Dépôt, double soumission, suivi et profil validés. Dossiers de test : "+created.map(r=>r.reference).join(", "));
    }finally{await browser.close();}
})().catch(e=>{console.error(e.message);process.exitCode=1;});
