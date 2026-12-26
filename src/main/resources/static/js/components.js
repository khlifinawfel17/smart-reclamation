const statuses={NEW:"Nouvelle",IN_PROGRESS:"En cours",WAITING:"En attente",RESOLVED:"Résolue",REJECTED:"Rejetée",CLOSED:"Clôturée"};
const priorities={LOW:"Faible",MEDIUM:"Moyenne",HIGH:"Haute",CRITICAL:"Critique"};
export function badge(value,kind="status"){
    const labels=kind==="priority"?priorities:statuses;
    const el=document.createElement("span");
    el.className="status-chip";
    if(Object.hasOwn(labels,value)) el.classList.add(kind+"-"+value.toLowerCase());
    el.textContent=labels[value]??"Inconnue";
    return el;
}
export function confirmAction(message){
    const dialog=document.createElement("dialog"),form=document.createElement("form"),label=document.createElement("p");
    form.method="dialog";label.textContent=message;dialog.setAttribute("aria-label",message);form.append(label);
    for(const [value,text] of [["cancel","Annuler"],["ok","Confirmer"]]){
        const button=document.createElement("button");button.className="action "+(value==="cancel"?"secondary":"");button.value=value;button.textContent=text;form.append(button);
    }
    dialog.append(form);document.body.append(dialog);
    return new Promise(resolve=>{dialog.addEventListener("close",()=>{const ok=dialog.returnValue==="ok";dialog.remove();resolve(ok);},{once:true});dialog.showModal();});
}
