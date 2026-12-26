const {chromium}=require("playwright-core");
const {account,staff,base,api,sql,assert,layouts}=require("./client-fixtures.cjs");
async function login(page,user) {
    await page.goto(base+"/login.html");
    await page.fill("#username",user.username);
    await page.fill("#password",user.password);
    await page.click("button.submit");
    await page.waitForURL("**/admin/dashboard.html");
    await page.waitForSelector("#welcome:visible");
}
module.exports={login};

async function test() {
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
    try {
        const page=await browser.newPage(),errors=[];
        page.on("pageerror",e=>errors.push(e.message));
        const client=await account("Sami"),employee=await staff("Sonia","EMPLOYEE"),admin=await staff("Amel","ADMIN");
        const path="/api/admin/dashboard";
        for (const user of [client,employee]) assert.equal((await api(path,{token:user.token})).status,403);
        assert.equal((await api(path)).status,401);
        const {data,status}=await api(path,{token:admin.token});
        assert.equal(status,200);
        assert.equal(Object.keys(data.days).length,7);
        const expected=sql("SELECT COUNT(*),SUM(status='NEW'),SUM(status='IN_PROGRESS'),SUM(status='WAITING'),SUM(status='RESOLVED'),SUM(assigned_employee_id IS NULL),SUM(priority IN ('HIGH','CRITICAL')),(SELECT COUNT(*) FROM clients),(SELECT COUNT(*) FROM app_users WHERE role='EMPLOYEE' AND enabled=1) FROM reclamations").split("\t");
        assert.equal(data.analyses.total,Number(sql("SELECT COUNT(*) FROM ai_analyses")));
        await login(page,admin);
        assert.deepEqual(await page.locator("#metrics strong").allTextContents(),expected);
        assert.equal(await page.locator("canvas").count(),4);
        for (const id of ["events","team","urgent","unassigned","analyses"]) await page.waitForSelector("#"+id+" tbody tr");
        await layouts(page,"admin-dashboard");
        await page.route("**/api/admin/dashboard",route=>route.abort(),{times:1});
        await page.click("#refresh");
        await page.waitForSelector("#retry:visible");
        await page.click("#retry");
        await page.waitForSelector("#welcome:visible");
        await page.route("**/api/admin/dashboard",async route=>{
            const response=await route.fetch();
            const result=await response.json();
            await route.fulfill({response,json:{...result,team:[],events:[],category:{}}});
        },{times:1});
        await page.reload();
        await page.waitForSelector("#team p");
        await page.click("#logout");
        await page.waitForURL("**/login.html");
        await login(page,admin);
        await page.clock.setFixedTime(new Date(Date.now()+86400000));
        await page.reload();
        await page.waitForURL("**/login.html?session=expired");
        assert.deepEqual(errors,[]);
        console.log("Dashboard, 9 compteurs SQL",expected.join("/"),"IA, graphiques, rôles, réseau, état vide simulé, expiration et largeurs OK");
    } finally { await browser.close(); }
}
if (require.main===module) test().catch(e=>{console.error(e.stack);process.exitCode=1;});
