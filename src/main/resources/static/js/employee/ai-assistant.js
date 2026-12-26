import {request} from "../api.js";
import {badge, confirmAction} from "../components.js";
import {toast} from "../notifications.js";
import {$, categories} from "../client/shell.js";

const sentiments = {POSITIVE:"Positif", NEUTRAL:"Neutre", NEGATIVE:"Négatif", VERY_NEGATIVE:"Très négatif", UNKNOWN:"Indéterminé"};
const states = {PENDING:"Analyse intelligente en attente.", RUNNING:"Analyse en cours…", COMPLETED:"Analyse terminée.",
    FAILED:"L’analyse intelligente est temporairement indisponible.", LEGACY:"Analyse antérieure."};

function node(tag, text) {
    const el = document.createElement(tag);
    el.textContent = text;
    return el;
}

function action(label, handler) {
    const button = node("button", label);
    button.type = "button";
    button.className = "action secondary";
    button.onclick = handler;
    return button;
}

export function assistant(path, getClaim, refresh, block) {
    const endpoint = path + "/ai-analysis";
    const panel = $("assistant");
    const body = $("analysis");
    const status = $("ai-state");
    let timer, busy = false, active = false, author, analysis;

    function schedule() {
        clearTimeout(timer);
        if (active && !document.hidden && ["PENDING","RUNNING"].includes(analysis?.state)) {
            timer = setTimeout(() => run(), 4000);
        }
    }

    function suggestion(text, index) {
        const item = node("li", text);
        const previous = analysis.feedback.find(f => f.authorId === author && f.suggestionIndex === index);
        const comment = document.createElement("textarea");
        comment.maxLength = 500;
        comment.rows = 2;
        comment.placeholder = "Commentaire facultatif";
        comment.setAttribute("aria-label", "Avis sur la piste " + (index+1));
        comment.value = previous?.comment || "";
        const controls = node("div", "");
        controls.className = "ai-actions";
        for (const useful of [true,false]) {
            const button = action(useful ? "Suggestion utile" : "Suggestion non utile", () => {
                const payload = {analysisId:analysis.id, suggestionIndex:index, useful, comment:comment.value.trim(),
                    action:previous?.action, adaptedText:previous?.adaptedText};
                run("/feedback","POST",payload);
            });
            button.setAttribute("aria-pressed", String(previous?.useful === useful));
            controls.append(button);
        }
        item.append(comment, controls);
        return item;
    }

    function render() {
        const a = analysis;
        body.replaceChildren();
        status.textContent = states[a.state] || "État inconnu";
        const pending = ["PENDING","RUNNING"].includes(a.state);
        panel.setAttribute("aria-busy", String(pending));
        if (pending) return;
        if (a.state === "COMPLETED") {
            const source = a.provider === "LLM" ? "LLM local — Ollama" : a.provider === "RULE_BASED" ? "Analyse basée sur des règles — Fallback" : "Source inconnue";
            body.append(node("small", [source, a.model !== "NONE" && a.model,
                new Date(a.generatedAt || a.createdAt).toLocaleString("fr-FR"),
                a.durationMs != null && a.durationMs+" ms"].filter(Boolean).join(" · ")));
            if (a.errorCode && a.provider === "RULE_BASED") body.append(node("p","Ollama indisponible. Les règles locales ont pris le relais."));
            body.append(node("h3","Résumé"), node("p",a.summary || "Aucun résumé disponible."));
            if (a.summary) body.append(node("small","Résumé généré automatiquement — À vérifier par l’employé."));
            const row = getClaim();
            body.append(node("h3","Classification proposée"));
            for (const [label,current,proposed,isPriority] of [
                ["Catégorie",row.category,a.categorySuggestion,false],["Priorité",row.priority,a.prioritySuggestion,true]]) {
                const line = node("div",label+" actuelle · ");
                const value = code => isPriority ? badge(code,"priority") : categories[code] || code;
                line.append(value(current), node("br",""), "Suggestion · ", proposed ? value(proposed) : "Indisponible");
                if (proposed && current !== proposed) line.className = "ai-difference";
                body.append(line);
            }
            if (a.reason) body.append(node("p",a.reason));
            if (a.acceptedAt) body.append(node("strong","Décision enregistrée"));
            else if (a.categorySuggestion && a.prioritySuggestion) {
                body.append(action("Accepter la suggestion", async () => {
                    if (await confirmAction("Appliquer la catégorie et la priorité proposées à ce dossier ?")) {
                        await run("/accept","PATCH",{analysisId:a.id});
                    }
                }));
            }
            const feeling = node("h3","Sentiment · " + (sentiments[a.sentiment] || sentiments.UNKNOWN));
            const icon = node("i","");
            icon.className = "bi bi-chat-square-text me-2";
            feeling.prepend(icon);
            body.append(feeling);
            const tags = node("div","");
            tags.className = "keywords";
            for (const word of a.keywords) tags.append(node("span",word));
            body.append(node("h3","Mots-clés"),tags);
            if (!a.keywords.length) tags.textContent = "Aucun mot-clé.";
            body.append(node("h3","Pistes de résolution"),node("small","Suggestions d’assistance — À vérifier avant toute intervention."));
            const list = node("ol","");
            a.suggestions.forEach((text,index) => list.append(suggestion(text,index)));
            body.append(list);
            if (!a.suggestions.length) body.append(node("p","Aucune piste disponible."));
        }
        body.append(action("Relancer l’analyse IA", async () => {
            if (await confirmAction("Demander une nouvelle analyse de ce dossier ?")) await run("","POST");
        }));
    }

    async function run(suffix="", method="GET", bodyData) {
        if (!active || busy || (document.hidden && method === "GET")) return;
        clearTimeout(timer);
        busy = true;
        panel.setAttribute("aria-busy","true");
        body.inert = true;
        status.textContent = "Analyse en cours…";
        try {
            analysis = await request(endpoint+suffix,{method,body:bodyData});
            if (!active) return;
            if (suffix === "/accept") {
                try {
                    await refresh();
                } catch (error) {
                    return block(error.message);
                }
            }
            if (suffix) toast(suffix === "/accept" ? "Classification validée." : "Avis enregistré.");
            render();
        } catch (error) {
            if (error.status === 403) return block(error.message);
            panel.setAttribute("aria-busy","false");
            status.textContent = error.status === 404 ? "Aucune analyse disponible." : error.message;
            if (method === "GET" || error.status === 409 || error.status === 0) {
                analysis = null;
                body.replaceChildren(action("Actualiser l’analyse", () => run()));
                if (error.status === 404) body.append(action("Relancer l’analyse IA", () => run("","POST")));
            }
        } finally {
            body.inert = false;
            busy = false;
            schedule();
        }
    }

    document.addEventListener("visibilitychange", () => {
        clearTimeout(timer);
        if (!document.hidden && (!analysis || ["PENDING","RUNNING"].includes(analysis.state))) run();
    });
    function stop() {
        active = false;
        clearTimeout(timer);
        panel.hidden = true;
    }
    window.addEventListener("pagehide", stop);
    return {stop, start(user) {
        author = user.id;
        active = true;
        panel.hidden = false;
        run();
    }};
}
