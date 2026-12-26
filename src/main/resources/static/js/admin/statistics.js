import {adminSpace,$,categories} from "../client/shell.js";
import {badge} from "../components.js";
import {request} from "../api.js";
import {notice} from "../notifications.js";
import {filters,employeeOptions,table,el} from "./shared.js";

const form=$("filters");
const charts=new Map();
const palette=["#1265ac","#088477","#cc7510","#754ea3","#c4465b","#586f81"];
const statuses=["NEW","IN_PROGRESS","WAITING","RESOLVED","REJECTED","CLOSED"];
const priorities=["LOW","MEDIUM","HIGH","CRITICAL"];
const sentiments={POSITIVE:"Positif",NEUTRAL:"Neutre",NEGATIVE:"Négatif",VERY_NEGATIVE:"Très négatif",UNKNOWN:"Indéterminé"};
const number=value=>Number(value).toLocaleString("fr-FR",{maximumFractionDigits:2});
const percent=value=>value==null?"N/A":number(value)+" %";
const duration=seconds=>seconds==null?"N/A":seconds<60?number(seconds)+" s":seconds<3600?number(seconds/60)+" min":number(seconds/3600)+" h";
const date=value=>value.split("-").reverse().join("/");
const source=name=>({LLM:"Ollama",RULE_BASED:"Règles",NONE:"Sans source"})[name] || name;
let version=0,team=[],page=0;
filters();

function plot(host,id,title,type,labels,series,extra) {
    charts.get(id)?.destroy();
    const section=el("section");
    section.className="panel";
    section.append(el("h2",title));
    $(host).append(section);
    const datasets=Object.entries(series).map(([label,data],i)=>({
        label,data,borderColor:type==="doughnut"?"white":palette[i],
        backgroundColor:type==="doughnut"?palette:palette[i],borderRadius:type==="bar"?4:0
    }));
    if (!datasets.some(d=>d.data.some(Boolean))) {
        section.append(el("p","Aucun événement sur cette période."));
        if (!labels.length) return;
    } else {
        const box=el("div"),canvas=el("canvas");
        box.className="plot";
        canvas.setAttribute("role","img");
        canvas.setAttribute("aria-label",title+" · valeurs dans le tableau suivant");
        box.append(canvas);
        section.append(box);
        const options={maintainAspectRatio:false,animation:false,
            plugins:{legend:{display:type==="doughnut" || datasets.length>1,position:"bottom"}}};
        if (type!=="doughnut") options.scales={y:{beginAtZero:true,ticks:{precision:0}}};
        charts.set(id,new Chart(canvas,{type,data:{labels,datasets},options}));
    }
    const details=el("details"),body=el("div");
    body.id="data-"+id;
    details.append(el("summary","Voir les données"),body);
    section.append(details);
    table(body.id,["Libellé",...Object.keys(series),...(extra?["Part"]:[])],
        labels.map((label,i)=>[label,...datasets.map(d=>d.data[i]),...(extra?[extra[i]]:[])]));
}

function renderTeam() {
    const rows=team.slice(page*8,page*8+8);
    $("loads").replaceChildren();
    plot("loads","work","Dossiers par employé","bar",rows.map(u=>u.name+" #"+u.id),{
        Affectés:rows.map(u=>u.assigned),Actifs:rows.map(u=>u.active),Résolutions:rows.map(u=>u.resolved)
    });
    table("team",["Employé","Affectées","Actives","Résolutions","Délai moyen du dossier"],
        rows.map(u=>[u.name+" #"+u.id,u.assigned,u.active,u.resolved,duration(u.meanSeconds)]));
    $("previous").disabled=page===0;
    $("next").disabled=(page+1)*8>=team.length;
    $("page").textContent=(page+1)+" / "+Math.max(1,Math.ceil(team.length/8));
}
$("previous").onclick=()=>{page--;renderTeam();};
$("next").onclick=()=>{page++;renderTeam();};

function renderAI(ai) {
    const a=ai.totals;
    table("ai-counts",["Analyses","Dossiers","Terminées","Échouées","En attente ou en cours","Moyenne","Validations","Avis utiles","Avis négatifs"],
        [[a.total,a.claims,a.completed,a.failed,a.pending,a.meanMs==null?"N/A":number(a.meanMs)+" ms",a.accepted,a.positive,a.negative]]);
    const providers=["LLM","RULE_BASED",...ai.providers.map(p=>p.provider).filter(k=>!["LLM","RULE_BASED"].includes(k))];
    const rows=providers.map(key=>ai.providers.find(p=>p.provider===key) || {provider:key,volume:0});
    table("providers",["Source","Analyses","Durée moyenne","Taux d’échec enregistré"],
        rows.map(p=>[source(p.provider),p.volume,p.meanMs==null?"N/A":number(p.meanMs)+" ms",percent(p.failureRate)]));
    plot("ai-charts","providers","Volume par source","bar",providers.map(source),{Analyses:rows.map(p=>p.volume)});
    plot("ai-charts","feelings","Sentiments détectés","bar",Object.values(sentiments),
        {Analyses:Object.keys(sentiments).map(key=>ai.sentiments[key] || 0)});
    plot("ai-charts","suggested","Priorités suggérées par analyse","bar",priorities.map(p=>badge(p,"priority").textContent),
        {Suggestions:priorities.map(p=>ai.priorities[p] || 0)});
    if (a.total) $("insights").append(el("li",percent(100*rows[1].volume/a.total)+" des analyses ont utilisé les règles de secours."));
    // Mesures figées du corpus annoté, calculées séparément dans les deux CSV du 15 décembre.
    table("evaluation",["Moteur","Exactitude","Précision","Rappel","F1"],
        [["qwen2.5:1.5b","90,48 %","92,62 %","90,48 %","90,62 %"],
         ["Règles fr-v3","90,48 %","92,62 %","90,48 %","90,62 %"]]);
}

function render(data) {
    for (const chart of charts.values()) chart.destroy();
    charts.clear();
    $("report").hidden=false;
    $("distributions").replaceChildren();
    $("ai-charts").replaceChildren();
    const o=data.overview;
    $("period-label").textContent=date(data.from)+" – "+date(data.to)+" · "+data.zone+" · observation à "+data.observedAt.slice(11,16);
    const metrics=[["Créées",o.total],["Résolues, clôture comprise",o.resolved],["Clôturées",o.closed],
        ["Actives",o.active],["Non affectées",o.unassigned],["Prioritaires",o.urgent],
        ["Taux de résolution",percent(o.resolutionRate)],["Résolution moyenne",duration(o.meanSeconds)],
        ["Première prise en charge",duration(o.firstSeconds)]];
    $("metrics").replaceChildren(...metrics.map(([label,value])=>{
        const card=el("article");
        card.append(el("strong",value),el("span",label));
        return card;
    }));
    const counts=Object.keys(categories).map(key=>data.categories[key] || 0);
    const top=Object.values(categories).filter((_,i)=>counts[i]===Math.max(...counts));
    $("insights").replaceChildren();
    if (o.total) {
        const frequent=top.length===1?"Catégorie la plus fréquente":"Catégories les plus fréquentes";
        $("insights").append(el("li",frequent+" · "+top.join(", ")+" ("+Math.max(...counts)+(top.length>1?" chacune":"")+")."),
            el("li",o.unassigned+" sans responsable, "+o.over7+" encore actives après sept jours."));
    } else $("insights").append(el("li","Aucune création pour les critères sélectionnés."));
    const unit={DAY:"jour",WEEK:"semaine",MONTH:"mois"}[data.granularity];
    plot("distributions","trend","Événements de la période par "+unit,"line",data.trends.map(t=>date(t.date)),
        {Créations:data.trends.map(t=>t.created),Résolutions:data.trends.map(t=>t.resolved),Clôtures:data.trends.map(t=>t.closed)});
    const shares=counts.map(n=>percent(o.total?100*n/o.total:null));
    plot("distributions","categories","Catégories à la date d’observation","bar",
        Object.values(categories).map((name,i)=>name+" · "+shares[i]),{Créées:counts},shares);
    plot("distributions","statuses","Statut actuel des dossiers créés","doughnut",statuses.map(k=>badge(k).textContent),
        {Dossiers:statuses.map(k=>data.statuses[k] || 0)});
    plot("distributions","priorities","Priorités métier des dossiers créés","bar",priorities.map(k=>badge(k,"priority").textContent),
        {Dossiers:priorities.map(k=>data.priorities[k] || 0)});
    table("delays",["Résolution médiane","Actives > 3 jours","Actives > 7 jours","Actives > 30 jours"],
        [[duration(o.medianSeconds),o.over3,o.over7,o.over30]]);
    team=data.employees;
    page=0;
    renderTeam();
    renderAI(data.ai);
}

async function refresh() {
    const current=++version;
    $("report").hidden=true;
    const params=new URLSearchParams();
    for (const [k,v] of new FormData(form)) if (v) params.set(k,v);
    if (!form.checkValidity()) return notice($("progress-message"),"Sélectionnez les deux dates.","info");
    notice($("progress-message"),"Calcul des indicateurs…","info");
    try {
        const data=await request("/api/admin/statistics/overview?"+params);
        if (current!==version) return;
        $("progress-message").hidden=true;
        render(data);
    } catch (error) {
        if (current===version) notice($("progress-message"),error.message);
    }
}
form.onchange=()=>{
    for (const input of [form.elements.from,form.elements.to]) {
        input.disabled=input.parentElement.hidden=form.elements.period.value!=="CUSTOM";
    }
    refresh();
};
form.onsubmit=e=>{e.preventDefault();refresh();};
$("refresh").onclick=refresh;
adminSpace("Statistiques",async ()=>{
    await employeeOptions();
    await refresh();
});
