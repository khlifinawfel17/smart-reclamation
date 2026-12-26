const {chromium}=require("playwright-core");
const {randomUUID}=require("node:crypto");
const {setTimeout:wait}=require("node:timers/promises");
const {account,staff,api,sql,assert,base,patch,signIn}=require("./client-fixtures.cjs");

(async()=>{
    assert.equal(sql("SELECT DATABASE()"),"reclamation_test");
    const client=await account("Sami"),admin=await staff("Leila","ADMIN");
    const username="cycle_"+randomUUID().slice(0,10),password=randomUUID();
    const profile={firstName:"Nour",lastName:"Ben Ali",email:username+"@example.invalid",phone:"22334455"};
    const endpoint="/api/admin/employees";
    assert.equal((await api(endpoint,{token:admin.token,body:{profile,username,password,confirmation:password}})).status,201);
    const emp=(await api(endpoint+"?keyword="+username,{token:admin.token})).data.content[0];
    const agent=(await api("/api/auth/login",{body:{username,password}})).data.token;
    const row=(await api("/api/reclamations",{token:client.token,body:{
        category:"INTERNET",subject:"Coupure Internet depuis trois jours.",
        description:"Ma connexion Internet est coupée depuis trois jours malgré plusieurs redémarrages du modem."
    }})).data;
    assert.ok(Number.isSafeInteger(row.id)&&row.reference);
    const path="/api/reclamations/"+row.id;
    const note=async(token,visibility,content)=>assert.equal((await api(path+"/notes",{token,body:{visibility,content}})).status,201);
    await note(client.token,"PUBLIC","Incident toujours en cours.");
    for(let i=0;i<90;i++){
        const state=(await api(path+"/ai-analysis",{token:admin.token})).data.state;
        if(["FAILED","COMPLETED"].includes(state))break;
        await wait(1000);
    }
    assert.equal(sql("SELECT CONCAT(status,'/',assigned_employee_id IS NULL) FROM reclamations WHERE id="+row.id),"NEW/1");
    assert.equal((await patch(path+"/assignment",admin.token,{employeeId:emp.id,expectedEmployeeId:0})).status,200);
    const ai=(await api(path+"/ai-analysis",{token:agent})).data;
    assert.ok(ai.model==="qwen2.5:1.5b" && ai.summary && ai.sentiment && ai.suggestions.length);
    await note(agent,"INTERNAL","Réservé au service.");
    await note(agent,"PUBLIC","Connexion rétablie.");
    for(const status of ["IN_PROGRESS","RESOLVED","CLOSED"])
        assert.equal((await patch(path+"/status",agent,{status,comment:"Traitement de démonstration"})).status,200);
    const query="?period=TODAY&employeeId="+emp.id;
    const before=Date.now();
    const overview=(await api("/api/admin/statistics/overview"+query,{token:admin.token})).data.overview;
    const elapsed=Date.now()-before;
    assert.deepEqual([overview.total,overview.closed,overview.resolved,overview.active],[1,1,1,0]);
    for(const format of ["pdf","excel"]){
        const res=await fetch(base+"/api/admin/reports/"+format+query+"&type=RECLAMATIONS",{headers:{Authorization:"Bearer "+admin.token}});
        assert.equal(res.status,200);
        assert.ok((await res.arrayBuffer()).byteLength>1000);
    }
    assert.equal(sql("SELECT COUNT(*) FROM reclamation_history WHERE reclamation_id="+row.id+" AND event_type='STATUS_CHANGED'"),"3");
    assert.equal(sql("SELECT status FROM reclamations WHERE id="+row.id),"CLOSED");
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
    try{
        const page=await browser.newPage();
        const start=Date.now();
        await signIn(page,client);
        const dashboard=Date.now()-start;
        await page.goto(base+"/client/reclamation-details.html?id="+row.id);
        await page.waitForSelector("#meta .status-closed");
        assert.equal(await page.innerText("#ref"),row.reference);
        assert.ok((await page.innerText("#notes")).includes("Connexion rétablie."));
        assert.ok(!(await page.innerText("body")).includes("Réservé au service."));
        console.log("Cycle fermé",row.id,"statistiques ms",elapsed,"login + dashboard client ms",dashboard,"IA ms",ai.durationMs);
    }finally{await browser.close();}
})().catch(e=>{console.error(e.stack);process.exitCode=1;});