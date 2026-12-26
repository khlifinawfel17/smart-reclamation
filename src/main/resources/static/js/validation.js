const phoneMessage="Veuillez saisir un numéro de téléphone tunisien valide à 8 chiffres.";

export function bindPhone(form){
    const phone=form.elements.phone;
    const clear=()=>phone.setCustomValidity("");
    phone.addEventListener("input",clear);
    form.addEventListener("reset",clear);
    phone.addEventListener("invalid",()=>phone.setCustomValidity(phoneMessage));
}

export function errorsFor(form,register){
    const errors={};
    for(const field of form.querySelectorAll("input[required]")){
        if(!field.value.trim())errors[field.name]="Ce champ est obligatoire.";
    }
    if(!register)return errors;
    const value=name=>form.elements.namedItem(name).value;
    if(!errors.username && !/^[A-Za-z0-9._-]{3,50}$/.test(value("username")))errors.username="Utilisez 3 à 50 lettres, chiffres, points, tirets ou underscores.";
    if(!errors.email && !form.elements.email.validity.valid)errors.email="Saisissez une adresse e-mail valide.";
    if(form.elements.phone.validity.patternMismatch)errors.phone=phoneMessage;
    if(!errors.password && (value("password").length<8 || new TextEncoder().encode(value("password")).length>72))errors.password="Le mot de passe doit compter au moins 8 caractères et au plus 72 octets.";
    if(!errors.confirm && value("confirm")!==value("password"))errors.confirm="Les mots de passe ne correspondent pas.";
    return errors;
}
export function displayErrors(form,errors){
    let first=null;
    for(const input of form.querySelectorAll("input,select,textarea")){
        const msg=errors[input.name || input.id];
        input.setAttribute("aria-invalid",String(Boolean(msg)));
        document.getElementById((input.name||input.id)+"-error").textContent=typeof msg==="string"?msg:"";
        if(msg && !first)first=input;
    }
    first?.focus();
}
