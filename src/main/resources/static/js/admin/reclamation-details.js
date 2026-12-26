import {adminSpace,$} from "../client/shell.js";
import {treatment} from "../employee/treatment.js";
import {openAssignment} from "./assignment-dialog.js";
import {el} from "./shared.js";

treatment(adminSpace,(row,reload)=>{
    const holder=$("assignment");
    holder.replaceChildren(el("strong","Responsable · "+(row.assignedEmployeeName || "Aucun")));
    const error=el("p");
    error.id="list-error";
    error.hidden=true;
    if (row.status!=="CLOSED") {
        const action=el("button",row.assignedEmployeeId?"Réaffecter":"Affecter");
        action.className="action secondary";
        action.onclick=()=>openAssignment(row,reload);
        holder.append(action);
    }
    holder.append(error);
});