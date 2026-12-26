import {adminSpace,$} from "../client/shell.js";
import {openAssignment} from "./assignment-dialog.js";
import {cases,el,paginate,filters,link} from "./shared.js";

const params=new URLSearchParams(location.search);
const employeeId=params.get("employeeId");
const form=$("filters");
filters();
form.elements.assigned.value=employeeId?"true":params.get("assigned") ?? "false";
form.elements.keyword.value=params.get("keyword") || "";
if (employeeId) {
    form.elements.assigned.disabled=true;
    $("scope").append("Employé n° "+employeeId+" · ",link("Retirer le filtre","assignments.html?assigned="));
}
const refresh=paginate("/api/reclamations",rows=>cases("results",rows,row=>{
    if (row.status==="CLOSED") return "Clôturée";
    const button=el("button",row.assignedEmployeeId?"Réaffecter":"Affecter");
    button.className="action secondary";
    button.onclick=()=>openAssignment(row,refresh);
    return button;
}),employeeId?{employeeId}:{});
adminSpace("Affectations",refresh);
$("refresh").onclick=refresh;
