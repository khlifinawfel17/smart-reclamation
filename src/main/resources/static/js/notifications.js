export function notice(element,message,kind="error"){
    element.className="notice "+kind;
    element.textContent=message;
    element.hidden=!message;
}
export function toast(message){
    let region=document.querySelector(".toast-region");
    if(!region){region=document.createElement("div");region.className="toast-region";region.setAttribute("role","status");document.body.append(region);}
    const item=document.createElement("div");notice(item,message,"success");region.append(item);
    setTimeout(()=>item.remove(),6000);
}
