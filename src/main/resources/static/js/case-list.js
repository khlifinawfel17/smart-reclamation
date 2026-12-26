import {request} from "./api.js";
import {badge} from "./components.js";
import {notice} from "./notifications.js";
import {$,categories,formatDate} from "./client/shell.js";
export function renderRow(row,employee=false){
    const tr=document.createElement("tr"),link=document.createElement("a");
    link.href=(employee?"/employee/":"/client/")+ "reclamation-details.html?id="+row.id;
    link.className="view-case";link.textContent="Consulter";link.setAttribute("aria-label","Consulter "+row.reference);
    if(employee) link.textContent=row.reference;
    const values=[employee?link:row.reference,row.subject,...(employee?[row.clientName]:[]),categories[row.category],...(employee?[badge(row.priority,"priority")]:[]),badge(row.status),formatDate(row.createdAt),formatDate(row.updatedAt||row.createdAt),...(employee?[]:[link])];
    for(const value of values){const td=tr.insertCell();if(value instanceof Node)td.append(value);else td.textContent=value;}
    return tr;
}
export function caseList(employee=false){
    const form=$("filters");let page=0,version=0,timer;
    async function refresh(index=0){
        clearTimeout(timer);const seq=++version;
        const params=new URLSearchParams();
        for(const [key,val] of new FormData(form))if(val.trim())params.set(key,val.trim());
        params.set("page",index);params.set("size","10");if(!params.has("sort"))params.set("sort","createdAt,desc");
        $("previous").disabled=$("next").disabled=true;
        try{
            const result=await request("/api/reclamations?"+params);
            if(seq!==version)return;
            if(index>0 && !result.content.length)return refresh(0);
            page=index;$("rows").replaceChildren(...result.content.map(row=>renderRow(row,employee)));
            $("count").textContent=result.totalElements+" résultat"+(result.totalElements===1?"":"s");
            $("empty").hidden=!!result.content.length;$("table-wrap").hidden=!result.content.length;
            $("page-number").textContent=result.totalPages?"Page "+(page+1)+" sur "+result.totalPages:"";
            $("previous").disabled=!page;$("next").disabled=page+1>=result.totalPages;$("list-error").hidden=true;
        }catch(error){if(seq===version){$("rows").replaceChildren();$("count").textContent="Résultats indisponibles";$("page-number").textContent="";$("empty").hidden=true;notice($("list-error"),error.message);}}
    }
    form.oninput=()=>{++version;clearTimeout(timer);timer=setTimeout(()=>refresh(),300);};
    form.onsubmit=e=>{e.preventDefault();refresh();};form.onreset=()=>setTimeout(()=>refresh(),0);
    $("previous").onclick=()=>refresh(page-1);$("next").onclick=()=>refresh(page+1);
    return refresh;
}
