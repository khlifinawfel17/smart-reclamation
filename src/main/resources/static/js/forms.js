import {signIn} from "./auth.js";
import {request} from "./api.js";
import {notice} from "./notifications.js";
import {errorsFor,displayErrors} from "./validation.js";
const form=document.querySelector("form"),register=form.id==="register";
const feedback=document.querySelector("#notice"),submit=form.querySelector(".submit"),spinner=submit.querySelector(".spin");
submit.disabled=false;
const query=new URLSearchParams(location.search);
if(!register && query.get("created")==="1") notice(feedback,"Votre compte a été créé. Vous pouvez vous connecter.","success");
if(!register && query.get("session")==="expired") notice(feedback,"Votre session a expiré. Veuillez vous reconnecter.");
for(const button of form.querySelectorAll("[data-toggle]")){
    button.addEventListener("click",()=>{
        const input=document.getElementById(button.dataset.toggle),visible=input.type==="password";
        input.type=visible?"text":"password";
        button.setAttribute("aria-pressed",String(visible));
        button.setAttribute("aria-label",(visible?"Masquer":"Afficher")+" le mot de passe");
        button.firstElementChild.className=visible?"bi bi-eye-slash":"bi bi-eye";
    });
}
form.addEventListener("submit",async event=>{
    event.preventDefault();
    if(submit.disabled)return;
    notice(feedback,"");
    const errors=errorsFor(form,register);
    displayErrors(form,errors);
    if(Object.keys(errors).length){notice(feedback,"Vérifiez les champs indiqués ci-dessous.");return;}
    submit.disabled=true;spinner.hidden=false;form.setAttribute("aria-busy","true");
    let leaving=false;
    try{
        const value=name=>form.elements.namedItem(name).value;
        if(register){
            const body={};
            for(const name of ["firstName","lastName","username","email","phone"])body[name]=value(name).trim();
            body.password=value("password");
            const user=await request("/api/auth/register",{method:"POST",body,protectedRoute:false});
            if(user?.role!=="CLIENT" || !Number.isInteger(user.id))throw new Error("Réponse d’inscription invalide.");
            location.replace("/login.html?created=1");
        }else await signIn(value("username").trim(),value("password"));
        leaving=true;
    }catch(error){
        displayErrors(form,error.fields??{});
        notice(feedback,error.status===401?"Nom d’utilisateur ou mot de passe incorrect.":error.message);
        if(!Object.keys(error.fields??{}).length)feedback.focus();
    }finally{
        if(!leaving){submit.disabled=false;spinner.hidden=true;form.removeAttribute("aria-busy");}
    }
});
