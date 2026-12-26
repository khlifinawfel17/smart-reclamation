import {clientSpace,$,categories,formatDate} from "./shell.js";
import {request} from "../api.js";
import {badge} from "../components.js";
const search=(size,status)=>request("/api/reclamations?sort=createdAt,desc&size="+size+(status?"&status="+status:""));
clientSpace("Tableau de bord",async profile=>{
    const [recent,fresh,waiting,progress,resolved]=await Promise.all([search(5),...["NEW","WAITING","IN_PROGRESS","RESOLVED"].map(s=>search(1,s))]);
    $("first-name").textContent=profile.firstName;$("total").textContent=recent.totalElements;
    $("pending").textContent=fresh.totalElements+waiting.totalElements;$("progress").textContent=progress.totalElements;$("resolved").textContent=resolved.totalElements;
    $("rows").replaceChildren();
    for(const row of recent.content){
        const tr=$("rows").insertRow(),link=document.createElement("a");link.href="reclamation-details.html?id="+row.id;link.textContent="Consulter";link.className="view-case";
        for(const v of [row.reference,row.subject,categories[row.category],badge(row.status),formatDate(row.createdAt),link]){
            const td=tr.insertCell();if(v instanceof Node)td.append(v);else td.textContent=v;
        }
    }
    $("table-wrap").hidden=!recent.content.length;$("empty").hidden=!!recent.content.length;
});
