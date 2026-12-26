import {signOut,tokenRemaining,currentUser,dashboard} from "./auth.js";
import {notice} from "./notifications.js";
const welcome=document.querySelector("#welcome"),status=document.querySelector("#notice");
let timer;
function watchExpiry(){
    clearTimeout(timer);
    const remaining=tokenRemaining();
    if(remaining<=0){signOut(true);return false;}
    timer=setTimeout(watchExpiry,Math.min(remaining,2147483647));
    return true;
}
async function render(){
    welcome.hidden=true;
    if(!sessionStorage.getItem("sr.token")){signOut();return;}
    if(!watchExpiry())return;
    try{
        const profile=await currentUser();
        if(profile.role!==document.body.dataset.role){location.replace(dashboard(profile.role));return;}
        document.querySelector("#full-name").textContent=profile.fullName;
        status.hidden=true;welcome.hidden=false;
    }catch(error){
        if(error.status===401 || error.status===403){signOut(true);return;}
        notice(status,error.message);
    }
}
window.addEventListener("sr:expired",()=>signOut(true));
window.addEventListener("pagehide",()=>{welcome.hidden=true;});
window.addEventListener("pageshow",render);
document.querySelector("#logout").addEventListener("click",()=>signOut());
