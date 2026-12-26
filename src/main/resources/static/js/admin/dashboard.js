import {adminSpace,$,categories} from "../client/shell.js";
import {request} from "../api.js";
import {badge} from "../components.js";
import {el,table,cases,link} from "./shared.js";

const charts=[];
function graph(title,values,labels,trend=false) {
    const section=el("section");
    section.className="panel";
    section.append(el("h2",title));
    $("charts").append(section);
    const keys=Object.keys(labels);
    const counts=keys.map(k=>values[k] || 0);
    if (!counts.some(Boolean) && !trend) {
        section.append(el("p","Aucune réclamation."));
        return;
    }
    const plot=el("div"), canvas=el("canvas");
    plot.className="plot";
    section.append(plot);
    plot.append(canvas);
    canvas.setAttribute("role","img");
    canvas.setAttribute("aria-label",keys.map((key,i)=>labels[key]+" "+counts[i]).join(", "));
    charts.push(new Chart(canvas,{
        type:"bar",
        data:{labels:Object.values(labels),datasets:[{data:counts,backgroundColor:trend?"#07847e":"#1768ab",borderRadius:5}]},
        options:{indexAxis:trend?"x":"y",maintainAspectRatio:false,animation:false,
            plugins:{legend:{display:false}},scales:{[trend?"y":"x"]:{beginAtZero:true,ticks:{precision:0}}}}
    }));
}

function metrics(data) {
    const totals=data.totals;
    const stats=[
        ["Réclamations",totals.total,"folder2"],["Nouvelles",data.status.NEW,"inbox"],
        ["En cours",data.status.IN_PROGRESS,"activity"],["En attente",data.status.WAITING,"hourglass"],
        ["Résolues",data.status.RESOLVED,"check-circle"],["Non affectées",totals.unassigned,"person-dash"],
        ["Prioritaires",totals.urgent,"flag"],["Clients",totals.clients,"people"],["Employés actifs",totals.employees,"person-check"]
    ];
    $("metrics").replaceChildren(...stats.map(([name,value,icon])=>{
        const card=el("article"), symbol=el("i");
        symbol.className="tile bi bi-"+icon;
        card.append(symbol,el("strong",value ?? 0),el("span",name));
        return card;
    }));
}

const search=query=>request("/api/reclamations?size=5&"+query);
adminSpace("Administration",async user=>{
    const [data,critical,high,free]=await Promise.all([request("/api/admin/dashboard"),
        search("priority=CRITICAL&sort=createdAt,asc"),search("priority=HIGH&sort=createdAt,asc"),
        search("assigned=false&sort=createdAt,desc")]);
    $("first-name").textContent=user.fullName.split(" ")[0];
    metrics(data);
    cases("urgent",[...critical.content,...high.content].slice(0,5));
    cases("unassigned",free.content,row=>row.status==="CLOSED"?"Clôturée":
        link("Affecter","assignments.html?keyword="+encodeURIComponent(row.reference)));
    table("team",["Employé","État","Dossiers actifs","Résolutions"],data.team.map(u=>[u.name,u.enabled?"Actif":"Inactif",u.workload,u.resolved]));
    const events={CREATED:"Création",ASSIGNED:"Affectation",REASSIGNED:"Réaffectation"};
    table("events",["Référence","Événement","Auteur","Date"],data.events.map(e=>[e.reference,events[e.kind] || badge(e.status),e.author,new Date(e.occurred).toLocaleString("fr-FR")]));
    $("availability").textContent=data.available?"":"Module désactivé · historique conservé";
    const a=data.analyses;
    table("analyses",["Total","En attente ou en cours","Terminées","Échouées","Ollama","Règles"],
        [[a.total,a.pending,a.completed,a.failed,a.ollama,a.fallback]]);
    charts.splice(0).forEach(chart=>chart.destroy());
    $("charts").replaceChildren();
    const labels=(keys,type)=>Object.fromEntries(keys.map(k=>[k,badge(k,type).textContent]));
    graph("Par statut",data.status,labels(["NEW","IN_PROGRESS","WAITING","RESOLVED","REJECTED","CLOSED"]));
    graph("Par catégorie",data.category,categories);
    graph("Par priorité",data.priority,labels(["LOW","MEDIUM","HIGH","CRITICAL"],"priority"));
    graph("Créations sur 7 jours · "+data.zone,data.days,Object.fromEntries(Object.keys(data.days).map(k=>[k,k.slice(5).split("-").reverse().join("/")])),true);
});
$("refresh").onclick=()=>location.reload();
