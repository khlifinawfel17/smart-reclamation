import {clientSpace,$,categories,formatDate} from "./shell.js";
import {request} from "../api.js";
import {displayErrors} from "../validation.js";
import {notice} from "../notifications.js";
import {badge} from "../components.js";
const form=$("claim");
for(const [key,label] of Object.entries(categories))$("category").add(new Option(label,key));
form.noValidate=true;
$("description").oninput=()=>{$("counter").textContent=$("description").value.length+" / 2000";};
form.onsubmit=async event=>{
    event.preventDefault();if($("send").disabled)return;
    const body={subject:$("subject").value.trim(),description:$("description").value.trim(),category:$("category").value};
    const errors={};
    if(!body.subject||body.subject.length>150)errors.subject="Saisissez un sujet de 1 à 150 caractères.";
    if(!Object.hasOwn(categories,body.category))errors.category="Sélectionnez une catégorie.";
    if(body.description.length<10||body.description.length>2000)errors.description="Saisissez une description de 10 à 2 000 caractères.";
    displayErrors(form,errors);if(Object.keys(errors).length)return;
    $("send").disabled=true;$("send").textContent="Envoi en cours…";
    try{
        const row=await request("/api/reclamations",{method:"POST",body,expectedStatus:201});
        if(!Number.isSafeInteger(row?.id)||!row.reference||!row.createdAt)throw new Error("Confirmation incomplète.");
        const dl=$("receipt").querySelector("dl");
        for(const [label,value] of [["Référence",row.reference],["Sujet",row.subject],["Catégorie",categories[row.category]],["Créée le",formatDate(row.createdAt)],["Statut",badge(row.status)]]){
            const dt=document.createElement("dt"),dd=document.createElement("dd");dt.textContent=label;
            if(value instanceof Node)dd.append(value);else dd.textContent=value;dl.append(dt,dd);
        }
        $("follow").href="reclamation-details.html?id="+row.id;
        form.parentElement.hidden=true;$("receipt").hidden=false;$("notice").hidden=true;
    }catch(error){
        displayErrors(form,error.fields??{});notice($("notice"),error.status>=400&&error.status<500?error.message:"Enregistrement non confirmé. Vérifiez vos réclamations avant un nouvel envoi.");
        $("send").disabled=false;$("send").textContent="Envoyer ma réclamation";
    }
};
clientSpace("Nouvelle réclamation",async()=>{});
