const assert=require("node:assert/strict");
const {randomUUID}=require("node:crypto");
const {execFileSync}=require("node:child_process");
const base="http://localhost:8081";
async function api(path,{body,token}={}){
    const response=await fetch(base+path,{method:body?"POST":"GET",headers:{"Content-Type":"application/json",...(token?{Authorization:"Bearer "+token}:{})},body:body?JSON.stringify(body):undefined});
    return {status:response.status,data:await response.json()};
}
async function account(firstName){
    const username="ui_client_"+randomUUID().slice(0,12),password=randomUUID();
    const user=await api("/api/auth/register",{body:{firstName,lastName:"Portail",username,password,email:username+"@example.invalid",phone:"22334455"}});
    assert.equal(user.status,201);
    const login=await api("/api/auth/login",{body:{username,password}});
    assert.equal(login.status,200);
    const token=login.data.token;
    assert.equal((await api("/api/test/database",{token})).data.database,"reclamation_test");
    return {username,password,token,id:user.data.id};
}
function sql(statement){
    return execFileSync("C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe",["--host=127.0.0.1","--port=33316","--user=reclamation_test","--database=reclamation_test","--batch","--skip-column-names","-e",statement],{encoding:"utf8"}).trim();
}
async function signIn(page,user){
    await page.goto(base+"/login.html");await page.fill("#username",user.username);await page.fill("#password",user.password);
    await page.locator("button.submit").click();await page.waitForURL("**/client/dashboard.html");await page.locator("#welcome:visible").waitFor();
}
async function layouts(page,name){
    for(const width of [320,375,390,768,1024,1440]){
        await page.setViewportSize({width,height:width===375?812:960});
        const overflow=await page.evaluate(()=>document.documentElement.scrollWidth-innerWidth);
        if(overflow>0){
            const boxes=await page.evaluate(()=>Array.from(document.querySelectorAll("header,main,.user-menu,form,section,.table-wrap,.filter-grid label,.actions,button"))
                .filter(el=>el.getBoundingClientRect().right>innerWidth+1)
                .map(el=>el.tagName+"."+el.className+"="+Math.round(el.getBoundingClientRect().right)));
            throw new Error(name+" déborde de "+overflow+" px à "+width+": "+boxes.join(", "));
        }
        if(width===375){
            await page.locator("#menu-toggle").focus();await page.keyboard.press("Enter");await page.locator("#sidebar:visible").waitFor();
            await page.keyboard.press("Escape");assert.equal(await page.locator("#sidebar").isVisible(),false);
        }
        if(width===375||width===1440){await page.evaluate(()=>document.activeElement.blur());await page.screenshot({path:"docs/screenshots/"+name+"-"+width+".png",fullPage:true});}
    }
}
module.exports={account,signIn,layouts,base,api,sql,assert};
async function staff(name,role){
    const user=await account(name);
    assert.ok(["ADMIN","EMPLOYEE"].includes(role)&&Number.isSafeInteger(user.id)&&/^ui_client_[a-z0-9-]+$/.test(user.username));
    assert.equal(sql("UPDATE app_users SET role='"+role+"' WHERE id="+user.id+" AND username='"+user.username+"' AND role='CLIENT'; SELECT ROW_COUNT()"),"1");
    user.token=(await api("/api/auth/login",{body:{username:user.username,password:user.password}})).data.token;
    return user;
}
async function patch(path,token,body){
    return fetch(base+path,{method:"PATCH",headers:{Authorization:"Bearer "+token,"Content-Type":"application/json"},body:JSON.stringify(body)});
}
module.exports.staff=staff;
module.exports.patch=patch;
