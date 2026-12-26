// La navigation publique fonctionne également quand JavaScript est désactivé.
const destination = {CLIENT:"client", EMPLOYEE:"employee", ADMIN:"admin"};
const link = document.querySelector("#deposer");
if (link && sessionStorage.getItem("sr.token")) {
    const space = destination[sessionStorage.getItem("sr.space")];
    if (space) link.href = "/" + space + "/dashboard.html";
}
