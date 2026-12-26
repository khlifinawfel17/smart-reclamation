const {chromium} = require("playwright-core");
const {account,staff,patch,api,sql,assert,base,layouts} = require("./client-fixtures.cjs");

(async () => {
    const browser = await chromium.launch({executablePath:process.env.CHROME_PATH});
    try {
        const owner = await account("Sami");
        const emp = await staff("Meriem","EMPLOYEE");
        const other = await staff("Nabil","EMPLOYEE");
        const admin = await staff("Admin","ADMIN");
        const row = (await api("/api/reclamations",{token:owner.token,body:{
            subject:"Coupure de connexion", category:"AUTRE",
            description:"Ma connexion Internet est coupée depuis trois jours. Le modem ne se synchronise plus."
        }})).data;
        assert.ok(Number.isSafeInteger(row.id));
        const path = "/api/reclamations/"+row.id;
        const assign = user => patch(path+"/assignment",admin.token,{employeeId:user.id});
        const status = (user,value,expectedStatus) => patch(path+"/status",user.token,{status:value,expectedStatus});
        assert.equal((await assign(emp)).status,200);
        assert.equal((await api(path,{token:other.token})).status,403);
        assert.equal((await status(other,"IN_PROGRESS")).status,403);
        assert.equal((await status(owner,"IN_PROGRESS")).status,403);
        assert.equal((await status(emp,"RESOLVED")).status,409);
        assert.equal((await status(emp,"IN_PROGRESS","WAITING")).status,409);
        for (const content of ["  ","x".repeat(2001)]) {
            assert.equal((await api(path+"/notes",{token:emp.token,body:{visibility:"PUBLIC",content}})).status,400);
        }
        const page = await browser.newPage();
        const errors = [];
        page.on("pageerror",e => errors.push(e.message));
        page.setDefaultTimeout(12000);
        await page.goto(base+"/login.html");
        await page.fill("#username",emp.username);
        await page.fill("#password",emp.password);
        await page.click("button.submit");
        await page.click("#recent-rows a");
        await page.waitForSelector("#welcome:visible");
        assert.ok((await page.innerText("#contact")).includes(owner.username));
        async function transition(label,reason) {
            await page.getByRole("button",{name:label,exact:true}).click();
            if (reason) await page.fill("#reason",reason);
            await page.click("#change .action");
        }
        await transition("Prendre en charge");
        await page.waitForSelector("#meta .status-in_progress");
        for (const [type,content] of [["PUBLIC","Vérification de la ligne en cours."],["INTERNAL","Diagnostic <img src=x> réservé"]]) {
            const form = page.locator("[data-visibility="+type+"]");
            await form.locator("textarea").fill(content);
            await form.locator("button").click();
            await page.waitForSelector("#"+type+" article");
        }
        assert.equal(await page.locator("#INTERNAL img").count(),0);
        const notes = (await api(path+"/notes",{token:owner.token})).data;
        assert.deepEqual(notes.map(n=>n.visibility),["PUBLIC"]);
        assert.ok(!(await api(path+"/history",{token:owner.token})).data.some(e=>e.eventType==="INTERNAL_NOTE_ADDED"));
        await layouts(page,"employe-traitement");
        await transition("Marquer comme résolue","Synchronisation rétablie.");
        await page.waitForSelector("#meta .status-resolved");
        assert.ok((await page.innerText("#timeline")).includes("Synchronisation rétablie."));
        assert.equal(sql("SELECT COUNT(*) FROM reclamation_history WHERE reclamation_id="+row.id+" AND changed_by_id="+emp.id+" AND changed_at IS NOT NULL AND old_status='IN_PROGRESS' AND new_status='RESOLVED'"),"1");
        assert.equal(sql("SELECT COUNT(*) FROM reclamation_notes WHERE reclamation_id="+row.id),"2");
        await page.goto(base+"/employee/dashboard.html");
        await page.waitForFunction(()=>document.querySelector("#resolved")?.textContent==="1");
        await page.goto(base+"/employee/reclamations.html");
        await page.click("#rows a");
        await page.waitForSelector("#meta .status-resolved");
        assert.equal((await assign(other)).status,200);
        await transition("Clôturer");
        await page.waitForSelector("#retry:visible");
        assert.equal(await page.isVisible("#welcome"),false);
        assert.equal(sql("SELECT status FROM reclamations WHERE id="+row.id),"RESOLVED");
        await page.evaluate(()=>sessionStorage.setItem("sr.token","expired"));
        await page.reload();
        await page.waitForURL("**/login.html*");
        assert.deepEqual(errors,[]);
        console.log("Traitement, historique, confidentialité, MySQL, réaffectation, expiration et six largeurs OK",row.id);
    } finally { await browser.close(); }
})().catch(e=>{console.error(e.stack);process.exitCode=1;});
