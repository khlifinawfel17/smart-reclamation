import {clientSpace,$,categories,formatDate} from "./shell.js";
import {request} from "../api.js";
import {badge} from "../components.js";
import {notice} from "../notifications.js";
const id=new URLSearchParams(location.search).get("id");
const path="/api/reclamations/"+id;
const node=(tag,text)=>{const el=document.createElement(tag);el.textContent=text;return el;};
const time=s=>new Intl.DateTimeFormat("fr-TN",{dateStyle:"medium",timeStyle:"short"}).format(new Date(s));
let busy=false;
async function load(){
    if(!/^[1-9][0-9]*$/.test(id??""))throw new Error("Identifiant du dossier invalide.");
    const row=await request(path);
    const [history,notes]=await Promise.all([request(path+"/history"),request(path+"/notes")]);
    $("ref").textContent=row.reference;$("subject").textContent=row.subject;$("description").textContent=row.description;
    $("meta").replaceChildren(badge(row.status),node("span",categories[row.category]),node("span","Créée le "+formatDate(row.createdAt)),node("span","Mise à jour le "+formatDate(row.updatedAt||row.createdAt)));
    $("timeline").replaceChildren();
    for(const event of history.filter(e=>e.visibility==="PUBLIC")){
        const item=document.createElement("li");
        const label=event.eventType==="CREATED"?"Dossier créé":event.eventType==="STATUS_CHANGED"?"Changement de statut":"Commentaire public ajouté";
        item.append(node("strong",label),node("small",time(event.changedAt)));
        if(["CREATED","STATUS_CHANGED"].includes(event.eventType))item.append(badge(event.newValue));
        if(event.comment)item.append(node("p",event.comment));
        $("timeline").append(item);
    }
    $("notes").replaceChildren();
    for(const note of notes.filter(n=>n.visibility==="PUBLIC")){
        const article=node("article","");article.className="note";article.append(node("strong",note.authorName),node("small",time(note.createdAt)),node("p",note.content));$("notes").append(article);
    }
    if(!$("notes").childElementCount)$("notes").append(node("p","Aucun commentaire public."));
}
clientSpace("Suivi de réclamation",load);
function lock(value){busy=value;$("refresh").disabled=$("send").disabled=value;}
$("refresh").onclick=async()=>{if(busy)return;lock(true);try{await load();$("notice").hidden=true;}catch(e){notice($("notice"),e.message);}finally{lock(false);}};
$("content").oninput=()=>{$("counter").textContent=$("content").value.length+" / 2000";};
$("comment").onsubmit=async e=>{
    e.preventDefault();if(busy)return;
    const content=$("content").value.trim();
    if(!content||content.length>2000){notice($("notice"),"Saisissez un commentaire de 1 à 2 000 caractères.");return;}
    lock(true);$("send").textContent="Envoi en cours…";
    try{await request(path+"/notes",{method:"POST",body:{content,visibility:"PUBLIC"},expectedStatus:201});$("content").value="";$("content").oninput();await load();$("notice").hidden=true;}
    catch(err){notice($("notice"),err.status===0?"Envoi non confirmé. Actualisez le dossier avant de réessayer.":err.message);}
    finally{lock(false);$("send").textContent="Envoyer";}
};
