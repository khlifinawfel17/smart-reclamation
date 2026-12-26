const {chromium}=require("playwright-core");
const {randomUUID}=require("node:crypto");
const {login}=require("./admin-dashboard.cjs");
const {account,staff,base,api,patch,sql,assert,layouts}=require("./client-fixtures.cjs");
(async()=>{
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
    try {
        const admin=await staff("Amel","ADMIN"),other=await staff("Adel","EMPLOYEE"),client=await account("Sami");
        const page=await browser.newPage(),errors=[];
        page.on("pageerror",e=>errors.push(e.message));
        page.setDefaultTimeout(18000);
        const endpoint="/api/admin/employees";
        for (const query of ["size=101","sort=password","page=-1"])
            assert.equal((await api(endpoint+"?"+query,{token:admin.token})).status,400);
        const username="team_"+randomUUID().slice(0,12),password=randomUUID();
        const profile={firstName:"Nour",lastName:"Ben Ali",email:username+"@example.invalid",phone:"22334455"};
        const body={profile,username,password,confirmation:password};
        const create=data=>api(endpoint,{token:admin.token,body:data});
        for (const user of [client,other]) {
            assert.equal((await api(endpoint,{token:user.token})).status,403);
            assert.equal((await api(endpoint,{token:user.token,body})).status,403);
        }
        for (const data of [{...body,role:"ADMIN"},{...body,profile:{...profile,email:"faux"}},{...body,password:"x"},{}])
            assert.equal((await create(data)).status,400);
        await login(page,admin);
        await page.click('a[href="/admin/employees.html"]');
        await page.waitForSelector("#results tbody");
        await page.click("#add");
        for (const [key,value] of Object.entries({...profile,username,password,confirmation:password}))
            await page.fill("#account [name="+key+"]",value);
        await page.click("#account button.action");
        await page.getByText(username,{exact:true}).waitFor();
        const user=(await api(endpoint+"?keyword="+username,{token:admin.token})).data.content[0];
        assert.ok(user.enabled && !("password" in user));
        const id=user.id;
        assert.ok(Number.isSafeInteger(id));
        assert.equal(sql("SELECT COUNT(*) FROM app_users WHERE id="+id+" AND role='EMPLOYEE' AND password LIKE '$2%' AND LENGTH(password)=60"),"1");
        assert.equal((await create(body)).status,409);
        assert.equal((await create({...body,username:username+"x"})).status,409);
        const auth=()=>api("/api/auth/login",{body:{username,password}});
        const employee=(await auth()).data;
        assert.ok(employee.token);
        const target=endpoint+"/"+id;
        assert.equal((await patch(target,admin.token,{...profile,role:"ADMIN"})).status,400);
        assert.equal((await patch(endpoint+"/"+admin.id,admin.token,profile)).status,404);
        await layouts(page,"admin-employes");
        await page.click("#results a");
        await page.waitForSelector("#name:visible");
        await page.fill("#account [name=phone]","22445566");
        await page.click("#account button");
        await page.getByText("Compte mis à jour.",{exact:true}).waitFor();
        assert.equal(sql("SELECT phone FROM employee_profiles WHERE user_id="+id),"22445566");
        await layouts(page,"admin-fiche");
        const toggle=async label=>{
            await page.click("#toggle");
            await page.click('dialog[open] button[value="ok"]');
            await page.getByRole("button",{name:label,exact:true}).waitFor();
        };
        await toggle("Activer");
        assert.ok([401,403].includes((await auth()).status));
        assert.equal((await api("/api/auth/me",{token:employee.token})).status,403);
        const claim=async()=> (await api("/api/reclamations",{token:client.token,body:{
            subject:"Coupure du réseau",description:"Ma connexion Internet est indisponible depuis deux jours.",category:"INTERNET"}})).data;
        const row=await claim(),path="/api/reclamations/"+row.id;
        const assign=(rowId,employeeId,expectedEmployeeId=0)=>patch("/api/reclamations/"+rowId+"/assignment",admin.token,{employeeId,expectedEmployeeId});
        assert.equal((await assign(row.id,id)).status,403);
        assert.equal((await assign(row.id,999999999)).status,404);
        assert.equal((await assign(999999999,other.id)).status,404);
        await toggle("Désactiver");
        await page.goto(base+"/admin/assignments.html?keyword="+row.reference);
        await page.waitForSelector("#results button");
        await layouts(page,"admin-affectations");
        async function choose(value) {
            await page.click("#results button");
            await page.waitForSelector("#confirm:enabled");
            const loads=await page.locator("#employee option").evaluateAll(items=>items.slice(1).map(o=>Number(o.textContent.split(" · ")[1].split(" ")[0])));
            assert.ok(loads.length && loads.every((v,i)=>!i || v>=loads[i-1]));
            assert.equal(await page.inputValue("#employee"),"");
            await page.selectOption("#employee",String(value));
            await page.fill("#assignment-reason","Répartition technique");
            const done=page.waitForResponse(r=>r.url().endsWith(path+"/assignment"));
            await page.click("#confirm");
            assert.equal((await done).status(),200);
            await page.waitForSelector("#assign",{state:"hidden"});
        }
        await choose(id);
        assert.equal(sql("SELECT assigned_employee_id FROM reclamations WHERE id="+row.id),String(id));
        assert.equal((await api(target,{token:admin.token})).data.workload,1);
        assert.equal((await patch(target+"/enabled",admin.token,{enabled:false})).status,409);
        const empPage=await browser.newPage();
        await empPage.goto(base+"/login.html");
        await empPage.fill("#username",username);
        await empPage.fill("#password",password);
        await empPage.click("button.submit");
        await empPage.getByText(row.reference,{exact:true}).waitFor();
        const note=await api(path+"/notes",{token:employee.token,body:{content:"Suivi interne",visibility:"INTERNAL"}});
        assert.equal(note.status,201);
        const analysis=(await api(path+"/ai-analysis",{token:employee.token})).data.id;
        await page.selectOption("[name=assigned]","true");
        await page.getByRole("button",{name:"Réaffecter",exact:true}).waitFor();
        await choose(other.id);
        assert.equal((await api(path,{token:employee.token})).status,403);
        assert.equal((await api(path,{token:other.token})).status,200);
        assert.equal((await api(path+"/notes",{token:other.token})).data[0].id,note.data.id);
        assert.equal((await api(path+"/ai-analysis",{token:other.token})).data.id,analysis);
        const history=(await api(path+"/history",{token:admin.token})).data.at(-1);
        assert.equal(history.oldValue,String(id));
        assert.equal(history.newValue,String(other.id));
        assert.ok(history.comment.includes("Répartition technique"));
        const second=await claim();
        const results=await Promise.all([assign(second.id,id),assign(second.id,other.id)]);
        assert.deepEqual(results.map(r=>r.status).sort(),[200,409]);
        for (const status of ["REJECTED","CLOSED"])
            assert.equal((await patch(path+"/status",admin.token,{status})).status,200);
        assert.equal((await assign(row.id,id,other.id)).status,409);
        assert.equal(sql("SELECT COUNT(*) FROM employee_audit WHERE employee_id="+id+" AND admin_id="+admin.id),"4");
        assert.deepEqual(errors,[]);
        console.log("Employé",id,"dossier",row.id,"concurrence",second.id,"création, BCrypt, validation, droits, état, transfert, IA, historique et six largeurs OK");
    } finally { await browser.close(); }
})().catch(e=>{console.error(e.stack);process.exitCode=1;});
