const {chromium}=require("playwright-core");
const {randomUUID}=require("node:crypto");
const {base,assert,sql,staff,signIn}=require("./client-fixtures.cjs");
const {login}=require("./admin-dashboard.cjs");
const message="Veuillez saisir un numéro de téléphone tunisien valide à 8 chiffres.";
const footer="Smart Réclamation — Gestion intelligente des réclamations";
const local="22123456",prefixed="+216"+local;
const identity=()=>{
    const username="ui_tel_"+randomUUID().slice(0,12);
    return {username,firstName:"Lina",lastName:"Test",email:username+"@example.invalid",password:randomUUID()};
};

async function checkPhones(page,selector){
    const form=page.locator(selector),field=form.locator("[name=phone]");
    assert.equal(await field.getAttribute("inputmode"),"tel");
    assert.equal(await field.getAttribute("placeholder"),"Numéro de téléphone");
    for(const phone of ["2212345","221234567","abcdefgh"]){
        await field.fill(phone);
        if(selector==="#register"){
            await form.locator(".submit").click();
            assert.equal(await page.innerText("#phone-error"),message);
        }else{
            assert.equal(await field.evaluate(el=>el.checkValidity()),false);
            assert.equal(await field.evaluate(el=>el.validationMessage),message);
        }
    }
    for(const phone of [local,prefixed]){
        await field.fill(phone);
        assert.ok(await field.evaluate(el=>el.checkValidity()));
    }
    for(const width of [320,375,390,768,1024,1440]){
        await page.setViewportSize({width,height:830});
        assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),selector+" "+width);
    }
}

(async()=>{
    assert.equal(sql("SELECT DATABASE()"),"reclamation_test");
    const admin=await staff("Nour","ADMIN");
    const browser=await chromium.launch({executablePath:process.env.CHROME_PATH});
    try{
        const page=await browser.newPage(),errors=[];
        page.setDefaultTimeout(30000);
        page.on("pageerror",e=>{errors.push(e.message);console.error(e.name,e.message);});
        for(const path of ["/","/login.html","/register.html"]){
            await page.goto(base+path);
            assert.ok((await page.innerText("footer")).includes(footer));
        }
        const user=identity();
        for(const [key,value] of Object.entries({...user,confirm:user.password}))
            await page.fill("#register [name="+key+"]",value);
        await checkPhones(page,"#register");
        await page.click("#register .submit");
        await page.waitForURL("**/login.html?created=1");
        await signIn(page,user);
        await page.goto(base+"/client/profile.html");
        await page.waitForSelector("#profile-form:visible");
        assert.equal(await page.inputValue("#phone"),local);
        await checkPhones(page,"#profile-form");
        await page.click("#profile-form button");
        await page.getByText("Coordonnées enregistrées.",{exact:true}).waitFor();
        assert.equal(await page.inputValue("#phone"),local);
        console.log("Inscription, profil et pieds de page OK");
        await page.click("#logout");
        await page.waitForURL("**/login.html");
        await login(page,admin);
        await page.goto(base+"/admin/employees.html");
        await page.click("#add");
        const employee=identity();
        for(const [key,value] of Object.entries({...employee,confirmation:employee.password}))
            await page.fill("#account [name="+key+"]",value);
        await checkPhones(page,"#account");
        await page.click("#account button.action");
        await page.getByText(employee.username,{exact:true}).waitFor();
        await page.click("#results a");
        await page.waitForSelector("#name:visible");
        assert.equal(await page.inputValue("#account [name=phone]"),local);
        await checkPhones(page,"#account");
        await page.fill("#account [name=phone]",local);
        await page.click("#account button");
        await page.getByText("Compte mis à jour.",{exact:true}).waitFor();
        assert.equal(await page.inputValue("#account [name=phone]"),local);
        assert.deepEqual(errors,[]);
        console.log("Création et édition employé OK. 5 saisies et 6 largeurs par formulaire.");
    }finally{await browser.close();}
})().catch(e=>{console.error(e.stack);process.exitCode=1;});