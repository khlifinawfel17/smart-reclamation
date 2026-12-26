// Test local sur reclamation_test uniquement. Les comptes sont créés par l’API réelle.
const {chromium}=require("playwright-core");
const {execFileSync}=require("node:child_process");
const {randomUUID}=require("node:crypto");
const assert=require("node:assert/strict");
const base="http://localhost:8081", key=randomUUID().replaceAll("-","").slice(0,14);
const secret=randomUUID(), username="ui_client_"+key;
const mysql="C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe";
function profile(name){return {firstName:"Essai",lastName:"Portail",username:name,email:name+"@example.invalid",phone:"22334455",password:secret};}
async function http(path,body,token){
    const response=await fetch(base+path,{method:body?"POST":"GET",headers:{"Content-Type":"application/json",...(token?{Authorization:"Bearer "+token}:{})},body:body?JSON.stringify(body):undefined});
    return {code:response.status,data:await response.json()};
}
async function prepare(name,role,disabled=false){
    const user=await http("/api/auth/register",profile(name));
    assert.equal(user.code,201);
    assert.equal(user.data.role,"CLIENT");
    const id=user.data.id;
    assert.ok(Number.isSafeInteger(id));
    assert.ok(["ADMIN","EMPLOYEE","CLIENT"].includes(role));
    assert.match(name,/^ui_[a-z0-9_]+$/);
    const sql="UPDATE app_users SET role='"+role+"',enabled="+(disabled?0:1)+" WHERE id="+id+" AND username='"+name+"' AND email='"+name+"@example.invalid' AND role='CLIENT'; SELECT ROW_COUNT();";
    const count=execFileSync(mysql,["--host=127.0.0.1","--port=33316","--database=reclamation_test","--user=reclamation_test","--batch","--skip-column-names","-e",sql],{encoding:"utf8"});
    assert.equal(count.trim(),"1");
}
(async()=>{
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH,headless:true});
    const context=await browser.newContext(),page=await context.newPage();
    const errors=[];
    page.on("pageerror",err=>errors.push(err.name));
    const goto=p=>page.goto(base+p);
    const submit=()=>page.locator("button.submit").click();
    const waitMessage=text=>page.locator("#notice").filter({hasText:text}).waitFor();
    const fill=async data=>{for(const [name,value] of Object.entries(data))await page.locator("#"+name).fill(value);};
    const login=async(name,pwd=secret)=>{await goto("/login.html");await fill({username:name,password:pwd});await submit();};
    try{
        await goto("/admin/dashboard.html");await page.waitForURL("**/login.html");
        await goto("/register.html");await submit();
        assert.equal(await page.locator("input[aria-invalid=true]").count(),7);
        const client=profile(username);
        await fill({...client,email:"invalide",phone:"123",password:"court",confirm:"autre"});
        await submit();assert.equal(await page.locator("input[aria-invalid=true]").count(),4);
        await fill({...client,confirm:secret});
        await page.locator("[data-toggle=password]").click();assert.equal(await page.locator("#password").getAttribute("type"),"text");
        await page.locator("[data-toggle=password]").click();
        await submit();await page.waitForURL("**/login.html?created=1");await waitMessage("compte a été créé");
        await submit();assert.equal(await page.locator("input[aria-invalid=true]").count(),2);
        console.log("Inscription et validations locales OK");
        await login(username,"mot-de-passe-incorrect");await waitMessage("incorrect");
        await login(username);await page.waitForURL("**/client/dashboard.html");
        await page.locator("#welcome:visible").waitFor();
        const identity=await page.evaluate(async()=>{const {request}=await import("/js/api.js");return (await request("/api/test/database")).database;});
        assert.equal(identity,"reclamation_test");
        assert.equal(await page.evaluate(()=>localStorage.length),0);
        await page.reload();await page.locator("#welcome:visible").waitFor();
        await goto("/admin/dashboard.html");await page.waitForURL("**/client/dashboard.html");
        await page.locator("#logout").click();await page.waitForURL("**/login.html");
        assert.equal(await page.evaluate(()=>sessionStorage.getItem("sr.token")),null);
        for(const [field,value] of [["username",username],["email",client.email]]){
            await goto("/register.html");
            const other=profile("ui_other_"+key);
            await fill({...other,[field]:value,confirm:secret});await submit();await waitMessage("déjà utilisé");
        }
        const extra=await http("/api/auth/register",{...profile("ui_extra_"+key),role:"ADMIN"});
        assert.equal(extra.code,201);assert.equal(extra.data.role,"CLIENT");
        for(const [role,space] of [["EMPLOYEE","employee"],["ADMIN","admin"]]){
            const name="ui_"+space+"_"+key;
            await prepare(name,role);await login(name);await page.waitForURL("**/"+space+"/dashboard.html");
            await page.locator("#welcome:visible").waitFor();assert.equal(await page.locator("#full-name").textContent(),"Essai Portail");
            await page.locator("#logout").click();await page.waitForURL("**/login.html");
        }
        const disabled="ui_disabled_"+key;
        await prepare(disabled,"CLIENT",true);await login(disabled);await waitMessage("désactivé");
        console.log("Doublons, rôle imposé, trois rôles, rechargement, accès et déconnexion OK");
        await goto("/login.html");await fill({username,password:secret});
        await context.setOffline(true);await submit();await waitMessage("Impossible de contacter");await context.setOffline(false);
        // Corrompre uniquement le corps reçu pour éprouver le chemin d’erreur du navigateur.
        await page.route("**/api/auth/login",async route=>{
            const actual=await route.fetch();
            await route.fulfill({response:actual,body:"{"});
        });
        await submit();await waitMessage("illisible");await page.unroute("**/api/auth/login");
        let release;
        const hold=new Promise(resolve=>{release=resolve;});
        await page.route("**/api/auth/login",async route=>{await hold;await route.continue();});
        await submit();assert.equal(await page.locator(".submit").isDisabled(),true);
        assert.equal(await page.locator(".spin").isVisible(),true);
        release();await page.waitForURL("**/client/dashboard.html");
        await page.locator("#welcome:visible").waitFor();
        await page.clock.install();
        await page.reload();await page.locator("#welcome:visible").waitFor();
        await page.clock.fastForward(3660000);
        await page.waitForURL("**/login.html?session=expired");await waitMessage("session a expiré");
        assert.deepEqual(errors,[]);
        console.log("Erreurs réseau et format, chargement, expiration et console JavaScript OK");
    }finally{await browser.close();}
})().catch(err=>{console.error(err.message);process.exitCode=1;});
