const {chromium}=require("playwright-core");
const {login}=require("./admin-dashboard.cjs");
const {account,staff,base,api,sql,assert,patch,layouts}=require("./client-fixtures.cjs");
const {setTimeout:wait}=require("node:timers/promises");

(async()=>{
    const admin=await staff("Amel","ADMIN"),owner=await account("Sami");
    const author=await staff("Nadia","EMPLOYEE"),target=await staff("Sonia","EMPLOYEE");
    const endpoint="/api/admin/statistics/overview";
    const get=(query,user=admin)=>api(endpoint+"?"+query,{token:user.token});
    for (const user of [owner,author]) assert.equal((await get("",user)).status,403);
    assert.equal((await api(endpoint)).status,401);
    for (const bad of ["period=CUSTOM","period=CUSTOM&from=2022-01-01&to=2024-01-01",
        "period=CUSTOM&from=2021-03-01&to=2021-02-01","from=2025-02-30","category=xyz","employeeId=-1"])
        assert.equal((await get(bad)).status,400);
    const day=sql("SELECT DATE_FORMAT(DATE_SUB(COALESCE(MIN(created_at),NOW()),INTERVAL 4 DAY),'%Y-%m-%d') FROM reclamations");
    assert.match(day,/^\d{4}-\d\d-\d\d$/);
    const period="period=CUSTOM&from="+day+"&to="+day;
    const empty=(await get(period)).data;
    assert.equal(empty.overview.total,0);
    assert.equal(empty.overview.resolutionRate,null);
    assert.equal(empty.overview.medianSeconds,null);
    assert.equal(empty.trends[0].created,0);
    const ids=[];
    for (const hours of [1,3,9,0]) {
        const row=(await api("/api/reclamations",{token:owner.token,body:{
            subject:"Coupure Internet",description:"Ma connexion Internet ne fonctionne plus depuis hier.",category:"INTERNET"
        }})).data;
        assert.ok(Number.isSafeInteger(row.id));
        ids.push(row.id);
        const path="/api/reclamations/"+row.id;
        if(hours) {
            assert.equal((await patch(path+"/assignment",admin.token,{employeeId:author.id})).status,200);
            for(const status of ["IN_PROGRESS","RESOLVED"])
                assert.equal((await patch(path+"/status",author.token,{status})).status,200);
            assert.equal((await patch(path+"/assignment",admin.token,{employeeId:target.id,expectedEmployeeId:author.id})).status,200);
            if(hours===1) assert.equal((await patch(path+"/status",admin.token,{status:"CLOSED"})).status,200);
        }
        // Les dates de cette exécution isolée permettent de vérifier des durées exactes.
        const created="'"+day+" 08:00:00'";
        sql("START TRANSACTION; UPDATE reclamations SET created_at="+created+" WHERE id="+row.id+
            "; UPDATE reclamation_history SET changed_at=DATE_ADD("+created+", INTERVAL (CASE "+
            "WHEN event_type='REASSIGNED' THEN "+(hours*60+1)+" WHEN event_type<>'STATUS_CHANGED' THEN 0 "+
            "WHEN new_status='IN_PROGRESS' THEN 30 WHEN new_status='RESOLVED' THEN "+hours*60+
            " ELSE 120 END) MINUTE) WHERE reclamation_id="+row.id+"; COMMIT");
    }
    const data=(await get(period)).data;
    assert.deepEqual(data.overview,{total:4,resolved:3,closed:1,active:1,unassigned:1,urgent:0,
        resolutionRate:75,meanSeconds:15600,medianSeconds:10800,firstSeconds:1800,over3:1,over7:1,
        over30:Number(sql("SELECT '"+day+" 08:00:00'<DATE_SUB(NOW(),INTERVAL 30 DAY)"))});
    assert.deepEqual(data.trends,[{date:day,created:4,resolved:3,closed:1}]);
    assert.equal(data.categories.INTERNET,4);
    assert.equal(data.priorities.MEDIUM,4);
    assert.equal(data.statuses.RESOLVED,2);
    assert.equal(data.employees.find(u=>u.id===author.id).resolved,3);
    assert.equal(data.employees.find(u=>u.id===target.id).resolved,0);
    assert.equal(data.employees.find(u=>u.id===target.id).assigned,3);
    const filtered=(await get(period+"&status=RESOLVED&priority=MEDIUM&category=INTERNET&employeeId="+target.id)).data;
    assert.equal(filtered.overview.total,2);
    assert.equal(filtered.overview.medianSeconds,21600);
    const durations=sql("SELECT TIMESTAMPDIFF(SECOND,r.created_at,h.changed_at) FROM reclamations r JOIN reclamation_history h ON h.reclamation_id=r.id WHERE r.id IN ("+ids.join(",")+") AND h.event_type='STATUS_CHANGED' AND h.new_status='RESOLVED' ORDER BY 1");
    assert.deepEqual(durations.split(/\s+/).map(Number),[3600,10800,32400]);
    const aiPath="/api/reclamations/"+ids[0]+"/ai-analysis";
    for (let n=0;n<75;n++) {
        if ((await api(aiPath,{token:admin.token})).data.state==="COMPLETED") break;
        await wait(1000);
    }
    sql("UPDATE ai_analyses SET created_at=DATE_SUB(NOW(),INTERVAL 2 MINUTE) WHERE reclamation_id="+ids[0]);
    assert.equal((await api(aiPath,{token:admin.token,body:{}})).status,202);
    for (let n=0;n<90;n++) {
        if (sql("SELECT COUNT(*) FROM ai_analyses WHERE reclamation_id IN ("+ids.join(",")+") AND job_state='COMPLETED'")==="5") break;
        await wait(1000);
    }
    const selected=(await get("employeeId="+target.id)).data;
    assert.equal(selected.ai.totals.total,4);
    assert.equal(selected.ai.totals.claims,3);
    assert.equal(selected.ai.totals.completed,4);
    const start=Date.now();
    const report=(await get("period=LAST_30")).data;
    const latency=Date.now()-start;
    const db=sql("SELECT COUNT(*),COUNT(DISTINCT reclamation_id),SUM(provider='LLM'),SUM(provider='RULE_BASED'),SUM(job_state='FAILED') FROM ai_analyses WHERE created_at>=DATE_SUB(CURRENT_DATE,INTERVAL 29 DAY)").split("\t").map(Number);
    const a=report.ai;
    assert.deepEqual([a.totals.total,a.totals.claims,...["LLM","RULE_BASED"].map(k=>a.providers.find(p=>p.provider===k).volume),a.totals.failed],db);
    for(const [key,unit] of [["TODAY","DAY"],["LAST_7","DAY"],["MONTH","DAY"],["YEAR","MONTH"]]) {
        const sample=(await get("period="+key)).data;
        if (key!=="YEAR") assert.equal(sample.granularity,unit);
        else assert.ok(["DAY","WEEK","MONTH"].includes(sample.granularity));
    }
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
    try {
        const page=await browser.newPage(),errors=[];
        page.on("pageerror",e=>errors.push(e.message));
        await login(page,admin);
        await page.click('a[href="/admin/statistics.html"]');
        await page.waitForSelector("#report:visible");
        await page.waitForSelector("#distributions canvas");
        await layouts(page,"admin-statistiques");
        await page.selectOption("[name=period]","CUSTOM");
        await page.fill("[name=from]",day);
        await page.fill("[name=to]",day);
        await page.waitForFunction(()=>document.querySelector("#metrics strong").textContent==="4");
        await page.selectOption("#status","REJECTED");
        await page.waitForFunction(()=>document.querySelector("#metrics strong").textContent==="0");
        assert.ok((await page.innerText("#metrics")).includes("N/A"));
        assert.deepEqual(errors,[]);
        console.log("Dossiers",ids,"date",day,"IA SQL",db,"réponse ms",latency,"KPI, médianes, attribution, relance, filtres, droits, Chrome OK");
    } finally {await browser.close();}
})().catch(e=>{console.error(e.stack);process.exitCode=1;});
