import {adminSpace,$} from "../client/shell.js";
import {request} from "../api.js";
import {notice} from "../notifications.js";
import {filters,employeeOptions,el} from "./shared.js";

const form=$("filters"),message=$("progress-message"),report=$("report");
let version=0;
filters();

async function load(format="preview"){
    const current=++version;
    const preview=format==="preview";
    if(preview) report.hidden=true;
    if(!form.checkValidity())return notice(message,"Sélectionnez les deux dates.","info");
    const params=new URLSearchParams();
    for(const [k,v] of new FormData(form))if(v)params.set(k,v);
    notice(message,preview?"Calcul des indicateurs…":"Génération en cours…","info");
    $("downloads").disabled=true;
    try{
        const result=await request("/api/admin/reports/"+format+"?"+params,{download:!preview});
        if(current!==version)return;
        if(preview){
            $("period-label").textContent=result.from+" au "+result.to;
            $("metrics").replaceChildren(...result.sections[0].rows.map(([label,value])=>{
                const card=el("div");
                const percent=label==="Taux de résolution";
                const shown=value==null?"N/A":value.toLocaleString("fr-FR",{style:percent?"percent":"decimal",maximumFractionDigits:2});
                card.append(el("span",label),el("strong",shown));
                return card;
            }));
            $("insight").textContent=result.observation;
            report.hidden=false;
            message.hidden=true;
        }else{
            const link=el("a");
            link.href=URL.createObjectURL(result.blob);
            link.download=result.filename;
            document.body.append(link);
            link.click();
            link.remove();
            setTimeout(()=>URL.revokeObjectURL(link.href),60000);
            notice(message,"Téléchargement lancé.","success");
        }
    }catch(error){
        if(current===version)notice(message,error.message);
    }finally{
        if(current===version)$("downloads").disabled=false;
    }
}
form.onchange=()=>{
    for(const input of [form.elements.from,form.elements.to])
        input.disabled=input.parentElement.hidden=form.elements.period.value!=="CUSTOM";
    load();
};
form.onsubmit=e=>{e.preventDefault();load();};
$("refresh").onclick=()=>load();
for(const format of ["pdf","excel"])$(format).onclick=()=>load(format);
adminSpace("Rapports",async()=>{await employeeOptions();await load();});