import {bindPhone} from "../validation.js";
import {clientSpace,$} from "./shell.js";
import {request} from "../api.js";
import {notice,toast} from "../notifications.js";
bindPhone($("profile-form"));
const form=$("profile-form"),fields=["firstName","lastName","email","phone","address"];
function show(profile){
    for(const key of fields)$(key).value=profile[key]??"";
    $("username").textContent=profile.username;$("full-name").textContent=profile.fullName;
    $("avatar").textContent=(profile.firstName[0]+profile.lastName[0]).toUpperCase();
}
clientSpace("Mon profil",async profile=>show(profile));
form.onsubmit=async e=>{
    e.preventDefault();const button=form.querySelector("button");if(button.disabled)return;button.disabled=true;
    try{const body=Object.fromEntries(fields.map(key=>[key,$(key).value.trim()]));show(await request("/api/clients/me",{method:"PUT",body}));$("notice").hidden=true;toast("Coordonnées enregistrées.");}
    catch(error){notice($("notice"),Object.values(error.fields??{}).join(" ")||error.message);}
    finally{button.disabled=false;}
};
