const {chromium}=require("playwright-core");
const {login}=require("./admin-dashboard.cjs");
const {account,staff,base,api,sql,assert,patch,layouts}=require("./client-fixtures.cjs");

(async()=>{
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
    try {
        const admin=await staff("Amel","ADMIN"),client=await account("Sami");
        const first=await staff("Nadia","EMPLOYEE"),second=await staff("Rami","EMPLOYEE");
        const row=(await api("/api/reclamations",{token:client.token,body:{
            subject:"Coupure Internet",category:"AUTRE",description:"Ma connexion Internet ne fonctionne plus depuis trois jours."
        }})).data;
        assert.ok(Number.isSafeInteger(row.id));
        const path="/api/reclamations/"+row.id;
        sql("UPDATE reclamations SET created_at=DATE_SUB(NOW(),INTERVAL 9 DAY) WHERE id="+row.id);
        for(const user of [client,first]) {
            assert.equal((await api("/api/reclamations?olderThanDays=3",{token:user.token})).status,403);
            assert.equal((await api("/api/admin/dashboard",{token:user.token})).status,403);
        }
        assert.equal((await patch(path+"/status",admin.token,{status:"CLOSED"})).status,409);
        const page=await browser.newPage(),errors=[];
        page.on("pageerror",e=>errors.push(e.message));
        page.setDefaultTimeout(18000);
        await login(page,admin);
        await page.click('a[href="/admin/reclamations.html"]');
        await page.waitForSelector("#next:enabled");
        await page.click("#next");
        await page.waitForFunction(()=>document.querySelector("#count").textContent.includes("2 /"));
        await page.fill("[name=keyword]","Sami Portail");
        await page.selectOption("[name=sort]","priority,desc");
        await page.waitForResponse(r=>r.url().includes("keyword=Sami") && r.url().includes("priority"));
        await page.waitForSelector("#results tbody");
        assert.ok((await page.innerText("#results")).includes("Sami Portail"));
        await page.fill("[name=keyword]",row.reference);
        for (const [name,value] of Object.entries({assigned:"false",category:"AUTRE",status:"NEW",priority:"MEDIUM",olderThanDays:"7"}))
            await page.selectOption("[name="+name+"]",value);
        await page.getByText(row.reference,{exact:true}).waitFor();
        await layouts(page,"admin-reclamations");
        await page.click("#results a");
        await page.waitForSelector("#analysis li",{timeout:120000});
        assert.ok((await page.innerText("#analysis")).includes("LLM local"));
        await layouts(page,"admin-dossier");
        async function assign(user) {
            await page.click("#assignment button");
            await page.waitForSelector("#confirm:enabled");
            await page.selectOption("#employee",String(user.id));
            await page.click("#confirm");
            await page.waitForFunction(name=>document.querySelector("#assignment").textContent.includes(name),user===first?"Nadia":"Rami");
        }
        await assign(first);
        await assign(second);
        await page.fill('[data-visibility="INTERNAL"] textarea',"Diagnostic réservé");
        await page.click('[data-visibility="INTERNAL"] button');
        await page.waitForSelector("#INTERNAL article");
        assert.equal((await api(path+"/notes",{token:client.token})).data.length,0);
        await page.getByText("Accepter la suggestion",{exact:true}).click();
        await page.click('dialog[open] button[value="ok"]');
        await page.waitForSelector("#meta .priority-high");
        for (const [name,status] of [["Prendre en charge","in_progress"],["Marquer comme résolue","resolved"],["Clôturer","closed"]]) {
            await page.getByRole("button",{name,exact:true}).click();
            await page.fill("#reason","Vérification du dossier");
            await page.click("#change button");
            await page.waitForSelector("#meta .status-"+status);
        }
        assert.equal(sql("SELECT CONCAT(status,'/',priority,'/',assigned_employee_id) FROM reclamations WHERE id="+row.id),"CLOSED/HIGH/"+second.id);
        assert.equal(sql("SELECT COUNT(*) FROM reclamation_history WHERE reclamation_id="+row.id+" AND event_type IN ('STATUS_CHANGED','AI_REVIEWED','ASSIGNED','REASSIGNED')"),"6");
        assert.equal((await api("/api/reclamations?olderThanDays=7&keyword="+row.reference,{token:admin.token})).data.totalElements,0);
        assert.equal((await patch(path+"/status",admin.token,{status:"IN_PROGRESS"})).status,409);
        await page.clock.setFixedTime(new Date(Date.now()+86400000));
        await page.reload();
        await page.waitForURL("**/login.html?session=expired");
        assert.deepEqual(errors,[]);
        console.log("Dossier",row.id,"filtres, pagination, IA, priorité, transfert, notes, clôture, accès, expiration et largeurs OK");
    } finally {await browser.close();}
})().catch(e=>{console.error(e.stack);process.exitCode=1;});
