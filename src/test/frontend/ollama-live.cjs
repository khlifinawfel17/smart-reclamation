const {chromium} = require("playwright-core");
const {account,staff,patch,base,api,sql,assert} = require("./client-fixtures.cjs");
const {setTimeout:wait} = require("node:timers/promises");

async function run() {
    assert.equal(sql("SELECT DATABASE()"),"reclamation_test");
    const owner = await account("Sami");
    const agent = await staff("Meriem","EMPLOYEE");
    const admin = await staff("Amel","ADMIN");
    const samples = [
        ["INTERNET","Coupure Internet depuis trois jours.","Ma connexion Internet est coupée depuis trois jours malgré plusieurs redémarrages du modem."],
        ["FACTURATION","Montant incorrect","Ma dernière facture contient des frais supplémentaires que je ne comprends pas."],
        ["ABONNEMENT","Information sur mon abonnement","Je souhaite obtenir des informations sur les nouvelles offres."],
        ["RECHARGE","Recharge de crédit","Ma recharge de crédit ne fonctionne plus depuis hier."]
    ];
    let first;
    for (const [category,subject,description] of samples) {
        const start = Date.now();
        const response = await api("/api/reclamations",{token:owner.token,body:{category,subject,description}});
        assert.equal(response.status,201);
        const depositMs = Date.now()-start;
        const row = response.data;
        assert.ok(Number.isSafeInteger(row.id));
        const path = "/api/reclamations/"+row.id;
        const states = new Set();
        let analysis;
        do {
            const result = await api(path+"/ai-analysis",{token:admin.token});
            assert.equal(result.status,200);
            analysis = result.data;
            states.add(analysis.state);
            if (["COMPLETED","FAILED"].includes(analysis.state)) break;
            await wait(400);
        } while (Date.now()-start < 100000);
        const elapsedMs = Date.now()-start;
        const stored = sql("SELECT CONCAT_WS('/',r.status,r.priority,r.category,r.assigned_employee_id IS NULL,a.provider,a.model,a.job_state,a.duration_ms,a.started_at IS NOT NULL,a.generated_at IS NOT NULL) FROM reclamations r JOIN ai_analyses a ON a.reclamation_id=r.id WHERE r.id="+row.id);
        console.log(JSON.stringify({category,depositMs,elapsedMs,states:[...states],stored,analysis}));
        assert.equal(stored,["NEW",row.priority,category,1,"LLM","qwen2.5:1.5b","COMPLETED",analysis.durationMs,1,1].join("/"));
        assert.equal(analysis.acceptedAt,null);
        assert.equal(sql("SELECT COUNT(*) FROM reclamation_history WHERE reclamation_id="+row.id+" AND event_type<>'CREATED'"),"0");
        if (!first) first={row,analysis,path};
    }
    const {row,analysis,path}=first;
    assert.equal((await patch(path+"/assignment",admin.token,{employeeId:agent.id,expectedEmployeeId:0})).status,200);
    assert.equal((await api(path+"/ai-analysis",{token:owner.token})).status,403);
    assert.equal((await api(path+"/ai-analysis",{token:agent.token})).data.id,analysis.id);
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
    try {
        const page=await browser.newPage({viewport:{width:1440,height:960}});
        const errors=[];
        page.on("pageerror",e=>errors.push(e.message));
        await page.goto(base+"/login.html");
        await page.fill("#username",agent.username);
        await page.fill("#password",agent.password);
        await page.click("button.submit");
        await page.getByText(row.reference,{exact:true}).last().click();
        await page.waitForSelector("#analysis li");
        const text=await page.innerText("#analysis");
        const sentiments={POSITIVE:"Positif",NEUTRAL:"Neutre",NEGATIVE:"Négatif",VERY_NEGATIVE:"Très négatif",UNKNOWN:"Indéterminé"};
        for (const value of ["LLM local — Ollama",analysis.model,analysis.summary,"Internet","Haute",
            sentiments[analysis.sentiment],...analysis.keywords,...analysis.suggestions]) assert.ok(value && text.includes(value),value);
        assert.deepEqual(errors,[]);
        await page.screenshot({path:"docs/screenshots/ollama-employe.png",fullPage:true});
        console.log("Chrome OK",row.reference,"analyse",analysis.id);
    } finally { await browser.close(); }
}
run().catch(error=>{console.error(error.stack);process.exitCode=1;});
