import {employeeSpace,$,categories,formatDate} from "../client/shell.js";
import {request} from "../api.js";
import {badge} from "../components.js";
const search=query=>request("/api/reclamations?"+query);
function render(id,entries){
    const rows=$(id);rows.replaceChildren();
    for(const {claim,date} of entries){
        const tr=rows.insertRow();
        const link=document.createElement("a");
        link.href="reclamation-details.html?id="+claim.id;
        link.textContent=claim.reference;
        for(const value of [link,claim.subject,categories[claim.category],badge(claim.priority,"priority"),badge(claim.status),date]){
            const td=tr.insertCell();if(value instanceof Node)td.append(value);else td.textContent=value;
        }
    }
    $(id+"-empty").hidden=entries.length>0;
}
employeeSpace("Tableau de bord",async user=>{
    const [total,fresh,progress,waiting,resolved,critical,high,recent]=await Promise.all([
        search("size=1"),...["NEW","IN_PROGRESS","WAITING","RESOLVED"].map(s=>search("size=1&status="+s)),
        ...["CRITICAL","HIGH"].map(p=>search("size=5&sort=createdAt,asc&priority="+p)),request("/api/reclamations/assigned-to-me/recent")]);
    $("first-name").textContent=user.fullName.trim().split(/\s+/)[0];
    for(const [id,result] of [["total",total],["fresh",fresh],["inprogress",progress],["waiting",waiting],["resolved",resolved]])$(id).textContent=result.totalElements;
    $("urgent").textContent=critical.totalElements+high.totalElements;
    render("priority-rows",[...critical.content,...high.content].slice(0,5).map(claim=>({claim,date:formatDate(claim.createdAt)})));
    render("recent-rows",recent.map(({claim,assignedAt})=>({claim,date:assignedAt?formatDate(assignedAt):"Créée le "+formatDate(claim.createdAt)+" · affectation non datée"})));
});
$("refresh").onclick=()=>location.reload();
