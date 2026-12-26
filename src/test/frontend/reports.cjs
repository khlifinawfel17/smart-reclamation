const {chromium}=require("playwright-core");
const {login}=require("./admin-dashboard.cjs");
const {account,staff,base,api,sql,assert,layouts}=require("./client-fixtures.cjs");
const fs=require("node:fs");

(async()=>{
    const admin=await staff("Amel","ADMIN"),client=await account("Sami"),employee=await staff("Ali","EMPLOYEE");
    const root="/api/admin/reports/",token=admin.token;
    const get=(q)=>api(root+"preview?"+q,{token});
    for(const path of ["preview","pdf","excel"]){
        for(const user of [client,employee,{}]){
            const response=await fetch(base+root+path+"?type=IA",{headers:user.token?{Authorization:"Bearer "+user.token}:{}});
            assert.equal(response.status,user.token?403:401);
        }
    }
    for(const q of ["type=ERR","type=IA&from=2025-02-30","type=EMPLOYES&period=CUSTOM","type=IA&employeeId=-1"])
        assert.equal((await get(q)).status,400);
    const empty="type=RECLAMATIONS&period=CUSTOM&from=2001-01-01&to=2001-01-01";
    assert.equal((await get(empty)).data.sections[0].rows[5][1],null);
    const filters="period=LAST_7&category=INTERNET&status=NEW&priority=HIGH&employeeId="+employee.id;
    assert.equal((await get("type=RECLAMATIONS&"+filters)).data.sections[0].rows[0][1],
        (await api("/api/admin/statistics/overview?"+filters,{token})).data.overview.total);
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
    try{
        const page=await browser.newPage({isMobile:true,hasTouch:true}),errors=[];
        page.on("pageerror",e=>errors.push(e.message));
        await login(page,admin);
        await page.goto(base+"/admin/reports.html");
        await page.waitForSelector("#report:visible",{timeout:10000});
        await layouts(page,"admin-rapports");
        await page.setViewportSize({width:375,height:812});
        const output=process.env.REPORT_DIR || "docs/demo";
        fs.mkdirSync(output,{recursive:true});
        for(const [type,query] of Object.entries({
            RECLAMATIONS:"select count(*) from reclamations where created_at>=current_date - interval 29 day",
            EMPLOYES:"select count(*) from app_users where role='EMPLOYEE' and enabled=1",
            IA:"select count(*) from ai_analyses where created_at>=current_date - interval 29 day"})){
            const view=page.waitForResponse(r=>r.url().includes("/reports/preview?")&&r.url().includes("type="+type));
            await page.selectOption("[name=type]",type);
            const response=await view;
            assert.equal(response.status(),200);
            const data=await response.json(),count=sql(query);
            assert.match(count,/^[0-9]+$/,type+" : résultat SQL non numérique");
            const expected=Number(count);
            assert.equal(data.sections[0].rows[0][1],expected);
            await page.waitForSelector("#report:visible");
            for(const format of ["pdf","excel"]){
                const start=Date.now();
                const [download,res]=await Promise.all([page.waitForEvent("download"),
                    page.waitForResponse(r=>r.url().includes("/reports/"+format+"?")),page.click("#"+format)]);
                assert.match(res.headers()["cache-control"],/no-store/);
                assert.ok(!res.url().includes(token));
                const name=download.suggestedFilename();
                assert.ok(name.endsWith(format==="pdf"?".pdf":".xlsx"));
                await download.saveAs(output+"/"+name);
                console.log(name,expected,Date.now()-start,"ms");
            }
        }
        assert.deepEqual(errors,[]);
    }finally{await browser.close();}
})().catch(e=>{console.error(e.stack);process.exitCode=1;});