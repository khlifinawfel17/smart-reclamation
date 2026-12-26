import {adminSpace,$,categories,formatDate} from "../client/shell.js";
import {request} from "../api.js";
import {badge} from "../components.js";
import {filters,paginate,table,link,el,employeeOptions} from "./shared.js";

filters();
const refresh=paginate("/api/reclamations",rows=>table("results",
    ["Référence","Sujet","Client","Catégorie","Priorité","Statut","Responsable","Création","Mise à jour","Action"],
    rows.map(row=>[row.reference,row.subject,row.clientName,categories[row.category],badge(row.priority,"priority"),
        badge(row.status),row.assignedEmployeeName,formatDate(row.createdAt),formatDate(row.updatedAt || row.createdAt),
        link("Consulter","reclamation-details.html?id="+row.id)])));

async function summary() {
    const {totals}=await request("/api/admin/dashboard");
    const cards=[["Tous les dossiers",totals.total],["Non affectés",totals.unassigned],["Prioritaires",totals.urgent]];
    $("metrics").replaceChildren(...cards.map(([label,value])=>{
        const card=el("article");
        card.append(el("strong",value),el("span",label));
        return card;
    }));
}
adminSpace("Réclamations",()=>Promise.all([employeeOptions(),summary(),refresh()]));
$("refresh").onclick=()=>location.reload();