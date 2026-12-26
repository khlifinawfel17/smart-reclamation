import {caseList} from "../case-list.js";
import {clientSpace} from "./shell.js";
const refresh=caseList();
clientSpace("Mes réclamations",()=>refresh());
