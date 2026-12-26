import {request} from "./api.js";
const spaces={CLIENT:"client",EMPLOYEE:"employee",ADMIN:"admin"};
export function dashboard(role){
    if(!Object.hasOwn(spaces,role))throw new Error("Rôle du compte non reconnu.");
    return "/"+spaces[role]+"/dashboard.html";
}
function expiration(token){
    try{
        const parts=token.split(".");
        if(parts.length!==3)return 0;
        const exp=JSON.parse(atob(parts[1].replace(/-/g,"+").replace(/_/g,"/"))).exp;
        return Number.isFinite(exp)?exp*1000:0;
    }catch{return 0;}
}
export function clearSession(){sessionStorage.removeItem("sr.token");sessionStorage.removeItem("sr.space");}
export function signOut(expired=false){
    clearSession();
    location.replace("/login.html"+(expired?"?session=expired":""));
}
export function tokenRemaining(){return expiration(sessionStorage.getItem("sr.token")??"")-Date.now();}
export async function signIn(username,password){
    const data=await request("/api/auth/login",{method:"POST",body:{username,password},protectedRoute:false});
    if(!data || typeof data.token!=="string" || expiration(data.token)<=Date.now() || !Object.hasOwn(spaces,data.role)
            || !Number.isInteger(data.userId) || typeof data.fullName!=="string") throw new Error("Réponse de connexion invalide.");
    sessionStorage.setItem("sr.token",data.token);
    sessionStorage.setItem("sr.space",data.role);
    location.replace(dashboard(data.role));
}
export async function currentUser(){
    const profile=await request("/api/auth/me");
    if(!profile || typeof profile.fullName!=="string" || !Object.hasOwn(spaces,profile.role))throw new Error("Réponse du serveur invalide.");
    sessionStorage.setItem("sr.space",profile.role);
    return profile;
}
