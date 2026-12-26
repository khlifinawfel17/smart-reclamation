export class ApiError extends Error {
    constructor(status,message,fields={}) {super(message);this.status=status;this.fields=fields;}
}
const messages={400:"Les informations fournies sont invalides.",401:"Authentification requise.",403:"Accès refusé.",404:"Ressource introuvable.",409:"Les informations sont en conflit avec un dossier existant.",500:"Le serveur rencontre un problème."};
export async function request(path,{method="GET",body,protectedRoute=true,expectedStatus,download=false}={}){
    const url=new URL(path,location.origin);
    if(url.origin!==location.origin || !url.pathname.startsWith("/api/")) throw new Error("Route API invalide.");
    const headers={Accept:"application/json"};
    if(body!==undefined) headers["Content-Type"]="application/json";
    const token=protectedRoute && sessionStorage.getItem("sr.token");
    if(token) headers.Authorization="Bearer "+token;
    const controller=new AbortController(),timer=setTimeout(()=>controller.abort(),download?60000:15000);
    try{
        const response=await fetch(url,{method,headers,body:body===undefined?undefined:JSON.stringify(body),signal:controller.signal,redirect:"error",credentials:"omit"});
        if(download && response.ok){
            const filename=response.headers.get("Content-Disposition")?.match(/filename="([a-z0-9.-]+)"/)?.[1];
            if(!filename)throw new ApiError(502,"Fichier inattendu.");
            return {filename,blob:await response.blob()};
        }
        const text=await response.text();
        let data=null;
        if(text){try{data=JSON.parse(text);}catch{if(response.ok)throw new ApiError(502,"Réponse du serveur illisible.");}}
        if(!response.ok){
            if(protectedRoute && response.status===401) window.dispatchEvent(new Event("sr:expired"));
            const safe=response.status<500 && typeof data?.message==="string" && data.message.length<230;
            throw new ApiError(response.status,safe?data.message:messages[response.status]??"La demande a échoué.",data?.validationErrors??{});
        }
        if(expectedStatus && response.status!==expectedStatus)throw new ApiError(502,"Réponse inattendue du serveur.");
        return data;
    }catch(error){
        if(error instanceof ApiError)throw error;
        throw new ApiError(0,error.name==="AbortError"?"La requête a expiré. Veuillez réessayer.":"Impossible de contacter le serveur. Veuillez réessayer.");
    }finally{clearTimeout(timer);}
}
