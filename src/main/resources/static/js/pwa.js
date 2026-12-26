if("serviceWorker" in navigator && window.isSecureContext){
    navigator.serviceWorker.register("/service-worker.js",{updateViaCache:"none"}).catch(()=>{
        document.getElementById("pwa-help")?.append(" Le mode hors connexion est indisponible.");
    });
}
const connection=document.createElement("div");
connection.id="connection";
connection.role="status";
connection.textContent="Hors connexion · Accès au service interrompu";
document.body.append(connection);
const retry=document.getElementById("reconnect");
function reconnect(){
    if(location.pathname==="/offline.html")location.replace("/");
    else location.reload();
}
function updateConnection(){
    connection.hidden=navigator.onLine;
}
updateConnection();
window.addEventListener("offline",updateConnection);
window.addEventListener("online",()=>{
    updateConnection();
    if(retry)reconnect();
});
if(retry)retry.onclick=reconnect;

const install=document.getElementById("install-app");
if(install && !matchMedia("(display-mode: standalone)").matches && !navigator.standalone){
    window.addEventListener("beforeinstallprompt",event=>{
        event.preventDefault();
        install.hidden=false;
        install.onclick=async()=>{
            install.hidden=true;
            await event.prompt();
        };
    });
    window.addEventListener("appinstalled",()=>{install.hidden=true;});
}