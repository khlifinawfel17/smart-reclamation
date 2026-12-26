import {$,categories,formatDate} from "../client/shell.js";
import {badge} from "../components.js";
import {request} from "../api.js";
import {notice} from "../notifications.js";

export function profile(form) {
    const {firstName,lastName,email,phone}=Object.fromEntries(new FormData(form));
    return {firstName,lastName,email,phone:phone || null};
}

export function filters() {
    const choices={
        status:["NEW","IN_PROGRESS","WAITING","RESOLVED","REJECTED","CLOSED"],
        priority:["LOW","MEDIUM","HIGH","CRITICAL"],category:Object.keys(categories)
    };
    for (const [key,values] of Object.entries(choices)) {
        if (!$(key)) continue;
        $(key).add(new Option("Tous",""));
        for (const value of values) $(key).add(new Option(categories[value] || badge(value,key).textContent,value));
    }
}

export async function employeeOptions() {
    const select=$("responsible");
    const previous=select.value;
    const options=[new Option("Tous","")];
    let page=0;
    while (true) {
        const data=await request("/api/admin/employees?size=100&page="+page);
        for (const user of data.content) options.push(new Option(user.fullName+" (#"+user.id+")",user.id));
        if (++page>=data.totalPages) break;
    }
    select.replaceChildren(...options);
    select.value=previous;
}

export function paginate(path,render,params={}) {
    let page=0,serial=0,timer;
    const form=$("filters");
    async function load(index=0) {
        clearTimeout(timer);
        const current=++serial;
        const query=new URLSearchParams({...params,page:index,size:10});
        for (const [name,value] of new FormData(form)) if (value.trim()) query.set(name,value.trim());
        $("previous").disabled=$("next").disabled=true;
        $("count").textContent="Chargement…";
        $("results").replaceChildren();
        try {
            const data=await request(path+"?"+query);
            if (current!==serial) return;
            if (index && !data.content.length) return load();
            render(data.content);
            page=index;
            const label=data.totalElements===1 ? " résultat" : " résultats";
            $("count").textContent=data.totalElements+label+" · "+(page+1)+" / "+Math.max(1,data.totalPages);
            $("previous").disabled=!page;
            $("next").disabled=page+1>=data.totalPages;
            $("list-error").hidden=true;
        } catch (error) {
            if (current!==serial) return;
            $("count").textContent="";
            notice($("list-error"),error.message);
        }
    }
    form.oninput=()=>{
        serial++;
        clearTimeout(timer);
        timer=setTimeout(()=>load(),300);
    };
    form.onreset=()=>setTimeout(()=>load(),0);
    form.onsubmit=e=>{e.preventDefault();load();};
    $("previous").onclick=()=>load(page-1);
    $("next").onclick=()=>load(page+1);
    return ()=>load(page);
}

export function el(tag,text="") {
    const item=document.createElement(tag);
    item.textContent=text;
    return item;
}

export function link(text,url) {
    const a=el("a",text);
    a.href=url;
    return a;
}

export function table(id,headers,rows) {
    const host=$(id);
    host.className="table-wrap";
    host.replaceChildren();
    if (!rows.length) {
        host.append(el("p","Aucun résultat."));
        return;
    }
    const grid=el("table");
    grid.className="app-table";
    const head=grid.createTHead().insertRow();
    headers.forEach(label=>head.append(el("th",label)));
    const body=grid.createTBody();
    for (const values of rows) {
        const row=body.insertRow();
        for (const value of values) row.insertCell().append(value ?? "—");
    }
    host.append(grid);
}

export function cases(id,rows,action) {
    const headers=["Référence","Sujet","Catégorie","Priorité","Statut","Responsable","Création"];
    if (action) headers.push("Action");
    table(id,headers,rows.map(r=>[r.reference,r.subject,categories[r.category],badge(r.priority,"priority"),
        badge(r.status),r.assignedEmployeeName,formatDate(r.createdAt),...(action?[action(r)]:[])]));
}
