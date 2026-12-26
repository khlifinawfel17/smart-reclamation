import {currentUser,dashboard,signOut,tokenRemaining} from "../auth.js";
import {request} from "../api.js";
import {notice} from "../notifications.js";
export const $=id=>document.getElementById(id);
export const categories={INTERNET:"Internet",TELEPHONE:"Téléphonie",FACTURATION:"Facturation",RECHARGE:"Recharge",ABONNEMENT:"Abonnement",AUTRE:"Autre"};
export const formatDate=value=>new Intl.DateTimeFormat("fr-TN",{dateStyle:"medium"}).format(new Date(value));
const home="/client/dashboard.html", create="/client/new-reclamation.html";
export function showSummary(title,fields){
    $("dialog-title").textContent=title;
    const body=$("dialog-body");
    body.replaceChildren();
    for(const [label,value] of fields){
        const term=document.createElement("dt"),desc=document.createElement("dd");
        term.textContent=label;desc.textContent=value||"Non renseigné";body.append(term,desc);
    }
    if(!$("summary-dialog").open)$("summary-dialog").showModal();
}
export function clientSpace(title,load){return workspace(title,load,"CLIENT");}
export function employeeSpace(title,load){return workspace(title,load,"EMPLOYEE");}

export function adminSpace(title,load){return workspace(title,load,"ADMIN");}

function workspace(title,load,role){
    const admin=role==="ADMIN";
    const staff=admin || role==="EMPLOYEE";
    $("sidebar").innerHTML=`<a class="brand" href="/"><span class="brand-mark"><i class="bi bi-broadcast"></i></span>Smart Réclamation</a><div class="rail-label">ESPACE CLIENT</div><nav aria-label="Menu client"><a href="${home}"><i class="bi bi-grid"></i>Tableau de bord</a><a href="${create}"><i class="bi bi-plus-square"></i>Nouvelle réclamation</a><a href="/client/reclamations.html"><i class="bi bi-folder2-open"></i>Mes réclamations</a><a id="profile-nav" href="/client/profile.html"><i class="bi bi-person"></i>Mon profil</a></nav><button id="logout"><i class="bi bi-box-arrow-left"></i>Déconnexion</button>`;
    if(staff){
        $("sidebar").querySelector(".rail-label").textContent="ESPACE EMPLOYÉ";
        const nav=$("sidebar").querySelector("nav");nav.setAttribute("aria-label","Menu employé");
        nav.innerHTML='<a href="/employee/dashboard.html"><i class="bi bi-grid"></i>Tableau de bord</a><a href="/employee/reclamations.html"><i class="bi bi-folder2-open"></i>Mes réclamations affectées</a><a href="/employee/dashboard.html#prioritaires"><i class="bi bi-flag"></i>Réclamations prioritaires</a><button id="staff-profile"><i class="bi bi-person"></i>Mon profil</button>';
    }
    if(admin){
        $("sidebar").querySelector(".rail-label").textContent="ADMINISTRATION";
        const nav=$("sidebar").querySelector("nav");
        nav.setAttribute("aria-label","Administration");
        nav.innerHTML=`<a href="/admin/dashboard.html"><i class="bi bi-grid"></i>Tableau de bord</a>
            <a href="/admin/reclamations.html"><i class="bi bi-folder2"></i>Toutes les réclamations</a>
            <a href="/admin/assignments.html?assigned=false"><i class="bi bi-inbox"></i>Non affectées</a>
            <a href="/admin/employees.html"><i class="bi bi-people"></i>Gestion des employés</a>
            <a href="/admin/statistics.html"><i class="bi bi-bar-chart"></i>Statistiques</a>
            <a href="/admin/reports.html"><i class="bi bi-file-earmark-bar-graph"></i>Rapports</a>
            <a href="/admin/assignments.html"><i class="bi bi-person-check"></i>Affectations</a>
            <button id="staff-profile"><i class="bi bi-person"></i>Mon profil</button>`;
    }
    $("client-header").innerHTML='<button id="menu-toggle" aria-label="Menu de navigation" aria-controls="sidebar" aria-expanded="false"><i class="bi bi-list"></i></button><strong id="header-title"></strong><details class="user-menu"><summary><span id="avatar"></span><span id="full-name">Mon espace</span><i class="bi bi-chevron-down"></i></summary><div><button id="profile-menu">Mon profil</button><button id="exit">Déconnexion</button></div></details>';
    $("header-title").textContent=title;
    const setMenu=open=>{document.body.classList.toggle("menu-open",open);$("menu-toggle").setAttribute("aria-expanded",String(open));};
    $("menu-toggle").onclick=()=>setMenu(!document.body.classList.contains("menu-open"));
    document.addEventListener("keydown",e=>{if(e.key==="Escape" && document.body.classList.contains("menu-open")){setMenu(false);$("menu-toggle").focus();}});
    $("sidebar").addEventListener("click",e=>{if(e.target.closest("a,button"))setMenu(false);});
    $("exit").onclick=$("logout").onclick=()=>signOut();
    const highlight=()=>{
        for(const a of $("sidebar").querySelectorAll("nav a")){
            const url=new URL(a.href);
            const path=admin ? location.pathname.replace("employee-details.html","employees.html") : location.pathname;
            const query=admin && location.search.startsWith("?assigned=") ? location.search : "";
            if(url.pathname===path && url.hash===location.hash && url.search===query) a.setAttribute("aria-current","page");
            else a.removeAttribute("aria-current");
        }
    };
    highlight();window.addEventListener("hashchange",highlight);
    let profile,timer;
    if(staff){
        $("staff-profile").onclick=$("profile-menu").onclick=()=>{if(profile)showSummary("Mon profil",[["Nom",profile.fullName],["Identifiant",profile.username],["E-mail",profile.email],["Rôle",admin?"Administrateur":"Employé"]]);};
        const label=document.createElement("small");label.textContent=admin?"Administrateur":"Employé";$("full-name").after(label);
    }else $("profile-menu").onclick=()=>location.assign("/client/profile.html");
    function expiry(){clearTimeout(timer);const ms=tokenRemaining();if(ms<=0){signOut(true);return false;}timer=setTimeout(expiry,Math.min(ms,2147483647));return true;}
    async function refresh(){
        $("welcome").hidden=true;$("retry").hidden=true;notice($("notice"),"Chargement de votre espace…","info");
        if(!sessionStorage.getItem("sr.token")){signOut();return;}
        if(!expiry())return;
        try{
            const user=await currentUser();
            if(user.role!==role){location.replace(dashboard(user.role));return;}
            profile=staff?user:await request("/api/clients/me");
            $("full-name").textContent=profile.fullName;
            $("avatar").textContent=profile.fullName.trim().split(/\s+/).slice(0,2).map(v=>v.charAt(0)).join("").toUpperCase();
            await load(profile);
            $("notice").hidden=true;$("welcome").hidden=false;
        }catch(error){
            if(error.status===401){signOut(true);return;}
            notice($("notice"),error.message);$("retry").hidden=false;
        }
    }
    $("retry").onclick=refresh;
    window.addEventListener("sr:expired",()=>signOut(true));
    window.addEventListener("pagehide",()=>{$("welcome").hidden=true;$("summary-dialog").close();});
    window.addEventListener("pageshow",refresh);
}
