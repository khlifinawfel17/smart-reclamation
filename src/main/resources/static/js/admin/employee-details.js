import {bindPhone} from "../validation.js";
import {adminSpace,$} from "../client/shell.js";
import {request} from "../api.js";
import {confirmAction} from "../components.js";
import {notice,toast} from "../notifications.js";
import {paginate,cases,filters,profile} from "./shared.js";

bindPhone($("account"));
const id=new URLSearchParams(location.search).get("id");
const endpoint="/api/admin/employees/"+id;
filters();
const refresh=paginate("/api/reclamations",rows=>cases("results",rows),{employeeId:id});
let employee;
function show(user) {
    employee=user;
    $("name").textContent=user.fullName;
    $("identity").textContent="#"+user.id+" · "+user.username+" · "+(user.enabled?"Actif":"Inactif");
    $("toggle").textContent=user.enabled?"Désactiver":"Activer";
    $("work").textContent=user.total+" affectées · "+user.workload+" actives · "+user.resolved+" résolues";
    $("transfer").href="assignments.html?employeeId="+user.id;
    for (const key of ["firstName","lastName","email","phone"]) $("account").elements[key].value=user[key] || "";
    if (!user.firstName) $("identity").append(" · Saisissez séparément le prénom et le nom pour compléter cet ancien profil.");
}
adminSpace("Fiche employé",async ()=>{
    if (!/^[1-9][0-9]*$/.test(id || "")) throw new Error("Identifiant invalide.");
    show(await request(endpoint));
    await refresh();
});
async function save(suffix,body) {
    if ($("account").inert) return;
    $("account").inert=$("toggle").disabled=true;
    try {
        show(await request(endpoint+suffix,{method:"PATCH",body}));
        $("error").hidden=true;
        toast("Compte mis à jour.");
        await refresh();
    } catch (error) {
        notice($("error"),error.message);
        await refresh();
    } finally { $("account").inert=$("toggle").disabled=false; }
}
$("account").onsubmit=e=>{e.preventDefault();save("",profile(e.target));};
$("toggle").onclick=async ()=>{
    if (employee.enabled && employee.workload) {
        notice($("error"),"Réaffectez d’abord les dossiers actifs (nouveaux, en cours ou en attente) listés ci-dessous.");
        $("filters").reset();
        await refresh();
        $("error").scrollIntoView();
        return;
    }
    if (await confirmAction($("toggle").textContent+" le compte de "+employee.fullName+" ?")) {
        await save("/enabled",{enabled:!employee.enabled});
    }
};
