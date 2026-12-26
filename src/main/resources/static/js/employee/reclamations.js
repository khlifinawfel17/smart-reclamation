import {caseList} from "../case-list.js";
import {employeeSpace} from "../client/shell.js";
const refresh=caseList(true);
employeeSpace("Mes réclamations affectées",()=>refresh());
