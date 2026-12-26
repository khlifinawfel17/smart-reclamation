import {bindPhone} from "../validation.js";
import {adminSpace,$} from "../client/shell.js";
import {request} from "../api.js";
import {notice,toast} from "../notifications.js";
import {paginate,table,link,profile} from "./shared.js";

bindPhone($("account"));
const endpoint="/api/admin/employees";
const refresh=paginate(endpoint,rows=>table("results",
    ["ID","Nom complet","Identifiant","E-mail","Téléphone","État","Actives","Action"],
    rows.map(u=>[u.id,u.fullName,u.username,u.email,u.phone,u.enabled?"Actif":"Inactif",u.workload,
        link("Consulter","employee-details.html?id="+u.id)])));
adminSpace("Employés",refresh);
const dialog=$("create"), form=$("account");
$("add").onclick=()=>dialog.showModal();
$("cancel").onclick=()=>dialog.close();
dialog.onclose=()=>{form.reset();$("error").hidden=true;};
window.addEventListener("pagehide",()=>dialog.close());
form.onsubmit=async event=>{
    event.preventDefault();
    if (form.inert) return;
    const {username,password,confirmation}=Object.fromEntries(new FormData(form));
    if (password!==confirmation) return notice($("error"),"Les mots de passe diffèrent.");
    form.inert=true;
    try {
        const employee=await request(endpoint,{method:"POST",expectedStatus:201,body:{profile:profile(form),username,password,confirmation}});
        dialog.close();
        toast("Compte employé créé.");
        $("filters").reset();
        $("filters").elements.keyword.value=employee.username;
        await refresh();
    } catch (error) {
        notice($("error"),error.message);
    } finally { form.inert=false; }
};
