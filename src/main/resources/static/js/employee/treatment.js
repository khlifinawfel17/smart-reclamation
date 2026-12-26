import {employeeSpace, $, categories} from "../client/shell.js";
import {request} from "../api.js";
import {badge} from "../components.js";
import {notice, toast} from "../notifications.js";

import {assistant} from "./ai-assistant.js";

const id = new URLSearchParams(location.search).get("id");
const path = "/api/reclamations/" + id;
const transitions = {
    NEW: ["IN_PROGRESS", "REJECTED"],
    IN_PROGRESS: ["WAITING", "RESOLVED", "REJECTED"],
    WAITING: ["IN_PROGRESS"], RESOLVED: ["CLOSED"], REJECTED: ["CLOSED"], CLOSED: []
};
const actions = {IN_PROGRESS:"Prendre en charge", WAITING:"Mettre en attente",
    RESOLVED:"Marquer comme résolue", REJECTED:"Rejeter", CLOSED:"Clôturer"};
const events = {CREATED:"Création", ASSIGNED:"Affectation", REASSIGNED:"Réaffectation",
    STATUS_CHANGED:"Changement de statut", PUBLIC_COMMENT_ADDED:"Commentaire public",
    INTERNAL_NOTE_ADDED:"Note interne", AI_REVIEWED:"Validation humaine de l’analyse"};
const date = value => new Date(value).toLocaleString("fr-FR");
let onAssignment;
let claim, busy = false, revision = 0;

function element(tag, text) {
    const item = document.createElement(tag);
    item.textContent = text;
    return item;
}

function renderActions() {
    $("actions").replaceChildren();
    for (const status of transitions[claim.status]) {
        const button = element("button", actions[status]);
        button.className = "action" + (status === "REJECTED" ? " secondary" : "");
        button.onclick = () => {
            $("target").textContent = actions[status];
            $("prompt").textContent = status === "RESOLVED" ? "Solution apportée (interne)" : "Justification interne (facultative)";
            $("reason").required = status === "RESOLVED";
            $("reason").value = "";
            $("reason").setCustomValidity("");
            $("change").dataset.status = status;
            $("transition").showModal();
        };
        $("actions").append(button);
    }
    if (!$("actions").childElementCount) $("actions").textContent = "Dossier clôturé";
}

function renderActivity(history, notes) {
    $("timeline").replaceChildren();
    for (const event of history) {
        const item = element("li", "");
        item.append(element("strong", events[event.eventType] || event.eventType),
            element("small", event.changedByName + " · " + date(event.changedAt)));
        if (["CREATED","STATUS_CHANGED"].includes(event.eventType)) {
            if (event.oldValue) item.append(badge(event.oldValue), " → ");
            item.append(badge(event.newValue));
        } else if (event.newValue) {
            const values = [event.oldValue, event.newValue].filter(Boolean).join(" → ");
            if (event.eventType === "AI_REVIEWED") item.append(values);
            else if (event.eventType.endsWith("_ADDED")) item.append("Message n° " + values);
            else item.append("Responsable · " + values);
        }
        if (event.comment) item.append(element("p", event.comment));
        $("timeline").append(item);
    }
    for (const visibility of ["PUBLIC","INTERNAL"]) {
        const list = $(visibility);
        list.replaceChildren();
        for (const note of notes.filter(n => n.visibility === visibility)) {
            const article = element("article", "");
            article.className = "note";
            article.append(element("strong", note.authorName), element("small", visibility + " · " + date(note.createdAt)), element("p", note.content));
            list.append(article);
        }
        if (!list.childElementCount) list.textContent = "Aucun message.";
    }
}

async function load() {
    if (!/^[1-9][0-9]*$/.test(id ?? "")) throw new Error("Identifiant du dossier invalide.");
    const current = ++revision;
    const [row, history, notes] = await Promise.all([request(path), request(path+"/history"), request(path+"/notes")]);
    if (current !== revision) return;
    claim = row;
    for (const key of ["reference","subject","description"]) $(key).textContent = row[key];
    $("contact").textContent = [row.clientName,row.clientEmail,row.clientPhone].filter(Boolean).join(" · ");
    $("meta").replaceChildren(badge(row.status), element("span", categories[row.category]),
        element("span", "Priorité métier"), badge(row.priority,"priority"));
    const assignment = history.findLast(e => ["ASSIGNED","REASSIGNED"].includes(e.eventType) && e.newValue === String(row.assignedEmployeeId));
    $("dates").replaceChildren(element("div","Création · " + date(row.createdAt)), element("div","Mise à jour · " + date(row.updatedAt || row.createdAt)));
    if (assignment) $("dates").append(element("div","Affectation · " + date(assignment.changedAt)));
    renderActivity(history, notes);
    renderActions();
    if (onAssignment) onAssignment(row,load);
}



function block(message) {
    ai.stop();
    $("welcome").hidden = true;
    $("retry").hidden = false;
    $("transition").close();
    notice($("notice"), message);
}

async function update(operation, success) {
    if (busy) return;
    busy = true;
    const controls = document.querySelectorAll("#actions button,#messages button,#refresh");
    controls.forEach(button => button.disabled = true);
    let error;
    try {
        if (operation) await operation();
        if (success) toast(success);
    } catch (e) {
        error = e;
    }
    try {
        if (error?.status === 403 || error?.status === 404) return block(error.message);
        await load();
        notice($("notice"), error?.status === 0 ? "Envoi non confirmé. Vérifiez l’historique avant de réessayer." : error?.message);
        if (error) $("notice").scrollIntoView();
    } catch (e) {
        block(e.message);
    } finally {
        busy = false;
        controls.forEach(button => button.disabled = false);
    }
}

$("treatment-root").innerHTML = `<div class="greeting"><h1 id="subject"></h1><button id="refresh" class="action secondary">Actualiser</button></div>
<div class="treatment">
<div>
<section class="panel">
<div class="case-meta" id="meta"></div>
<p id="description" class="plain"></p>
<h2>Client</h2><p id="contact"></p>
<div id="assignment"></div>
<div id="dates"></div>
</section>
<section class="panel"><h2>Traitement</h2><div id="actions"></div></section>
</div>
<aside id="assistant" class="panel" hidden>
<h2><i class="bi bi-stars"></i> Assistant intelligent IA</h2>
<p id="ai-state" role="status"></p>
<div id="analysis"></div>
</aside>
<div id="messages">
<section class="panel ">
<h2>Commentaires publics</h2>
<div id="PUBLIC"></div>
<form class="case-form" data-visibility="PUBLIC">
<label>Message au client<textarea required maxlength="2000" rows="3"></textarea></label>
<button class="action">Publier le commentaire</button>
</form>
</section>
<section class="panel private">
<h2>Notes internes — Non visibles par le client</h2>
<div id="INTERNAL"></div>
<form class="case-form" data-visibility="INTERNAL">
<label>Note réservée au personnel<textarea required maxlength="2000" rows="3"></textarea></label>
<button class="action">Ajouter la note interne</button>
</form>
</section>
</div>
<section class="panel"><h2>Historique du dossier</h2><ol id="timeline" class="timeline"></ol></section>
</div>

<dialog id="transition" aria-labelledby="target">
<form id="change" class="case-form"><h2 id="target"></h2>
<label><span id="prompt"></span><textarea id="reason" rows="4" maxlength="1000"></textarea></label>
<div class="d-flex flex-wrap gap-2"><button class="action">Confirmer</button><button type="button" id="cancel" class="action secondary">Annuler</button></div>
</form></dialog>
`;
const ai = assistant(path, () => claim, load, block);
$("cancel").onclick = () => $("transition").close();
$("reason").oninput = () => $("reason").setCustomValidity("");
$("change").onsubmit = event => {
    event.preventDefault();
    const status = $("change").dataset.status;
    const comment = $("reason").value.trim();
    if (status === "RESOLVED" && !comment) {
        $("reason").setCustomValidity("Décrivez la solution apportée.");
        return $("reason").reportValidity();
    }
    $("transition").close();
    update(() => request(path+"/status", {method:"PATCH", body:{status, comment, expectedStatus:claim.status}}), "Statut mis à jour.");
};
for (const form of document.querySelectorAll("[data-visibility]")) {
    const input = form.querySelector("textarea");
    input.oninput = () => input.setCustomValidity("");
    form.onsubmit = event => {
        event.preventDefault();
        const content = input.value.trim();
        if (!content || content.length > 2000) {
            input.setCustomValidity("Saisissez entre 1 et 2 000 caractères.");
            return input.reportValidity();
        }
        update(async () => {
            await request(path+"/notes", {method:"POST", expectedStatus:201, body:{content, visibility:form.dataset.visibility}});
            if (input.value.trim() === content) form.reset();
        }, "Message enregistré.");
    };
}
$("refresh").onclick = () => location.reload();
window.addEventListener("pagehide", () => $("transition").close());
export function treatment(space = employeeSpace, assignment) {
    onAssignment = assignment;
    space("Traitement", async user => {
        await load();
        ai.start(user);
    });
}
