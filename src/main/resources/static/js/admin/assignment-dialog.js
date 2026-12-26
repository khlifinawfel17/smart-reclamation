import {$,categories} from "../client/shell.js";
import {request} from "../api.js";
import {badge} from "../components.js";
import {notice,toast} from "../notifications.js";

document.body.insertAdjacentHTML("beforeend",`<dialog id="assign" aria-labelledby="title"><h2 id="title"></h2>
<p id="case"></p><p id="suggestion"></p>
<form class="case-form" id="choice">
<label>Employés actifs par charge croissante<select id="employee" required></select></label>
<small id="hint"></small>
<label>Justification facultative<textarea id="assignment-reason" maxlength="500" rows="2"></textarea></label>
<p id="error" role="alert" hidden></p>
<div class="admin-actions"><button class="action" id="confirm">Confirmer</button><button type="button" id="assignment-cancel" class="action secondary">Annuler</button></div>
</form></dialog>`);
const dialog=$("assign");
let refresh;
let selected, version=0;
$("assignment-cancel").onclick=()=>dialog.close();
dialog.onclose=()=>{version++;};
window.addEventListener("pagehide",()=>dialog.close());

async function analysis(row,current) {
    try {
        const a=await request("/api/reclamations/"+row.id+"/ai-analysis");
        if (version!==current) return;
        $("suggestion").textContent=a.state==="COMPLETED"
            ? ["Suggestion IA",categories[a.categorySuggestion],badge(a.prioritySuggestion,"priority").textContent,a.summary].filter(Boolean).join(" · ")
            : "Aucune suggestion disponible pour le moment.";
    } catch {
        if (version===current) $("suggestion").textContent="Analyse indisponible. Affectation manuelle possible.";
    }
}

export async function openAssignment(row, reload) {
    refresh=reload;
    const current=++version;
    selected=row;
    $("choice").reset();
    $("title").textContent=(row.assignedEmployeeId?"Réaffecter ":"Affecter ")+row.reference;
    $("case").textContent=[row.subject,categories[row.category],"Priorité "+badge(row.priority,"priority").textContent,
        "Responsable actuel · "+(row.assignedEmployeeName || "Aucun")].join(" · ");
    $("suggestion").textContent="Chargement de l’analyse…";
    $("employee").replaceChildren(new Option("Choisir un employé",""));
    $("hint").textContent="Chargement des employés…";
    $("confirm").disabled=true;
    $("error").hidden=true;
    dialog.showModal();
    analysis(row,current);
    try {
        let page=0, pages;
        do {
            const result=await request("/api/admin/employees?enabled=true&size=100&sort=workload&page="+page);
            if (current!==version) return;
            for (const user of result.content) {
                if (user.id!==row.assignedEmployeeId) $("employee").add(new Option(
                    user.fullName+" (#"+user.id+") · "+user.workload+" actives",user.id));
            }
            pages=result.totalPages;
            page++;
        } while (page<pages);
        const first=$("employee").options[1];
        $("hint").textContent=first?"Charge la plus faible · "+first.textContent:"Aucun autre employé actif.";
        $("confirm").disabled=!first;
    } catch (error) {
        if (current===version) notice($("error"),error.message);
    }
}

$("choice").onsubmit=async event=>{
    event.preventDefault();
    if ($("confirm").disabled) return;
    $("confirm").disabled=$("assignment-cancel").disabled=true;
    dialog.oncancel=e=>e.preventDefault();
    try {
        await request("/api/reclamations/"+selected.id+"/assignment",{method:"PATCH",body:{
            employeeId:Number($("employee").value),expectedEmployeeId:selected.assignedEmployeeId ?? 0,
            justification:$("assignment-reason").value.trim()
        }});
        dialog.close();
        toast("Affectation enregistrée.");
        await refresh();
    } catch (error) {
        dialog.close();
        await refresh();
        notice($("list-error"),error.status===0?"Envoi non confirmé. Vérifiez le responsable actuel.":error.message);
    } finally {
        dialog.oncancel=null;
        $("assignment-cancel").disabled=false;
    }
};
